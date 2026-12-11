import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class SimulateCamdx {

    private static final Duration JOB_WAIT = Duration.ofSeconds(90);

    private static final List<Push> PUSHES = List.of(
            new Push("IDPOOR", "idpoor/01-households.json", "IDPoor sends 15 households"),
            new Push("MLVT", "mlvt/01-returnees.json", "MLVT sends 21 returnee records (RET019 twice)"),
            new Push("IDPOOR", "idpoor/02-late-household.json", "IDPoor sends HH009, after its returnee"),
            new Push("MLVT", "mlvt/02-updates.json", "MLVT sends 4 records again: 1 unchanged, 3 changed"),
            new Push("MLVT", "mlvt/01-returnees.json", "MLVT repeats the first transaction"));

    private static final List<DemoOfficer> OFFICERS = List.of(
            new DemoOfficer("officer.010201.a", "Demo Officer Banteay Neang A", "010201"),
            new DemoOfficer("officer.010201.b", "Demo Officer Banteay Neang B", "010201"),
            new DemoOfficer("officer.010202", "Demo Officer Bat Trang", "010202"),
            new DemoOfficer("officer.020101", "Demo Officer Kantueu Muoy", "020101"),
            new DemoOfficer("officer.020102", "Demo Officer Kantueu Pir", "020102"),
            new DemoOfficer("officer.170101", "Demo Officer Char Chhuk", "170101"),
            new DemoOfficer("officer.170102", "Demo Officer Doun Paeng", "170102"),
            new DemoOfficer("officer.220101", "Demo Officer Anlung Veaeng", "220101"),
            new DemoOfficer("officer.220103", "Demo Officer Trapeang Tav", "220103"),
            new DemoOfficer("officer.240101", "Demo Officer Pailin", "240101"),
            new DemoOfficer("officer.240102", "Demo Officer Ou Ta Vau", "240102"));

    private record Push(String source, String file, String description) {
    }

    private record Client(String clientId, byte[] secret) {
    }

    private record DemoOfficer(String username, String fullName, String communeCode) {
    }

    private record Reply(int status, Map<String, Object> body) {

        String code() {
            return (String) body.get("code");
        }

        Object data() {
            return body.get("data");
        }
    }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String baseUrl;
    private final Map<String, Client> clients;
    private final Path mockData;
    private String token;

    private SimulateCamdx(String baseUrl, Map<String, Client> clients, Path mockData) {
        this.baseUrl = baseUrl;
        this.clients = clients;
        this.mockData = mockData;
    }

    public static void main(String[] args) throws Exception {
        Path envFile = Path.of(args.length > 0 ? args[0] : "backend/.env");
        Path mockData = Path.of(args.length > 1 ? args[1] : "data/mock");
        Map<String, String> env = loadEnv(envFile);
        Map<String, Client> clients = Map.of(
                "MLVT", new Client(required(env, "CAMDX_MLVT_CLIENT_ID"), required(env, "CAMDX_MLVT_SECRET").getBytes(StandardCharsets.UTF_8)),
                "IDPOOR", new Client(required(env, "CAMDX_IDPOOR_CLIENT_ID"), required(env, "CAMDX_IDPOOR_SECRET").getBytes(StandardCharsets.UTF_8)));
        SimulateCamdx simulator = new SimulateCamdx("http://localhost:" + env.getOrDefault("SERVER_PORT", "8080") + "/api/v1", clients, mockData);
        simulator.run(required(env, "BOOTSTRAP_SUPER_ADMIN_USERNAME"), required(env, "BOOTSTRAP_SUPER_ADMIN_PASSWORD"),
                required(env, "DEMO_OFFICER_PASSWORD"));
    }

    private void run(String adminUsername, String adminPassword, String officerPassword) throws Exception {
        Reply login = send("POST", "/auth/login", Map.of("username", adminUsername, "password", adminPassword));
        if (login.status() != 200) {
            throw new IllegalStateException("Super admin login failed: " + login.code());
        }
        token = (String) ((Map<?, ?>) login.data()).get("access_token");

        System.out.println("1. Demo officers and their communes");
        Map<String, Long> officerIds = officers(officerPassword);
        for (DemoOfficer officer : OFFICERS) {
            Reply assigned = send("PUT", "/users/" + officerIds.get(officer.username()) + "/communes",
                    Map.of("communeCodes", List.of(officer.communeCode())));
            System.out.printf("   %-18s commune %s  %s%n", officer.username(), officer.communeCode(), assigned.code());
        }
        System.out.println("   Commune 120101 (Tonle Basak) is left without an officer on purpose.");

        System.out.println();
        System.out.println("2. CamDX pushes");
        int step = 1;
        for (Push push : PUSHES) {
            Reply reply = push(push);
            Map<?, ?> result = (Map<?, ?>) reply.data();
            System.out.printf("   %d) %-58s HTTP %d %-31s received %s, accepted %s, duplicates %s, rejected %d%n", step++, push.description(),
                    reply.status(), reply.code(), result.get("received"), result.get("accepted"), result.get("duplicates"),
                    ((List<?>) result.get("rejected")).size());
            waitForJobs();
        }

        System.out.println();
        System.out.println("3. Tasks created by PONLEU (names masked: you are viewing as super admin)");
        printTasks();

        System.out.println();
        System.out.println("4. Board counts");
        System.out.println("   " + send("GET", "/tasks/summary", null).data());
        System.out.println();
        System.out.println("Officers log in with their username and DEMO_OFFICER_PASSWORD from backend/.env.");
    }

    private Map<String, Long> officers(String password) throws Exception {
        Map<String, Long> ids = new LinkedHashMap<>();
        for (Object user : (List<?>) send("GET", "/users?filter[role]=OFFICER&per_page=100", null).data()) {
            Map<?, ?> account = (Map<?, ?>) user;
            ids.put((String) account.get("username"), ((Number) account.get("id")).longValue());
        }
        for (DemoOfficer officer : OFFICERS) {
            if (!ids.containsKey(officer.username())) {
                Reply created = send("POST", "/users", Map.of("username", officer.username(), "fullName", officer.fullName(),
                        "email", officer.username() + "@example.com", "role", "OFFICER"));
                if (created.status() != 201) {
                    throw new IllegalStateException("Could not create " + officer.username() + ": " + created.code());
                }
                Map<?, ?> credentials = (Map<?, ?>) created.data();
                Map<?, ?> user = (Map<?, ?>) ((Map<?, ?>) credentials.get("account")).get("user");
                activate(officer.username(), (String) credentials.get("temporaryPassword"), password);
                ids.put(officer.username(), ((Number) user.get("id")).longValue());
            }
        }
        return ids;
    }

    private void activate(String username, String temporaryPassword, String password) throws Exception {
        String adminToken = token;
        token = null;
        try {
            Reply login = send("POST", "/auth/login", Map.of("username", username, "password", temporaryPassword));
            token = (String) ((Map<?, ?>) login.data()).get("access_token");
            Reply changed = send("POST", "/auth/password", Map.of("currentPassword", temporaryPassword, "newPassword", password));
            if (changed.status() != 200) {
                throw new IllegalStateException("Could not set the password of " + username + ": " + changed.code());
            }
        } finally {
            token = adminToken;
        }
    }

    private Reply push(Push push) throws Exception {
        byte[] body = Files.readAllBytes(mockData.resolve(push.file()));
        Client client = clients.get(push.source());
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/camdx/push"))
                .header("Content-Type", "application/json")
                .header("X-Camdx-Client", client.clientId())
                .header("X-Camdx-Timestamp", timestamp)
                .header("X-Camdx-Signature", "sha256=" + HexFormat.of().formatHex(sign(client.secret(), timestamp, body)))
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        return reply(http.send(request, HttpResponse.BodyHandlers.ofString()));
    }

    private void waitForJobs() throws Exception {
        Instant deadline = Instant.now().plus(JOB_WAIT);
        while (Instant.now().isBefore(deadline)) {
            boolean queued = !((List<?>) send("GET", "/jobs?filter[status]=QUEUED&per_page=1", null).data()).isEmpty();
            boolean running = !((List<?>) send("GET", "/jobs?filter[status]=RUNNING&per_page=1", null).data()).isEmpty();
            if (!queued && !running) {
                return;
            }
            Thread.sleep(500);
        }
        throw new IllegalStateException("Jobs are still queued after " + JOB_WAIT.toSeconds() + " s. Is JOBS_ENABLED=true?");
    }

    private void printTasks() throws Exception {
        Reply page = send("GET", "/tasks?per_page=100", null);
        System.out.printf("   %-12s %-7s %-19s %-7s %-15s %-7s %s%n", "Task", "Record", "Type", "Prio", "Match", "Commune", "Officer / waiting for admin");
        Map<String, Integer> perOfficer = new TreeMap<>();
        for (Object item : (List<?>) page.data()) {
            Map<?, ?> task = (Map<?, ?>) item;
            Map<?, ?> location = (Map<?, ?>) task.get("location");
            Map<?, ?> officer = (Map<?, ?>) task.get("assignedOfficer");
            String commune = location == null ? "-" : (String) ((Map<?, ?>) location.get("commune")).get("code");
            String assignee = officer == null ? "UNASSIGNED: " + task.get("unassignedReason") : (String) officer.get("username");
            if (officer != null) {
                perOfficer.merge(assignee, 1, Integer::sum);
            }
            System.out.printf("   %-12s %-7s %-19s %-7s %-15s %-7s %s%n", task.get("taskNumber"),
                    ((Map<?, ?>) task.get("representative")).get("mlvtRecordId"), task.get("type"), task.get("priority"),
                    task.get("matchResult"), commune, assignee);
        }
        System.out.println("   " + ((Map<?, ?>) page.body().get("meta")).get("total") + " tasks. Open tasks per officer: " + perOfficer);
    }

    private Reply send(String method, String path, Object body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path.replace("[", "%5B").replace("]", "%5D")));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(Json.write(body)));
        }
        return reply(http.send(request.build(), HttpResponse.BodyHandlers.ofString()));
    }

    @SuppressWarnings("unchecked")
    private static Reply reply(HttpResponse<String> response) {
        Object parsed = response.body().isBlank() ? Map.of() : Json.parse(response.body());
        return new Reply(response.statusCode(), (Map<String, Object>) parsed);
    }

    private static byte[] sign(byte[] secret, String timestamp, byte[] body) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        mac.update(timestamp.getBytes(StandardCharsets.UTF_8));
        mac.update((byte) '.');
        return mac.doFinal(body);
    }

    private static Map<String, String> loadEnv(Path file) throws IOException {
        Map<String, String> values = new LinkedHashMap<>();
        if (Files.exists(file)) {
            for (String line : Files.readAllLines(file)) {
                int separator = line.indexOf('=');
                if (!line.isBlank() && !line.startsWith("#") && separator > 0) {
                    values.put(line.substring(0, separator).trim(), line.substring(separator + 1).trim());
                }
            }
        }
        values.putAll(System.getenv());
        return values;
    }

    private static String required(Map<String, String> env, String key) {
        String value = env.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(key + " is missing from the environment and from the .env file");
        }
        return value;
    }

    static final class Json {

        private final String text;
        private int position;

        private Json(String text) {
            this.text = text;
        }

        static Object parse(String text) {
            Json parser = new Json(text);
            Object value = parser.value();
            parser.whitespace();
            if (parser.position != text.length()) {
                throw new IllegalArgumentException("Unexpected content at " + parser.position);
            }
            return value;
        }

        static String write(Object value) {
            return switch (value) {
                case null -> "null";
                case String string -> quote(string);
                case Number number -> number.toString();
                case Boolean bool -> bool.toString();
                case Map<?, ?> map -> {
                    List<String> fields = new ArrayList<>();
                    map.forEach((key, field) -> fields.add(quote(key.toString()) + ":" + write(field)));
                    yield "{" + String.join(",", fields) + "}";
                }
                case List<?> list -> "[" + String.join(",", list.stream().map(Json::write).toList()) + "]";
                default -> throw new IllegalArgumentException("Cannot write " + value.getClass());
            };
        }

        private static String quote(String value) {
            StringBuilder out = new StringBuilder("\"");
            for (char character : value.toCharArray()) {
                switch (character) {
                    case '"' -> out.append("\\\"");
                    case '\\' -> out.append("\\\\");
                    case '\n' -> out.append("\\n");
                    case '\r' -> out.append("\\r");
                    case '\t' -> out.append("\\t");
                    default -> out.append(character < 0x20 ? String.format("\\u%04x", (int) character) : String.valueOf(character));
                }
            }
            return out.append('"').toString();
        }

        private Object value() {
            whitespace();
            char next = text.charAt(position);
            return switch (next) {
                case '{' -> object();
                case '[' -> array();
                case '"' -> string();
                case 't' -> literal("true", Boolean.TRUE);
                case 'f' -> literal("false", Boolean.FALSE);
                case 'n' -> literal("null", null);
                default -> number();
            };
        }

        private Map<String, Object> object() {
            Map<String, Object> map = new LinkedHashMap<>();
            position++;
            whitespace();
            if (text.charAt(position) == '}') {
                position++;
                return map;
            }
            while (true) {
                whitespace();
                String key = string();
                whitespace();
                expect(':');
                map.put(key, value());
                whitespace();
                if (text.charAt(position) == '}') {
                    position++;
                    return map;
                }
                expect(',');
            }
        }

        private List<Object> array() {
            List<Object> list = new ArrayList<>();
            position++;
            whitespace();
            if (text.charAt(position) == ']') {
                position++;
                return list;
            }
            while (true) {
                list.add(value());
                whitespace();
                if (text.charAt(position) == ']') {
                    position++;
                    return list;
                }
                expect(',');
            }
        }

        private String string() {
            expect('"');
            StringBuilder out = new StringBuilder();
            while (text.charAt(position) != '"') {
                char character = text.charAt(position++);
                if (character != '\\') {
                    out.append(character);
                    continue;
                }
                char escaped = text.charAt(position++);
                switch (escaped) {
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case 'b' -> out.append('\b');
                    case 'f' -> out.append('\f');
                    case 'u' -> {
                        out.append((char) Integer.parseInt(text.substring(position, position + 4), 16));
                        position += 4;
                    }
                    default -> out.append(escaped);
                }
            }
            position++;
            return out.toString();
        }

        private Object number() {
            int start = position;
            while (position < text.length() && "+-0123456789.eE".indexOf(text.charAt(position)) >= 0) {
                position++;
            }
            BigDecimal number = new BigDecimal(text.substring(start, position));
            return number.scale() <= 0 ? (Object) number.longValueExact() : number;
        }

        private Object literal(String word, Object value) {
            if (!text.startsWith(word, position)) {
                throw new IllegalArgumentException("Expected " + word + " at " + position);
            }
            position += word.length();
            return value;
        }

        private void expect(char character) {
            if (text.charAt(position) != character) {
                throw new IllegalArgumentException("Expected '" + character + "' at " + position);
            }
            position++;
        }

        private void whitespace() {
            while (position < text.length() && Character.isWhitespace(text.charAt(position))) {
                position++;
            }
        }
    }
}

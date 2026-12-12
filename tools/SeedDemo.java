import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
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
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class SeedDemo {

    private static final List<Officer> OFFICERS = List.of(
            new Officer("officer.120802", "Commune officer, Tuek Thla", "120802"),
            new Officer("officer.120608", "Commune officer, Stueng Mean Chey Ti Muoy", "120608"),
            new Officer("officer.120611", "Commune officer, Boeng Tumpun Ti Muoy", "120611"),
            new Officer("officer.120307", "Commune officer, Veal Vong", "120307"),
            new Officer("officer.120110", "Commune officer, Tuol Tumpung Ti Muoy", "120110"));
    private static final List<String> REQUIRED = List.of("BOOTSTRAP_SUPER_ADMIN_USERNAME", "BOOTSTRAP_SUPER_ADMIN_PASSWORD", "DEMO_OFFICER_PASSWORD",
            "CAMDX_MOSVY_CLIENT_ID", "CAMDX_MOSVY_SECRET");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final String SHOCK_EVENTS = """
            [
                {
                    "id": "SHOCK-EVENT-0010",
                    "person_id": "PERSON-0137",
                    "household_id": "HOUSEHOLD-0071",
                    "area_id": "GEO-AREA-0028",
                    "event_type": "JOB_LOSS",
                    "occurred_on": "2026-10-13",
                    "source_ref": "SHOCK-0010",
                    "source_owner_id": "ORGANIZATION-0008"
                },
                {
                    "id": "SHOCK-EVENT-0005",
                    "person_id": "PERSON-0083",
                    "household_id": "HOUSEHOLD-0033",
                    "area_id": "GEO-AREA-0024",
                    "event_type": "JOB_LOSS",
                    "occurred_on": "2026-11-18",
                    "source_ref": "SHOCK-0005",
                    "source_owner_id": "ORGANIZATION-0008"
                },
                {
                    "id": "SHOCK-EVENT-0017",
                    "person_id": "PERSON-0109",
                    "household_id": "HOUSEHOLD-0046",
                    "area_id": "GEO-AREA-0026",
                    "event_type": "JOB_LOSS",
                    "occurred_on": "2026-09-30",
                    "source_ref": "SHOCK-0017",
                    "source_owner_id": "ORGANIZATION-0008"
                },
                {
                    "id": "SHOCK-EVENT-0018",
                    "person_id": "PERSON-0117",
                    "household_id": "HOUSEHOLD-0051",
                    "area_id": "GEO-AREA-0012",
                    "event_type": "JOB_LOSS",
                    "occurred_on": "2026-10-11",
                    "source_ref": "SHOCK-0018",
                    "source_owner_id": "ORGANIZATION-0008"
                },
                {
                    "id": "SHOCK-EVENT-DEMO-0001",
                    "person_id": "PERSON-0030",
                    "household_id": "HOUSEHOLD-0006",
                    "area_id": "GEO-AREA-0005",
                    "event_type": "JOB_LOSS",
                    "occurred_on": "2026-12-01",
                    "source_ref": "SHOCK-DEMO-0001",
                    "source_owner_id": "ORGANIZATION-0008"
                }
            ]
            """;

    record Officer(String username, String fullName, String communeCode) {
    }

    record Response(int status, Json body) {

        String code() {
            return text(body, "code");
        }

        String message() {
            return text(body, "message");
        }

        Json data() {
            return body instanceof JsonObject object ? object.fields().getOrDefault("data", JsonNull.INSTANCE) : JsonNull.INSTANCE;
        }
    }

    sealed interface Json permits JsonObject, JsonArray, JsonString, JsonNumber, JsonBoolean, JsonNull {
    }

    record JsonObject(Map<String, Json> fields) implements Json {
    }

    record JsonArray(List<Json> items) implements Json {
    }

    record JsonString(String value) implements Json {
    }

    record JsonNumber(BigDecimal value) implements Json {
    }

    record JsonBoolean(boolean value) implements Json {
    }

    enum JsonNull implements Json {
        INSTANCE
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        Map<String, String> options = options(args);
        Path envFile = Path.of(options.getOrDefault("env", Files.exists(Path.of("backend/.env")) ? "backend/.env" : ".env"));
        Map<String, String> env = readEnv(envFile);
        String baseUrl = options.getOrDefault("url", "http://127.0.0.1:" + env.getOrDefault("SERVER_PORT", "8080")).replaceAll("/+$", "");
        int waitSeconds = Integer.parseInt(options.getOrDefault("wait", "90"));
        if (!(Parser.parse(SHOCK_EVENTS) instanceof JsonArray events)) {
            throw fail("SHOCK_EVENTS must be a JSON array of shock events");
        }

        System.out.println("PONLEU at " + baseUrl);
        String adminToken = login(baseUrl, env.get("BOOTSTRAP_SUPER_ADMIN_USERNAME"), env.get("BOOTSTRAP_SUPER_ADMIN_PASSWORD"));
        System.out.println("Commune officers (password = DEMO_OFFICER_PASSWORD)");
        for (Officer officer : OFFICERS) {
            ensureOfficer(baseUrl, adminToken, officer, env.get("DEMO_OFFICER_PASSWORD"));
        }

        System.out.println("MOSVY pushes " + events.items().size() + " job-loss shock events through CamDX");
        for (Json event : events.items()) {
            String eventId = text(event, "id");
            Response pushed = push(baseUrl, env.get("CAMDX_MOSVY_CLIENT_ID"), env.get("CAMDX_MOSVY_SECRET"), event);
            if (pushed.status() != 200 && pushed.status() != 202) {
                throw fail("  " + eventId + " was refused (" + pushed.status() + "): " + pushed.code() + " " + pushed.message());
            }
            System.out.printf("  %-22s %s%n", eventId, pushed.code());
        }

        System.out.println("Waiting for PONLEU to gather each case from MoI, MLVT and MoP...");
        List<Json> tasks = waitForTasks(baseUrl, adminToken, events.items().size(), waitSeconds);
        for (Json task : tasks) {
            String officer = firstNonNull(text(task, "assignedOfficer", "username"), text(task, "unassignedReason"), "-");
            String commune = firstNonNull(text(task, "location", "commune", "nameEn"), "-");
            System.out.printf("  %s  %-18s %-7s %-28s %s%n", text(task, "taskNumber"), text(task, "type"), text(task, "priority"), commune, officer);
        }
        if (tasks.size() < events.items().size()) {
            throw fail("Only " + tasks.size() + " of " + events.items().size() + " tasks so far; check GET /api/v1/jobs and the engine log.");
        }
        System.out.println("Done.");
    }

    private static Map<String, String> options(String[] args) {
        Map<String, String> options = new LinkedHashMap<>();
        for (int index = 0; index < args.length; index++) {
            if (!args[index].startsWith("--") || index + 1 >= args.length) {
                throw fail("Usage: java tools/SeedDemo.java [--env .env] [--url http://127.0.0.1:8080] [--wait 90]");
            }
            options.put(args[index].substring(2), args[++index]);
        }
        return options;
    }

    private static Map<String, String> readEnv(Path file) throws IOException {
        Map<String, String> values = new LinkedHashMap<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String trimmed = line.strip();
            int separator = trimmed.indexOf('=');
            if (trimmed.isEmpty() || trimmed.startsWith("#") || separator < 1) {
                continue;
            }
            values.put(trimmed.substring(0, separator).strip(), trimmed.substring(separator + 1).strip());
        }
        List<String> missing = REQUIRED.stream().filter(key -> values.getOrDefault(key, "").isBlank()).toList();
        if (!missing.isEmpty()) {
            throw fail("Missing in " + file + ": " + String.join(", ", missing));
        }
        return values;
    }

    private static String login(String baseUrl, String username, String password) throws IOException, InterruptedException {
        Response response = call(baseUrl, "POST", "/api/v1/auth/login", object(Map.of("username", string(username), "password", string(password))),
                null, Map.of());
        if (response.status() != 200) {
            throw fail("Login as " + username + " failed (" + response.status() + "): " + response.message());
        }
        return text(response.data(), "access_token");
    }

    private static void ensureOfficer(String baseUrl, String adminToken, Officer officer, String password) throws IOException, InterruptedException {
        Map<String, Json> body = new LinkedHashMap<>();
        body.put("username", string(officer.username()));
        body.put("fullName", string(officer.fullName()));
        body.put("email", string(officer.username() + "@ponleu.demo"));
        body.put("role", string("OFFICER"));
        body.put("communeCodes", new JsonArray(List.of(string(officer.communeCode()))));
        Response created = call(baseUrl, "POST", "/api/v1/users", new JsonObject(body), adminToken, Map.of());
        if (created.status() == 409 && "USERNAME_TAKEN".equals(created.code())) {
            System.out.printf("  %-16s already exists%n", officer.username());
            return;
        }
        if (created.status() != 201) {
            throw fail("Could not create " + officer.username() + " (" + created.status() + "): " + created.code() + " " + created.message());
        }
        String temporary = text(created.data(), "temporaryPassword");
        String token = login(baseUrl, officer.username(), temporary);
        Response changed = call(baseUrl, "POST", "/api/v1/auth/password",
                object(Map.of("currentPassword", string(temporary), "newPassword", string(password))), token, Map.of());
        if (changed.status() != 200) {
            throw fail("Could not set the demo password for " + officer.username() + " (" + changed.status() + "): " + changed.message());
        }
        System.out.printf("  %-16s created for commune %s%n", officer.username(), officer.communeCode());
    }

    private static Response push(String baseUrl, String clientId, String secret, Json event) throws IOException, InterruptedException {
        byte[] body = write(event).getBytes(StandardCharsets.UTF_8);
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        Map<String, String> headers = Map.of(
                "X-Camdx-Client", clientId,
                "X-Camdx-Timestamp", timestamp,
                "X-Camdx-Signature", "sha256=" + sign(secret, timestamp, body));
        return send(baseUrl, "POST", "/api/v1/camdx/shock-events", body, null, headers);
    }

    private static String sign(String secret, String timestamp, byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update(timestamp.getBytes(StandardCharsets.UTF_8));
            mac.update((byte) '.');
            return HexFormat.of().formatHex(mac.doFinal(body));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable", exception);
        }
    }

    private static List<Json> waitForTasks(String baseUrl, String adminToken, int expected, int waitSeconds)
            throws IOException, InterruptedException {
        Instant deadline = Instant.now().plusSeconds(waitSeconds);
        List<Json> tasks = List.of();
        while (Instant.now().isBefore(deadline)) {
            Response response = call(baseUrl, "GET", "/api/v1/tasks?per_page=100&sort=-createdAt", null, adminToken, Map.of());
            tasks = response.status() == 200 && response.data() instanceof JsonArray array ? array.items() : List.of();
            if (tasks.size() >= expected) {
                return tasks;
            }
            Thread.sleep(2000);
        }
        return tasks;
    }

    private static Response call(String baseUrl, String method, String path, JsonObject body, String token, Map<String, String> headers)
            throws IOException, InterruptedException {
        return send(baseUrl, method, path, body == null ? null : write(body).getBytes(StandardCharsets.UTF_8), token, headers);
    }

    private static Response send(String baseUrl, String method, String path, byte[] body, String token, Map<String, String> headers)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        headers.forEach(request::header);
        HttpResponse<String> response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        String text = response.body();
        if (text == null || text.isBlank()) {
            return new Response(response.statusCode(), new JsonObject(Map.of()));
        }
        try {
            return new Response(response.statusCode(), Parser.parse(text));
        } catch (IllegalArgumentException exception) {
            return new Response(response.statusCode(), object(Map.of("message", string(text))));
        }
    }

    private static String text(Json root, String... path) {
        Json current = root;
        for (String name : path) {
            if (!(current instanceof JsonObject object)) {
                return null;
            }
            current = object.fields().getOrDefault(name, JsonNull.INSTANCE);
        }
        return switch (current) {
            case JsonString value -> value.value();
            case JsonNumber value -> value.value().toPlainString();
            case JsonBoolean value -> String.valueOf(value.value());
            case JsonNull ignored -> null;
            case JsonObject value -> write(value);
            case JsonArray value -> write(value);
        };
    }

    private static String firstNonNull(String... values) {
        for (String value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static JsonString string(String value) {
        return new JsonString(value);
    }

    private static JsonObject object(Map<String, Json> fields) {
        return new JsonObject(new LinkedHashMap<>(fields));
    }

    private static String write(Json json) {
        return switch (json) {
            case JsonObject object -> object.fields().entrySet().stream()
                    .map(entry -> quote(entry.getKey()) + ":" + write(entry.getValue()))
                    .collect(Collectors.joining(",", "{", "}"));
            case JsonArray array -> array.items().stream().map(SeedDemo::write).collect(Collectors.joining(",", "[", "]"));
            case JsonString value -> quote(value.value());
            case JsonNumber value -> value.value().toPlainString();
            case JsonBoolean value -> String.valueOf(value.value());
            case JsonNull ignored -> "null";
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
                default -> {
                    if (character < 0x20) {
                        out.append(String.format("\\u%04x", (int) character));
                    } else {
                        out.append(character);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    private static IllegalStateException fail(String message) {
        System.err.println(message);
        System.exit(1);
        return new IllegalStateException(message);
    }

    private static final class Parser {

        private final String text;
        private int position;

        private Parser(String text) {
            this.text = text;
        }

        static Json parse(String text) {
            Parser parser = new Parser(text);
            Json value = parser.value();
            parser.skipSpace();
            if (parser.position != text.length()) {
                throw parser.error("unexpected trailing characters");
            }
            return value;
        }

        private Json value() {
            skipSpace();
            if (position >= text.length()) {
                throw error("unexpected end of JSON");
            }
            return switch (text.charAt(position)) {
                case '{' -> object();
                case '[' -> array();
                case '"' -> new JsonString(string());
                case 't' -> literal("true", new JsonBoolean(true));
                case 'f' -> literal("false", new JsonBoolean(false));
                case 'n' -> literal("null", JsonNull.INSTANCE);
                default -> number();
            };
        }

        private JsonObject object() {
            position++;
            Map<String, Json> fields = new LinkedHashMap<>();
            skipSpace();
            if (next('}')) {
                return new JsonObject(fields);
            }
            do {
                skipSpace();
                String key = string();
                skipSpace();
                expect(':');
                fields.put(key, value());
                skipSpace();
            } while (next(','));
            expect('}');
            return new JsonObject(fields);
        }

        private JsonArray array() {
            position++;
            List<Json> items = new ArrayList<>();
            skipSpace();
            if (next(']')) {
                return new JsonArray(items);
            }
            do {
                items.add(value());
                skipSpace();
            } while (next(','));
            expect(']');
            return new JsonArray(items);
        }

        private String string() {
            expect('"');
            StringBuilder out = new StringBuilder();
            while (position < text.length()) {
                char character = text.charAt(position++);
                if (character == '"') {
                    return out.toString();
                }
                if (character != '\\') {
                    out.append(character);
                    continue;
                }
                if (position >= text.length()) {
                    break;
                }
                char escaped = text.charAt(position++);
                switch (escaped) {
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case 'b' -> out.append('\b');
                    case 'f' -> out.append('\f');
                    case 'u' -> {
                        if (position + 4 > text.length()) {
                            throw error("bad unicode escape");
                        }
                        out.append((char) Integer.parseInt(text.substring(position, position + 4), 16));
                        position += 4;
                    }
                    default -> out.append(escaped);
                }
            }
            throw error("unterminated string");
        }

        private JsonNumber number() {
            int start = position;
            while (position < text.length() && "+-0123456789.eE".indexOf(text.charAt(position)) >= 0) {
                position++;
            }
            if (start == position) {
                throw error("unexpected character '" + text.charAt(position) + "'");
            }
            try {
                return new JsonNumber(new BigDecimal(text.substring(start, position)));
            } catch (NumberFormatException exception) {
                throw error("bad number");
            }
        }

        private Json literal(String word, Json value) {
            if (!text.startsWith(word, position)) {
                throw error("expected " + word);
            }
            position += word.length();
            return value;
        }

        private boolean next(char expected) {
            if (position < text.length() && text.charAt(position) == expected) {
                position++;
                return true;
            }
            return false;
        }

        private void expect(char expected) {
            if (!next(expected)) {
                throw error("expected '" + expected + "'");
            }
        }

        private void skipSpace() {
            while (position < text.length() && Character.isWhitespace(text.charAt(position))) {
                position++;
            }
        }

        private IllegalArgumentException error(String message) {
            return new IllegalArgumentException("Invalid JSON at " + position + ": " + message);
        }
    }
}

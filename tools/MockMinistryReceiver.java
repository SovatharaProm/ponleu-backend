import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MockMinistryReceiver {

    private static final Map<String, String> IDPOOR_HOUSEHOLDS_NOT_SHARED = Map.of("100000000017", "HH117", "100000000091", "HH120");
    private static final Pattern HOUSEHOLD_ID = Pattern.compile("\"householdId\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern NATIONAL_ID = Pattern.compile("\"nationalId\"\\s*:\\s*\"([0-9A-Za-z]+)\"");
    private static final Pattern TRANSACTION_ID = Pattern.compile("\"transactionId\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern CHANGE = Pattern.compile("\\{\"reference\":(null|\"[^\"]*\"),\"field\":\"([^\"]+)\",\"from\":(null|\"[^\"]*\"),\"to\":(null|\"[^\"]*\")}");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static void main(String[] args) throws IOException {
        Map<String, String> env = loadEnv(Path.of(args.length > 0 ? args[0] : "backend/.env"));
        String apiKey = env.get("CAMDX_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("CAMDX_API_KEY is missing from the environment and from the .env file");
        }
        URI baseUrl = URI.create(env.getOrDefault("CAMDX_BASE_URL", "http://localhost:8090"));
        int port = baseUrl.getPort() > 0 ? baseUrl.getPort() : 8090;
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/mlvt/returnees/updates", exchange -> receive(exchange, apiKey, "Ministry of Labour"));
        server.createContext("/idpoor/households/updates", exchange -> receive(exchange, apiKey, "IDPoor"));
        server.start();
        System.out.println("Mock ministries listening on http://127.0.0.1:" + port + " (stop with Ctrl+C)");
    }

    private static void receive(HttpExchange exchange, String apiKey, String ministry) throws IOException {
        if (!"POST".equals(exchange.getRequestMethod())) {
            reply(exchange, 405, "{\"result\":\"METHOD_NOT_ALLOWED\"}");
            return;
        }
        if (!apiKey.equals(exchange.getRequestHeaders().getFirst("X-Api-Key"))) {
            System.out.println(TIME.format(LocalTime.now()) + "  " + ministry + ": refused, wrong API key");
            reply(exchange, 401, "{\"result\":\"UNAUTHORIZED\"}");
            return;
        }
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String result = ministry.equals("IDPoor") ? idpoorResult(body) : "{\"result\":\"RECORD_UPDATED\"}";
        System.out.println(TIME.format(LocalTime.now()) + "  " + ministry + " received " + first(TRANSACTION_ID, body) + " from "
                + exchange.getRequestHeaders().getFirst("X-Camdx-Client") + " -> " + result);
        Matcher change = CHANGE.matcher(body);
        while (change.find()) {
            System.out.println("            " + unquote(change.group(1)) + "  " + change.group(2) + ": " + unquote(change.group(3)) + " -> " + unquote(change.group(4)));
        }
        reply(exchange, 200, result);
    }

    private static String idpoorResult(String body) {
        String householdId = first(HOUSEHOLD_ID, body);
        if (householdId != null) {
            return "{\"result\":\"UPDATED_EXISTING\",\"householdId\":\"" + householdId + "\"}";
        }
        Matcher nationalIds = NATIONAL_ID.matcher(body);
        while (nationalIds.find()) {
            String known = IDPOOR_HOUSEHOLDS_NOT_SHARED.get(nationalIds.group(1));
            if (known != null) {
                return "{\"result\":\"UPDATED_EXISTING\",\"householdId\":\"" + known + "\"}";
            }
        }
        return "{\"result\":\"NOT_REGISTERED\"}";
    }

    private static String first(Pattern pattern, String body) {
        Matcher matcher = pattern.matcher(body);
        return matcher.find() ? matcher.group(1) : null;
    }

    private static String unquote(String value) {
        return "null".equals(value) ? "(none)" : value.substring(1, value.length() - 1);
    }

    private static void reply(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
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
}

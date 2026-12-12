package com.ponleu.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

public final class StubCamdx {

    public static final String SECRET = "test-only-camdx-secret";

    private final HttpServer server;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final JsonNode dataset;
    private final List<String> requests = new CopyOnWriteArrayList<>();

    private StubCamdx(HttpServer server, JsonNode dataset) {
        this.server = server;
        this.dataset = dataset;
    }

    public static StubCamdx start(String datasetResource) {
        try (InputStream input = StubCamdx.class.getResourceAsStream(datasetResource)) {
            if (input == null) {
                throw new IllegalStateException("Missing test dataset " + datasetResource);
            }
            JsonNode dataset = JsonMapper.builder().build().readTree(input);
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            StubCamdx stub = new StubCamdx(server, dataset);
            server.createContext("/", stub::handle);
            server.start();
            return stub;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public void stop() {
        server.stop(0);
    }

    public List<String> requests() {
        return List.copyOf(requests);
    }

    public void clearRequests() {
        requests.clear();
    }

    private void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        Map<String, String> query = query(exchange.getRequestURI().getRawQuery());
        requests.add(path);
        if (!("Bearer " + SECRET).equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
            respond(exchange, 401, jsonMapper.createObjectNode().put("detail", "Invalid token"));
            return;
        }
        if (path.equals("/mop/open-api/v1/geo-areas")) {
            respond(exchange, 200, page(filter("geoAreas", node -> matches(node, "level", query.get("level"))), query));
        } else if (path.equals("/mosvy/open-api/v1/shock-events")) {
            Set<String> types = query.containsKey("event_type") ? Set.of(query.get("event_type").split(",")) : Set.of();
            respond(exchange, 200, page(filter("shockEvents", node -> matches(node, "area_id", query.get("area_id"))
                    && (types.isEmpty() || types.contains(node.path("event_type").asString()))), query));
        } else if (path.equals("/mop/open-api/v1/coverages") || path.equals("/mlvt/open-api/v1/coverages")) {
            respond(exchange, 200, page(filter("coverages", node -> matches(node, "programme_code", query.get("programme_code"))
                    && matches(node, "household_id", query.get("household_id")) && matches(node, "person_id", query.get("person_id"))), query));
        } else if (path.startsWith("/moi/open-api/v1/people/")) {
            single(exchange, filter("people", node -> node.path("id").asString().equals(path.substring(path.lastIndexOf('/') + 1))));
        } else if (path.startsWith("/moi/open-api/v1/households/")) {
            single(exchange, filter("households", node -> node.path("household_id").asString().equals(path.substring(path.lastIndexOf('/') + 1))));
        } else {
            respond(exchange, 404, jsonMapper.createObjectNode().put("detail", "Not found"));
        }
    }

    private void single(HttpExchange exchange, List<JsonNode> found) throws IOException {
        if (found.isEmpty()) {
            respond(exchange, 404, jsonMapper.createObjectNode().put("detail", "Not found"));
        } else {
            respond(exchange, 200, found.getFirst());
        }
    }

    private List<JsonNode> filter(String collection, Predicate<JsonNode> predicate) {
        List<JsonNode> found = new ArrayList<>();
        dataset.path(collection).forEach(node -> {
            if (predicate.test(node)) {
                found.add(node);
            }
        });
        return found;
    }

    private static boolean matches(JsonNode node, String field, String expected) {
        return expected == null || expected.equals(node.path(field).asString());
    }

    private ObjectNode page(List<JsonNode> items, Map<String, String> query) {
        int limit = Integer.parseInt(query.getOrDefault("limit", "20"));
        int offset = Integer.parseInt(query.getOrDefault("offset", "0"));
        ArrayNode slice = jsonMapper.createArrayNode();
        items.stream().skip(offset).limit(limit).forEach(slice::add);
        ObjectNode page = jsonMapper.createObjectNode();
        page.set("items", slice);
        page.put("total", items.size());
        page.put("limit", limit);
        page.put("offset", offset);
        return page;
    }

    private void respond(HttpExchange exchange, int status, JsonNode body) throws IOException {
        byte[] bytes = jsonMapper.writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static Map<String, String> query(String raw) {
        if (raw == null || raw.isBlank()) {
            return Map.of();
        }
        return Arrays.stream(raw.split("&"))
                .map(pair -> pair.split("=", 2))
                .collect(Collectors.toMap(pair -> decode(pair[0]), pair -> pair.length > 1 ? decode(pair[1]) : "", (first, second) -> second,
                        HashMap::new));
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}

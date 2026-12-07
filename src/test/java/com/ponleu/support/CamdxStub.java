package com.ponleu.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public final class CamdxStub {

    private static final String EMPTY_PAGE = "{\"data\":[],\"pagination\":{\"hasMore\":false,\"nextCursor\":null}}";

    private final HttpServer server;
    private final Map<String, String> households = new ConcurrentHashMap<>();
    private final Deque<String> mlvtPages = new ConcurrentLinkedDeque<>();
    private final AtomicInteger idpoorFailures = new AtomicInteger();
    private final AtomicInteger transactions = new AtomicInteger();
    private final String run = UUID.randomUUID().toString().substring(0, 8);
    private final Map<String, String> lastHeaders = new ConcurrentHashMap<>();

    private CamdxStub(HttpServer server) {
        this.server = server;
    }

    public static CamdxStub start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            CamdxStub stub = new CamdxStub(server);
            server.createContext("/camdx/v1/idpoor/households/status", stub::idpoor);
            server.createContext("/camdx/v1/mlvt/returnees", stub::mlvt);
            server.start();
            return stub;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public String baseUrl() {
        return "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort();
    }

    public void household(String personId, String json) {
        households.put(personId, json);
    }

    public void failIdpoor(int times) {
        idpoorFailures.set(times);
    }

    public void enqueueMlvtPage(String json) {
        mlvtPages.add(json);
    }

    public String lastHeader(String name) {
        return lastHeaders.get(name.toLowerCase());
    }

    private void idpoor(HttpExchange exchange) throws IOException {
        remember(exchange);
        if (idpoorFailures.getAndUpdate(remaining -> Math.max(0, remaining - 1)) > 0) {
            respond(exchange, 503, "{\"error\":\"IDPoor unavailable\"}");
            return;
        }
        String personId = query(exchange).get("personId");
        respond(exchange, 200, households.getOrDefault(personId,
                "{\"personId\":\"" + personId + "\",\"identityMatchStatus\":\"NOT_MATCHED\"}"));
    }

    private void mlvt(HttpExchange exchange) throws IOException {
        remember(exchange);
        String page = mlvtPages.poll();
        respond(exchange, 200, page == null ? EMPTY_PAGE : page);
    }

    private void remember(HttpExchange exchange) {
        exchange.getRequestHeaders().forEach((name, values) -> lastHeaders.put(name.toLowerCase(), String.join(",", values)));
    }

    private void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.getResponseHeaders().add("X-Transaction-Id", "STUB-" + run + "-" + transactions.incrementAndGet());
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    private static Map<String, String> query(HttpExchange exchange) {
        String raw = exchange.getRequestURI().getRawQuery();
        if (raw == null) {
            return Map.of();
        }
        return Arrays.stream(raw.split("&"))
                .map(pair -> pair.split("=", 2))
                .collect(Collectors.toMap(
                        pair -> URLDecoder.decode(pair[0], StandardCharsets.UTF_8),
                        pair -> pair.length > 1 ? URLDecoder.decode(pair[1], StandardCharsets.UTF_8) : "",
                        (left, right) -> right));
    }
}

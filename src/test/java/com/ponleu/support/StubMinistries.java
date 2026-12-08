package com.ponleu.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

public final class StubMinistries {

    public record Received(String path, String client, String apiKey, String body) {
    }

    private final HttpServer server;
    private final List<Received> received = new CopyOnWriteArrayList<>();
    private final AtomicBoolean failing = new AtomicBoolean();

    private StubMinistries(HttpServer server) {
        this.server = server;
    }

    public static StubMinistries start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            StubMinistries stub = new StubMinistries(server);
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

    public List<Received> received() {
        return List.copyOf(received);
    }

    public void failing(boolean value) {
        failing.set(value);
    }

    public void reset() {
        received.clear();
        failing.set(false);
    }

    private void handle(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (failing.get()) {
            reply(exchange, 503, "{\"result\":\"UNAVAILABLE\"}");
            return;
        }
        String path = exchange.getRequestURI().getPath();
        received.add(new Received(path, exchange.getRequestHeaders().getFirst("X-Camdx-Client"), exchange.getRequestHeaders().getFirst("X-Api-Key"), body));
        reply(exchange, 200, path.contains("idpoor") ? "{\"result\":\"UPDATED_EXISTING\",\"householdId\":\"HH001\"}" : "{\"result\":\"RECORD_UPDATED\"}");
    }

    private static void reply(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}

package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;

/** Loopback-only authenticated JSON transport. World dispatch and response IO use separate threads. */
public final class PigmeeHttpEndpoint implements AutoCloseable {
    private final HttpServer server;
    private final ThreadPoolExecutor io = new ThreadPoolExecutor(2, 4, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(32), task -> {
        var thread = new Thread(task, "Pigmee HTTP IO"); thread.setDaemon(true); return thread;
    });
    private final java.util.Set<HttpExchange> exchanges = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Map<String, PigmeeCommandSource> credentials;
    @FunctionalInterface public interface ScopedDispatcher { CompletableFuture<JsonObject> apply(PigmeeCommandSource source, JsonObject request); }
    private final ScopedDispatcher dispatch;
    private volatile boolean closed;
    public PigmeeHttpEndpoint(int port, Map<String, UUID> credentials, BiFunction<UUID, JsonObject, CompletableFuture<JsonObject>> dispatch) throws IOException {
        this(port, (source, request) -> dispatch.apply(source.owner(), request), legacy(credentials));
    }
    public static PigmeeHttpEndpoint scoped(int port, Map<String, PigmeeCommandSource> credentials, ScopedDispatcher dispatch) throws IOException {
        return new PigmeeHttpEndpoint(port, dispatch, credentials);
    }
    private static Map<String, PigmeeCommandSource> legacy(Map<String, UUID> entries) {
        var converted = new java.util.HashMap<String, PigmeeCommandSource>(); entries.forEach((token, owner) -> converted.put(token, PigmeeCommandSource.internal(owner))); return converted;
    }
    private PigmeeHttpEndpoint(int port, ScopedDispatcher dispatch, Map<String, PigmeeCommandSource> credentials) throws IOException {
        if (port < 0 || port > 65535 || credentials.isEmpty() || credentials.size() > 64 || credentials.keySet().stream().anyMatch(token -> token.length() < 32 || token.length() > 256)) throw new IllegalArgumentException("HTTP requires bounded credentials and a valid port");
        this.credentials = Map.copyOf(credentials); this.dispatch = dispatch;
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 16);
        server.setExecutor(io); server.createContext("/v1/command", this::handle); server.start();
    }
    public int port() { return server.getAddress().getPort(); }
    private void handle(HttpExchange exchange) throws IOException {
        if (closed) { reply(exchange, 503, PigmeeCommandDispatcher.result("SERVER_STOPPED")); return; }
        if (!exchange.getRequestURI().getPath().equals("/v1/command") || exchange.getRequestURI().getRawQuery() != null) { reply(exchange, 404, PigmeeCommandDispatcher.result("NOT_FOUND")); return; }
        if (!exchange.getRequestMethod().equals("POST")) { reply(exchange, 405, PigmeeCommandDispatcher.result("POST_REQUIRED")); return; }
        String auth = exchange.getRequestHeaders().getFirst("Authorization"); PigmeeCommandSource source = null;
        if (auth != null && auth.startsWith("Bearer ") && auth.length() <= 263) {
            var supplied = auth.substring(7).getBytes(StandardCharsets.UTF_8);
            for (var credential : credentials.entrySet()) if (MessageDigest.isEqual(supplied, credential.getKey().getBytes(StandardCharsets.UTF_8))) source = credential.getValue();
        }
        if (source == null || exchange.getRequestHeaders().containsKey("Origin")) { reply(exchange, 401, PigmeeCommandDispatcher.result("UNAUTHORIZED")); return; }
        String type = exchange.getRequestHeaders().getFirst("Content-Type");
        if (type == null || !type.toLowerCase(java.util.Locale.ROOT).split(";", 2)[0].trim().equals("application/json")) { reply(exchange, 415, PigmeeCommandDispatcher.result("JSON_REQUIRED")); return; }
        var body = exchange.getRequestBody().readNBytes(32_769);
        if (body.length > 32_768) { reply(exchange, 413, PigmeeCommandDispatcher.result("REQUEST_TOO_LARGE")); return; }
        JsonObject request;
        try { request = parse(new String(body, StandardCharsets.UTF_8)); }
        catch (RuntimeException invalid) { reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return; }
        if (exchanges.size() >= 32) { reply(exchange, 503, PigmeeCommandDispatcher.result("QUEUE_FULL")); return; }
        exchanges.add(exchange);
        CompletableFuture<JsonObject> future;
        try { future = dispatch.apply(source, request); }
        catch (RuntimeException failed) { exchanges.remove(exchange); reply(exchange, 503, PigmeeCommandDispatcher.result("GATEWAY_UNAVAILABLE")); return; }
        future.orTimeout(5, TimeUnit.SECONDS).whenComplete((response, failure) -> {
            try { io.execute(() -> {
                try { reply(exchange, failure == null ? 200 : 504, failure == null ? response : PigmeeCommandDispatcher.result("RESPONSE_UNKNOWN")); }
                catch (IOException ignored) { exchange.close(); }
                finally { exchanges.remove(exchange); }
            }); } catch (java.util.concurrent.RejectedExecutionException stopped) { exchanges.remove(exchange); exchange.close(); }
        });
    }
    public static JsonObject parse(String text) {
        if (text.length() > 32_768) throw new IllegalArgumentException("Request length");
        // Validate nesting before parsing so deeply nested input cannot exhaust the JSON parser's stack.
        int depth = 0; boolean quoted = false, escaped = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) { if (escaped) escaped = false; else if (c == '\\') escaped = true; else if (c == '"') quoted = false; }
            else if (c == '"') quoted = true;
            else if (c == '{' || c == '[') { if (++depth > 16) throw new IllegalArgumentException("Request depth"); }
            else if (c == '}' || c == ']') depth--;
        }
        try {
            var reader = new com.google.gson.stream.JsonReader(new java.io.StringReader(text)); reader.setLenient(false);
            var parsed = read(reader);
            if (!parsed.isJsonObject() || reader.peek() != com.google.gson.stream.JsonToken.END_DOCUMENT) throw new IllegalArgumentException("Object required");
            return parsed.getAsJsonObject();
        } catch (IOException invalid) { throw new IllegalArgumentException("Invalid JSON", invalid); }
    }
    private static com.google.gson.JsonElement read(com.google.gson.stream.JsonReader reader) throws IOException {
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                var object = new JsonObject(); reader.beginObject();
                while (reader.hasNext()) { var name = reader.nextName(); if (object.has(name)) throw new IllegalArgumentException("Duplicate JSON member"); object.add(name, read(reader)); }
                reader.endObject(); yield object;
            }
            case BEGIN_ARRAY -> {
                var array = new com.google.gson.JsonArray(); reader.beginArray(); while (reader.hasNext()) array.add(read(reader)); reader.endArray(); yield array;
            }
            case STRING -> new com.google.gson.JsonPrimitive(reader.nextString());
            case NUMBER -> { var value = reader.nextString(); if (value.length() > 64) throw new IllegalArgumentException("Number length"); yield new com.google.gson.JsonPrimitive(new java.math.BigDecimal(value)); }
            case BOOLEAN -> new com.google.gson.JsonPrimitive(reader.nextBoolean());
            case NULL -> { reader.nextNull(); yield com.google.gson.JsonNull.INSTANCE; }
            default -> throw new IllegalArgumentException("Invalid JSON token");
        };
    }
    private static void reply(HttpExchange exchange, int status, JsonObject response) throws IOException {
        byte[] bytes = response.toString().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8"); exchange.getResponseHeaders().set("Cache-Control", "no-store");
        try { exchange.sendResponseHeaders(status, bytes.length); exchange.getResponseBody().write(bytes); }
        finally { exchange.close(); }
    }
    @Override public void close() { closed = true; server.stop(0); for (var exchange : exchanges) exchange.close(); exchanges.clear(); io.shutdownNow(); }
}

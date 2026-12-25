package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;

/** Loopback-only authenticated JSON transport (/v1/command, /api/v1/*, and /api/v1/events SSE). */
public final class PigmeeHttpEndpoint implements AutoCloseable {
    private final HttpServer server;
    private final ThreadPoolExecutor io = new ThreadPoolExecutor(2, 4, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(32), task -> {
        var thread = new Thread(task, "Pigmee HTTP IO"); thread.setDaemon(true); return thread;
    });
    private final ThreadPoolExecutor sse = new ThreadPoolExecutor(0, PigmeeEventStream.MAX_SUBSCRIBERS, 30, TimeUnit.SECONDS, new SynchronousQueue<>(), task -> {
        var thread = new Thread(task, "Pigmee SSE IO"); thread.setDaemon(true); return thread;
    });
    private final java.util.Set<HttpExchange> exchanges = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final java.util.Set<PigmeeEventStream.Subscription> subscriptions = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Map<String, PigmeeCommandSource> credentials;
    @FunctionalInterface public interface ScopedDispatcher { CompletableFuture<JsonObject> apply(PigmeeCommandSource source, JsonObject request); }
    private final ScopedDispatcher dispatch;
    private final PigmeeEventStream events;
    private volatile boolean closed;

    public PigmeeHttpEndpoint(int port, Map<String, UUID> credentials, BiFunction<UUID, JsonObject, CompletableFuture<JsonObject>> dispatch) throws IOException {
        this(port, (source, request) -> dispatch.apply(source.owner(), request), legacy(credentials), null);
    }

    public PigmeeHttpEndpoint(int port, Map<String, UUID> credentials, BiFunction<UUID, JsonObject, CompletableFuture<JsonObject>> dispatch, PigmeeEventStream events) throws IOException {
        this(port, (source, request) -> dispatch.apply(source.owner(), request), legacy(credentials), events);
    }

    public static PigmeeHttpEndpoint scoped(int port, Map<String, PigmeeCommandSource> credentials, ScopedDispatcher dispatch) throws IOException {
        return new PigmeeHttpEndpoint(port, dispatch, credentials, null);
    }

    public static PigmeeHttpEndpoint scoped(int port, Map<String, PigmeeCommandSource> credentials, ScopedDispatcher dispatch, PigmeeEventStream events) throws IOException {
        return new PigmeeHttpEndpoint(port, dispatch, credentials, events);
    }

    private static Map<String, PigmeeCommandSource> legacy(Map<String, UUID> entries) {
        var converted = new HashMap<String, PigmeeCommandSource>();
        entries.forEach((token, owner) -> converted.put(token, PigmeeCommandSource.internal(owner)));
        return converted;
    }

    private PigmeeHttpEndpoint(int port, ScopedDispatcher dispatch, Map<String, PigmeeCommandSource> credentials, PigmeeEventStream events) throws IOException {
        if (port < 0 || port > 65535 || credentials.isEmpty() || credentials.size() > 64 || credentials.keySet().stream().anyMatch(token -> token.length() < 32 || token.length() > 256)) {
            throw new IllegalArgumentException("HTTP requires bounded credentials and a valid port");
        }
        this.credentials = Map.copyOf(credentials);
        this.dispatch = dispatch;
        this.events = events;
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 16);
        server.setExecutor(io);
        server.createContext("/v1/command", this::handleLegacy);
        server.createContext("/api/v1", this::handleRest);
        server.start();
    }

    public int port() { return server.getAddress().getPort(); }

    private PigmeeCommandSource authenticate(HttpExchange exchange) {
        if (exchange.getRequestHeaders().containsKey("Origin")) return null;
        String auth = exchange.getRequestHeaders().getFirst("Authorization");
        PigmeeCommandSource source = null;
        if (auth != null && auth.startsWith("Bearer ") && auth.length() <= 263) {
            var supplied = auth.substring(7).getBytes(StandardCharsets.UTF_8);
            for (var credential : credentials.entrySet()) {
                if (MessageDigest.isEqual(supplied, credential.getKey().getBytes(StandardCharsets.UTF_8))) source = credential.getValue();
            }
        }
        return source;
    }

    private void handleLegacy(HttpExchange exchange) throws IOException {
        if (closed) { reply(exchange, 503, PigmeeCommandDispatcher.result("SERVER_STOPPED")); return; }
        if (!exchange.getRequestURI().getPath().equals("/v1/command") || exchange.getRequestURI().getRawQuery() != null) { reply(exchange, 404, PigmeeCommandDispatcher.result("NOT_FOUND")); return; }
        if (!exchange.getRequestMethod().equals("POST")) { reply(exchange, 405, PigmeeCommandDispatcher.result("POST_REQUIRED")); return; }
        var source = authenticate(exchange);
        if (source == null) { reply(exchange, 401, PigmeeCommandDispatcher.result("UNAUTHORIZED")); return; }
        JsonObject request = readJsonBody(exchange, true);
        if (request == null) return;
        dispatchAsync(exchange, source, request, false);
    }

    private void handleRest(HttpExchange exchange) throws IOException {
        if (closed) { reply(exchange, 503, PigmeeCommandDispatcher.result("SERVER_STOPPED")); return; }
        var source = authenticate(exchange);
        if (source == null) { reply(exchange, 401, PigmeeCommandDispatcher.result("UNAUTHORIZED")); return; }
        String rawPath = exchange.getRequestURI().getRawPath();
        if (rawPath == null || rawPath.length() > 512 || !rawPath.startsWith("/api/v1/")) {
            reply(exchange, 404, PigmeeCommandDispatcher.result("NOT_FOUND")); return;
        }
        String suffix = rawPath.substring("/api/v1/".length());
        if (suffix.isEmpty() || suffix.endsWith("/") || suffix.contains("//") || suffix.contains("..")) {
            reply(exchange, 404, PigmeeCommandDispatcher.result("NOT_FOUND")); return;
        }
        String[] parts = suffix.split("/");
        for (int i = 0; i < parts.length; i++) {
            try { parts[i] = URLDecoder.decode(parts[i], StandardCharsets.UTF_8); }
            catch (IllegalArgumentException bad) { reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return; }
            if (parts[i].isEmpty() || parts[i].length() > 128) { reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return; }
        }
        Map<String, String> query;
        try { query = parseQuery(exchange.getRequestURI().getRawQuery()); }
        catch (IllegalArgumentException bad) { reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return; }
        String method = exchange.getRequestMethod();

        if (parts.length == 1 && parts[0].equals("events")) {
            if (!method.equals("GET")) { reply(exchange, 405, PigmeeCommandDispatcher.result("METHOD_NOT_ALLOWED")); return; }
            handleEvents(exchange, source, query);
            return;
        }
        if (parts.length == 1 && parts[0].equals("capabilities")) {
            if (!method.equals("GET")) { reply(exchange, 405, PigmeeCommandDispatcher.result("METHOD_NOT_ALLOWED")); return; }
            var req = new JsonObject();
            req.addProperty("protocol_version", 1);
            req.addProperty("operation", "capabilities");
            if (query.containsKey("offset")) {
                try { req.addProperty("offset", Integer.parseInt(query.get("offset"))); }
                catch (NumberFormatException bad) { reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return; }
            }
            dispatchRest(exchange, source, req, query);
            return;
        }
        if (parts.length == 1 && parts[0].equals("actors")) {
            if (!method.equals("GET")) { reply(exchange, 405, PigmeeCommandDispatcher.result("METHOD_NOT_ALLOWED")); return; }
            var req = new JsonObject();
            req.addProperty("protocol_version", 1);
            req.addProperty("operation", "pigmee.list");
            try {
                if (query.containsKey("offset")) req.addProperty("offset", Integer.parseInt(query.get("offset")));
                if (query.containsKey("limit")) req.addProperty("limit", Integer.parseInt(query.get("limit")));
                if (query.containsKey("state")) req.addProperty("state", query.get("state"));
                if (query.containsKey("summary")) {
                    String value = query.get("summary");
                    if (!value.equals("true") && !value.equals("false")) throw new IllegalArgumentException();
                    req.addProperty("summary", Boolean.parseBoolean(value));
                }
            } catch (IllegalArgumentException bad) {
                reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST"));
                return;
            }
            dispatchRest(exchange, source, req, query);
            return;
        }
        if (parts.length == 2 && parts[0].equals("actors")) {
            if (!method.equals("GET")) { reply(exchange, 405, PigmeeCommandDispatcher.result("METHOD_NOT_ALLOWED")); return; }
            var req = new JsonObject();
            req.addProperty("protocol_version", 1);
            req.addProperty("operation", "pigmee.status");
            req.addProperty("actor_id", parts[1]);
            dispatchRest(exchange, source, req, query);
            return;
        }
        if (parts.length == 3 && parts[0].equals("actors") && parts[2].equals("sessions")) {
            if (!method.equals("POST")) { reply(exchange, 405, PigmeeCommandDispatcher.result("METHOD_NOT_ALLOWED")); return; }
            JsonObject req = readJsonBody(exchange, true);
            if (req == null) return;
            if (!bindField(req, "actor_id", parts[1])) { reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return; }
            if (!req.has("protocol_version")) req.addProperty("protocol_version", 1);
            req.addProperty("operation", req.has("previous_controller_id") ? "pigmee.transfer_control" : "pigmee.acquire");
            dispatchRest(exchange, source, req, query);
            return;
        }
        if (parts.length == 2 && parts[0].equals("sessions")) {
            if (!method.equals("DELETE")) { reply(exchange, 405, PigmeeCommandDispatcher.result("METHOD_NOT_ALLOWED")); return; }
            JsonObject req = readJsonBody(exchange, false);
            if (req == null) return;
            if (!bindField(req, "session_id", parts[1])) { reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return; }
            for (String key : new String[]{"server_id", "request_id", "actor_id", "generation", "world_id"}) {
                if (!req.has(key) && query.containsKey(key)) req.addProperty(key, query.get(key));
            }
            if (!req.has("generation")) req.addProperty("generation", parts[1]);
            if (!req.has("protocol_version")) req.addProperty("protocol_version", 1);
            req.addProperty("operation", "pigmee.release");
            dispatchRest(exchange, source, req, query);
            return;
        }
        if (parts.length == 3 && parts[0].equals("actors") && parts[2].equals("commands")) {
            if (!method.equals("POST")) { reply(exchange, 405, PigmeeCommandDispatcher.result("METHOD_NOT_ALLOWED")); return; }
            JsonObject req = readJsonBody(exchange, true);
            if (req == null) return;
            if (!req.has("operation") || !bindField(req, "actor_id", parts[1])) { reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return; }
            if (!req.has("protocol_version")) req.addProperty("protocol_version", 1);
            dispatchRest(exchange, source, req, query);
            return;
        }
        if (parts.length == 2 && parts[0].equals("requests")) {
            if (!method.equals("GET")) { reply(exchange, 405, PigmeeCommandDispatcher.result("METHOD_NOT_ALLOWED")); return; }
            var req = new JsonObject();
            req.addProperty("protocol_version", 1);
            req.addProperty("operation", "pigmee.receipt");
            req.addProperty("original_request_id", parts[1]);
            if (query.containsKey("server_id")) req.addProperty("server_id", query.get("server_id"));
            dispatchRest(exchange, source, req, query);
            return;
        }
        if (parts.length == 2 && parts[0].equals("tasks")) {
            if (!method.equals("GET")) { reply(exchange, 405, PigmeeCommandDispatcher.result("METHOD_NOT_ALLOWED")); return; }
            var req = new JsonObject();
            req.addProperty("protocol_version", 1);
            req.addProperty("operation", "pigmee.task_status");
            req.addProperty("task_id", parts[1]);
            if (query.containsKey("actor_id")) req.addProperty("actor_id", query.get("actor_id"));
            dispatchRest(exchange, source, req, query);
            return;
        }
        if (parts.length == 3 && parts[0].equals("tasks") && parts[2].equals("cancel")) {
            if (!method.equals("POST")) { reply(exchange, 405, PigmeeCommandDispatcher.result("METHOD_NOT_ALLOWED")); return; }
            JsonObject req = readJsonBody(exchange, true);
            if (req == null) return;
            if (!bindField(req, "task_id", parts[1])) { reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return; }
            if (!req.has("protocol_version")) req.addProperty("protocol_version", 1);
            if (req.has("operation")) {
                if (!req.get("operation").isJsonPrimitive() || !req.get("operation").getAsJsonPrimitive().isString()) {
                    reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return;
                }
                String op = req.get("operation").getAsString();
                if (!op.equals("pigmee.cancel") && !op.equals("ae2.cancel")) {
                    reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return;
                }
            } else {
                req.addProperty("operation", "pigmee.cancel");
            }
            dispatchRest(exchange, source, req, query);
            return;
        }
        reply(exchange, 404, PigmeeCommandDispatcher.result("NOT_FOUND"));
    }

    private void dispatchRest(HttpExchange exchange, PigmeeCommandSource source, JsonObject request,
            Map<String, String> query) throws IOException {
        if (query.containsKey("world_id") && !bindField(request, "world_id", query.get("world_id"))) {
            reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST"));
            return;
        }
        dispatchAsync(exchange, source, request, true);
    }

    private void handleEvents(HttpExchange exchange, PigmeeCommandSource source, Map<String, String> query) throws IOException {
        if (events == null) { reply(exchange, 404, PigmeeCommandDispatcher.result("UNSUPPORTED_OPERATION")); return; }
        if (query.containsKey("world_id") && !events.matchesWorld(query.get("world_id"))) {
            reply(exchange, 409, PigmeeCommandDispatcher.result("STALE_SERVER"));
            return;
        }
        Long lastEventId = null;
        String header = exchange.getRequestHeaders().getFirst("Last-Event-ID");
        if (header == null || header.isBlank()) header = query.get("last_event_id");
        if (header != null && !header.isBlank()) {
            try { lastEventId = Long.parseLong(header.trim()); }
            catch (NumberFormatException bad) { reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return; }
        }
        var subscription = events.subscribe(source, lastEventId);
        if (subscription == null) { reply(exchange, 503, PigmeeCommandDispatcher.result("QUEUE_FULL")); return; }
        exchanges.add(exchange);
        subscriptions.add(subscription);
        try {
            sse.execute(() -> streamEvents(exchange, subscription));
        } catch (RejectedExecutionException full) {
            subscriptions.remove(subscription);
            subscription.close();
            exchanges.remove(exchange);
            reply(exchange, 503, PigmeeCommandDispatcher.result("QUEUE_FULL"));
        }
    }

    private void streamEvents(HttpExchange exchange, PigmeeEventStream.Subscription subscription) {
        try (subscription) {
            exchange.getResponseHeaders().set("Content-Type", "text/event-stream; charset=utf-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.getResponseHeaders().set("X-Accel-Buffering", "no");
            exchange.sendResponseHeaders(200, 0);
            OutputStream out = exchange.getResponseBody();
            out.write(": connected\n\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
            while (!closed && !subscription.isClosed()) {
                var event = subscription.poll(5, TimeUnit.SECONDS);
                if (closed || subscription.isClosed()) break;
                if (event != null) {
                    String frame = "id: " + event.id() + "\nevent: " + event.type() + "\ndata: " + event.payload() + "\n\n";
                    out.write(frame.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                } else {
                    out.write(": keepalive\n\n".getBytes(StandardCharsets.UTF_8));
                    out.flush();
                }
            }
        } catch (IOException | InterruptedException ignored) {
            if (Thread.currentThread().isInterrupted()) Thread.currentThread().interrupt();
        } finally {
            subscriptions.remove(subscription);
            exchanges.remove(exchange);
            exchange.close();
        }
    }

    private JsonObject readJsonBody(HttpExchange exchange, boolean required) throws IOException {
        String type = exchange.getRequestHeaders().getFirst("Content-Type");
        var body = exchange.getRequestBody().readNBytes(32_769);
        if (body.length > 32_768) { reply(exchange, 413, PigmeeCommandDispatcher.result("REQUEST_TOO_LARGE")); return null; }
        if (body.length == 0 && !required) return new JsonObject();
        if (type == null || !type.toLowerCase(Locale.ROOT).split(";", 2)[0].trim().equals("application/json")) {
            reply(exchange, 415, PigmeeCommandDispatcher.result("JSON_REQUIRED")); return null;
        }
        try { return parse(new String(body, StandardCharsets.UTF_8)); }
        catch (RuntimeException invalid) { reply(exchange, 400, PigmeeCommandDispatcher.result("INVALID_REQUEST")); return null; }
    }

    private static boolean bindField(JsonObject request, String field, String expected) {
        if (request.has(field)) {
            if (!request.get(field).isJsonPrimitive() || !request.get(field).getAsJsonPrimitive().isString()
                    || !request.get(field).getAsString().equals(expected)) return false;
        } else {
            request.addProperty(field, expected);
        }
        return true;
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        var result = new HashMap<String, String>();
        if (rawQuery == null || rawQuery.isEmpty()) return result;
        if (rawQuery.length() > 512) throw new IllegalArgumentException("Query too long");
        String[] pairs = rawQuery.split("&");
        if (pairs.length > 8) throw new IllegalArgumentException("Too many query parameters");
        for (String pair : pairs) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            String key = URLDecoder.decode(eq < 0 ? pair : pair.substring(0, eq), StandardCharsets.UTF_8);
            String value = eq < 0 ? "" : URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            if (key.isEmpty() || result.containsKey(key)) throw new IllegalArgumentException("Invalid query parameter");
            result.put(key, value);
        }
        return result;
    }

    private void dispatchAsync(HttpExchange exchange, PigmeeCommandSource source, JsonObject request, boolean restStatus) throws IOException {
        if (exchanges.size() >= 32) { reply(exchange, 503, PigmeeCommandDispatcher.result("QUEUE_FULL")); return; }
        exchanges.add(exchange);
        CompletableFuture<JsonObject> future;
        try { future = dispatch.apply(source, request); }
        catch (RuntimeException failed) { exchanges.remove(exchange); reply(exchange, 503, PigmeeCommandDispatcher.result("GATEWAY_UNAVAILABLE")); return; }
        future.orTimeout(5, TimeUnit.SECONDS).whenComplete((response, failure) -> {
            try {
                io.execute(() -> {
                    try {
                        if (failure != null || response == null) {
                            reply(exchange, 504, PigmeeCommandDispatcher.result("RESPONSE_UNKNOWN"));
                        } else {
                            int code = 200;
                            if (restStatus && exchange.getRequestMethod().equals("POST")
                                    && response.has("status") && response.get("status").isJsonPrimitive()) {
                                String status = response.get("status").getAsString();
                                if (status.equals("ACCEPTED") || status.equals("RUNNING")) code = 202;
                            }
                            reply(exchange, code, response);
                        }
                    } catch (IOException ignored) { exchange.close(); }
                    finally { exchanges.remove(exchange); }
                });
            } catch (RejectedExecutionException stopped) { exchanges.remove(exchange); exchange.close(); }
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
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        try { exchange.sendResponseHeaders(status, bytes.length); exchange.getResponseBody().write(bytes); }
        finally { exchange.close(); }
    }

    @Override public void close() {
        closed = true;
        for (var subscription : subscriptions) subscription.close();
        subscriptions.clear();
        server.stop(0);
        for (var exchange : exchanges) exchange.close();
        exchanges.clear();
        sse.shutdownNow();
        io.shutdownNow();
    }
}

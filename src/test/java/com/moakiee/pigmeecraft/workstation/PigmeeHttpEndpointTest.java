package com.moakiee.pigmeecraft.workstation;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonObject;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class PigmeeHttpEndpointTest {
    @Test void strictJsonRejectsDuplicateMembersAndMalformedInputs() {
        for (String text : new String[] {"[]", "{\"a\":1,\"a\":2}", "{a:1}", "{\"a\":NaN}", "{}{}", "{\"a\":01}", "{\"a\":1,}"}) assertThrows(IllegalArgumentException.class, () -> PigmeeHttpEndpoint.parse(text), text);
        var parsed = PigmeeHttpEndpoint.parse("{\"a\":[1,true,null,\"{\\\"x\\\"}\"]}"); assertEquals(4, parsed.getAsJsonArray("a").size());
        assertThrows(IllegalArgumentException.class, () -> PigmeeHttpEndpoint.parse("{\"x\":" + "[".repeat(17) + "0" + "]".repeat(17) + "}"));
    }
    @Test void realHttpAuthenticatesBoundsAndClosesItsPort() throws Exception {
        var owner = UUID.randomUUID(); String token = "test-only-" + UUID.randomUUID();
        int port;
        try (var endpoint = new PigmeeHttpEndpoint(0, Map.of(token, owner), (principal, request) -> { assertEquals(owner, principal); var result = new JsonObject(); result.addProperty("status", "COMPLETED"); return CompletableFuture.completedFuture(result); })) {
            port = endpoint.port(); var client = HttpClient.newHttpClient(); var uri = URI.create("http://127.0.0.1:" + port + "/v1/command");
            assertEquals(200, client.send(post(uri, token, "{}"), HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(401, client.send(post(uri, "wrong", "{}"), HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(400, client.send(post(uri, token, "{\"x\":1,\"x\":2}"), HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(413, client.send(post(uri, token, " ".repeat(32_769)), HttpResponse.BodyHandlers.ofString()).statusCode());
            var browser = HttpRequest.newBuilder(uri).header("Authorization", "Bearer " + token).header("Content-Type", "application/json").header("Origin", "https://example.test").POST(HttpRequest.BodyPublishers.ofString("{}")).build();
            assertEquals(401, client.send(browser, HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(405, client.send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        }
        try (var reopened = new PigmeeHttpEndpoint(port, Map.of(token, owner), (principal, request) -> CompletableFuture.completedFuture(new JsonObject()))) { assertEquals(port, reopened.port()); }
    }
    @Test void queuedWorkIsBoundedCancelableAndCompletesOnShutdown() {
        var queue = new PigmeeCommandQueue(); var owner = UUID.randomUUID(); var request = new JsonObject();
        var waiting = new java.util.ArrayList<CompletableFuture<JsonObject>>(); for (int i = 0; i < 32; i++) waiting.add(queue.submit(owner, request));
        assertEquals("QUEUE_FULL", queue.submit(owner, request).join().get("status").getAsString());
        waiting.getFirst().cancel(false); queue.close();
        for (var future : waiting.subList(1, 32)) assertEquals("SERVER_STOPPED", future.join().get("status").getAsString());
        assertEquals("SERVER_STOPPED", queue.submit(owner, request).join().get("status").getAsString());
    }
    @Test void restRoutesReturn202ForAsyncAndValidatePathBindings() throws Exception {
        var owner = UUID.randomUUID();
        var actor = UUID.randomUUID();
        var session = UUID.randomUUID();
        var task = UUID.randomUUID();
        String token = "rest-only-" + UUID.randomUUID();
        try (var endpoint = new PigmeeHttpEndpoint(0, Map.of(token, owner), (principal, request) -> {
            assertEquals(owner, principal);
            String op = request.get("operation").getAsString();
            var result = new JsonObject();
            result.addProperty("echo_operation", op);
            result.add("request", request);
            if (request.has("actor_id")) result.add("echo_actor", request.get("actor_id"));
            if (request.has("session_id")) result.add("echo_session", request.get("session_id"));
            if (request.has("task_id")) result.add("echo_task", request.get("task_id"));
            if (request.has("original_request_id")) result.add("echo_request", request.get("original_request_id"));
            result.addProperty("status", op.equals("pigmee.wait") ? "ACCEPTED" : "COMPLETED");
            return CompletableFuture.completedFuture(result);
        })) {
            var client = HttpClient.newHttpClient();
            String base = "http://127.0.0.1:" + endpoint.port() + "/api/v1";

            var caps = client.send(get(URI.create(base + "/capabilities?offset=0"), token), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, caps.statusCode());
            assertEquals("capabilities", PigmeeHttpEndpoint.parse(caps.body()).get("echo_operation").getAsString());

            var actors = client.send(get(URI.create(base + "/actors"), token), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, actors.statusCode());
            assertEquals("pigmee.list", PigmeeHttpEndpoint.parse(actors.body()).get("echo_operation").getAsString());

            var page = client.send(get(URI.create(base + "/actors?offset=16&limit=4&state=DORMANT&summary=true&world_id=test"), token), HttpResponse.BodyHandlers.ofString());
            var query = PigmeeHttpEndpoint.parse(page.body()).getAsJsonObject("request");
            assertEquals(16, query.get("offset").getAsInt());
            assertEquals(4, query.get("limit").getAsInt());
            assertEquals("DORMANT", query.get("state").getAsString());
            assertTrue(query.get("summary").getAsBoolean());
            assertEquals("test", query.get("world_id").getAsString());
            assertEquals(400, client.send(get(URI.create(base + "/actors?summary=oops"), token), HttpResponse.BodyHandlers.ofString()).statusCode());
            var status = client.send(get(URI.create(base + "/actors/" + actor), token), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, status.statusCode());
            assertEquals(actor.toString(), PigmeeHttpEndpoint.parse(status.body()).get("echo_actor").getAsString());

            var acquire = client.send(post(URI.create(base + "/actors/" + actor + "/sessions"), token, "{\"request_id\":\"r1\"}"), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, acquire.statusCode());
            assertEquals("pigmee.acquire", PigmeeHttpEndpoint.parse(acquire.body()).get("echo_operation").getAsString());

            var mismatch = client.send(post(URI.create(base + "/actors/" + actor + "/commands"), token, "{\"actor_id\":\"" + UUID.randomUUID() + "\",\"operation\":\"pigmee.wait\"}"), HttpResponse.BodyHandlers.ofString());
            assertEquals(400, mismatch.statusCode());

            var asyncCmd = client.send(post(URI.create(base + "/actors/" + actor + "/commands"), token, "{\"operation\":\"pigmee.wait\",\"ticks\":10}"), HttpResponse.BodyHandlers.ofString());
            assertEquals(202, asyncCmd.statusCode());
            assertEquals("ACCEPTED", PigmeeHttpEndpoint.parse(asyncCmd.body()).get("status").getAsString());

            var receipt = client.send(get(URI.create(base + "/requests/op-42"), token), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, receipt.statusCode());
            assertEquals("op-42", PigmeeHttpEndpoint.parse(receipt.body()).get("echo_request").getAsString());

            var taskQuery = client.send(get(URI.create(base + "/tasks/" + task), token), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, taskQuery.statusCode());
            assertEquals(task.toString(), PigmeeHttpEndpoint.parse(taskQuery.body()).get("echo_task").getAsString());

            var cancel = client.send(post(URI.create(base + "/tasks/" + task + "/cancel"), token, "{}"), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, cancel.statusCode());
            assertEquals("pigmee.cancel", PigmeeHttpEndpoint.parse(cancel.body()).get("echo_operation").getAsString());

            var release = client.send(HttpRequest.newBuilder(URI.create(base + "/sessions/" + session + "?request_id=rel1")).timeout(Duration.ofSeconds(5)).header("Authorization", "Bearer " + token).DELETE().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, release.statusCode());
            assertEquals("pigmee.release", PigmeeHttpEndpoint.parse(release.body()).get("echo_operation").getAsString());
            assertEquals(session.toString(), PigmeeHttpEndpoint.parse(release.body()).get("echo_session").getAsString());

            assertEquals(405, client.send(post(URI.create(base + "/capabilities"), token, "{}"), HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(404, client.send(get(URI.create(base + "/unknown"), token), HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(404, client.send(get(URI.create(base + "/events"), token), HttpResponse.BodyHandlers.ofString()).statusCode());
        }
    }

    @Test void sseStreamFiltersByScopeReplaysWindowAndSignalsResync() throws Exception {
        var owner = UUID.randomUUID();
        var stranger = UUID.randomUUID();
        var allowedActor = UUID.randomUUID();
        var hiddenActor = UUID.randomUUID();
        String token = "sse-scoped-" + UUID.randomUUID();
        var source = new PigmeeCommandSource(owner, UUID.randomUUID(), "server", java.util.Set.of(allowedActor), java.util.Set.of(), true, () -> true);
        try (var stream = new PigmeeEventStream();
             var endpoint = PigmeeHttpEndpoint.scoped(0, Map.of(token, source), (src, req) -> CompletableFuture.completedFuture(PigmeeCommandDispatcher.result("COMPLETED")), stream)) {
            var p1 = new JsonObject(); p1.addProperty("state", "ACTIVE");
            var e1 = stream.publish("loading", owner, allowedActor, p1);
            var p2 = new JsonObject(); p2.addProperty("state", "HIDDEN");
            stream.publish("loading", owner, hiddenActor, p2);
            stream.publish("loading", stranger, allowedActor, p2);
            var p3 = new JsonObject(); p3.addProperty("action", "acquired");
            var e3 = stream.publish("lease", owner, allowedActor, p3);

            var client = HttpClient.newHttpClient();
            URI eventsUri = URI.create("http://127.0.0.1:" + endpoint.port() + "/api/v1/events");
            stream.bindWorld("current");
            var wrongWorld = client.send(get(URI.create(eventsUri + "?world_id=other"), token), HttpResponse.BodyHandlers.ofString());
            assertEquals(409, wrongWorld.statusCode());
            assertEquals("STALE_SERVER", PigmeeHttpEndpoint.parse(wrongWorld.body()).get("status").getAsString());
            assertEquals(0, stream.subscriberCount());
            var replayReq = HttpRequest.newBuilder(eventsUri).timeout(Duration.ofSeconds(5))
                    .header("Authorization", "Bearer " + token).header("Last-Event-ID", String.valueOf(e1.id())).GET().build();
            var replayResp = client.send(replayReq, HttpResponse.BodyHandlers.ofInputStream());
            assertEquals(200, replayResp.statusCode());
            try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(replayResp.body(), java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                StringBuilder buf = new StringBuilder();
                while ((line = reader.readLine()) != null) {
                    buf.append(line).append('\n');
                    if (buf.toString().contains("event: lease") && line.isEmpty()) break;
                }
                String text = buf.toString();
                assertTrue(text.contains("id: " + e3.id()), text);
                assertTrue(text.contains("event: lease"), text);
                assertFalse(text.contains("HIDDEN"), "out-of-scope or foreign owner events must not leak");
            }

            // Overflow the retention window to trigger resync_required for stale Last-Event-ID.
            for (int i = 0; i < PigmeeEventStream.RETENTION_WINDOW + 10; i++) {
                var item = new JsonObject(); item.addProperty("step", i);
                stream.publish("task", owner, allowedActor, item);
            }
            var staleReq = HttpRequest.newBuilder(eventsUri).timeout(Duration.ofSeconds(5))
                    .header("Authorization", "Bearer " + token).header("Last-Event-ID", String.valueOf(e1.id())).GET().build();
            var staleResp = client.send(staleReq, HttpResponse.BodyHandlers.ofInputStream());
            assertEquals(200, staleResp.statusCode());
            try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(staleResp.body(), java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                StringBuilder buf = new StringBuilder();
                while ((line = reader.readLine()) != null) {
                    buf.append(line).append('\n');
                    if (buf.toString().contains("event: resync_required") && line.isEmpty()) break;
                }
                String text = buf.toString();
                assertTrue(text.contains("event: resync_required"), text);
                assertTrue(text.contains("RESYNC_REQUIRED"), text);
            }

            // Verify bounded subscriber cap on a clean stream and HTTP 503 when saturated.
            try (var capped = new PigmeeEventStream();
                 var cappedEndpoint = PigmeeHttpEndpoint.scoped(0, Map.of(token, source), (src, req) -> CompletableFuture.completedFuture(PigmeeCommandDispatcher.result("COMPLETED")), capped)) {
                var subs = new java.util.ArrayList<PigmeeEventStream.Subscription>();
                try {
                    for (int i = 0; i < PigmeeEventStream.MAX_SUBSCRIBERS; i++) {
                        var sub = capped.subscribe(source, null);
                        assertNotNull(sub);
                        subs.add(sub);
                    }
                    assertNull(capped.subscribe(source, null), "subscribers beyond MAX_SUBSCRIBERS must be rejected");
                    var fullResp = client.send(get(URI.create("http://127.0.0.1:" + cappedEndpoint.port() + "/api/v1/events"), token), HttpResponse.BodyHandlers.ofString());
                    assertEquals(503, fullResp.statusCode());
                    assertEquals("QUEUE_FULL", PigmeeHttpEndpoint.parse(fullResp.body()).get("status").getAsString());
                } finally {
                    for (var sub : subs) sub.close();
                }
                assertEquals(0, capped.subscriberCount());
            }
        }
    }

    private static HttpRequest get(URI uri, String token) { return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).header("Authorization", "Bearer " + token).GET().build(); }
    private static HttpRequest post(URI uri, String token, String body) { return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).header("Authorization", "Bearer " + token).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build(); }
}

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
    private static HttpRequest post(URI uri, String token, String body) { return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).header("Authorization", "Bearer " + token).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build(); }
}

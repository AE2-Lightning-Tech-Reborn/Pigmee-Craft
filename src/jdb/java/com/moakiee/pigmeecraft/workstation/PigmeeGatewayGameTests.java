package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_gateway")
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeGatewayGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void badPortOverrideLeavesGameRunning(GameTestHelper h) {
        var prop = PigmeeGatewaySettings.SERVER_PORT_PROP;
        String previous = System.setProperty(prop, "invalid");
        try {
            var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer());
            manager.startGateway();
            h.assertTrue(manager.httpPort() == -1, "invalid port disables only the gateway");
            h.succeed();
        } finally {
            if (previous == null) System.clearProperty(prop);
            else System.setProperty(prop, previous);
        }
    }

    private static final java.util.List<PigmeeHttpEndpoint> endpoints = new java.util.ArrayList<>();
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { for (var endpoint : endpoints) endpoint.close(); endpoints.clear(); }
    @GameTest(template = "empty", timeoutTicks = 1000)
    public static void realHttpSharesWorldLedgerAcrossEndpoints(GameTestHelper h) throws Exception {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var dispatcher = manager.commands();
        var owner = UUID.randomUUID(); var stranger = UUID.randomUUID(); String token = "gateway-fixture-" + UUID.randomUUID();
        var actor = PigmeeCommandGameTests.actor(h, owner, 30008); actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
        var first = new PigmeeHttpEndpoint(0, Map.of(token, owner), manager.commandQueue()::submit);
        var second = new PigmeeHttpEndpoint(0, Map.of(token, owner, "stranger-fixture-00000000000000000", stranger), manager.commandQueue()::submit);
        endpoints.add(first); endpoints.add(second);
        var acquire = PigmeeCommandGameTests.request(dispatcher, "pigmee.acquire", actor.getUUID());
        await(h, send(first, token, acquire), lease -> {
            h.assertTrue(PigmeeCommandGameTests.status(lease).equals("COMPLETED"), "HTTP acquired an offline-owner body without a client");
            var drop = PigmeeCommandGameTests.controlled(dispatcher, "pigmee.interact", actor.getUUID(), lease);
            drop.addProperty("action", 11); drop.addProperty("yaw", 0); drop.addProperty("pitch", 0);
            var a = send(first, token, drop); var b = send(second, token, drop);
            await(h, a.thenCombine(b, (left, right) -> { h.assertTrue(left.equals(right), "both transports receive the same receipt"); return left; }), response -> {
                h.assertTrue(PigmeeCommandGameTests.status(response).equals("COMPLETED") && actor.getMainHandItem().isEmpty(), "the real body stack is consumed once");
                var query = PigmeeCommandGameTests.request(dispatcher, "pigmee.receipt", null); query.addProperty("original_request_id", drop.get("request_id").getAsString());
                await(h, send(second, token, query), receipt -> {
                    h.assertTrue(receipt.equals(response), "receipt remains queryable after a response is lost");
                    var foreign = PigmeeCommandGameTests.request(dispatcher, "pigmee.status", actor.getUUID());
                    await(h, send(second, "stranger-fixture-00000000000000000", foreign), rejected -> {
                        h.assertTrue(PigmeeCommandGameTests.status(rejected).equals("NO_CONTROL"), "authenticated stranger cannot inspect another actor");
                        first.close(); second.close(); endpoints.remove(first); endpoints.remove(second); manager.deactivate(actor.getUUID()); h.succeed();
                    }, 0);
                }, 0);
            }, 0);
        }, 0);
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void disconnectedCanceledAndStoppedQueuesNeverMutateWorld(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var dispatcher = manager.commands(); var owner = UUID.randomUUID();
        var actor = PigmeeCommandGameTests.actor(h, owner, 30200); var queue = new PigmeeCommandQueue();
        var acquire = PigmeeCommandGameTests.request(dispatcher, "pigmee.acquire", actor.getUUID());
        var disconnected = queue.submit(owner, acquire, () -> false); queue.drain(dispatcher);
        h.assertTrue(PigmeeCommandGameTests.status(disconnected.join()).equals("SOURCE_DISCONNECTED") && !dispatcher.controlsActor(actor.getUUID()), "disconnected game connection fails before acquiring control");
        var canceled = queue.submit(owner, acquire); canceled.cancel(false); queue.drain(dispatcher);
        h.assertTrue(!dispatcher.controlsActor(actor.getUUID()), "timed out queued request cannot execute");
        var stopped = queue.submit(owner, acquire); queue.close();
        h.assertTrue(PigmeeCommandGameTests.status(stopped.join()).equals("SERVER_STOPPED") && !dispatcher.controlsActor(actor.getUUID()), "shutdown settles pending futures without creating a lease");
        manager.deactivate(actor.getUUID()); h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 1000)
    public static void scopedHttpTokenCannotEscalateActorOrOperation(GameTestHelper h) throws Exception {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var owner = UUID.randomUUID();
        var actor = PigmeeCommandGameTests.actor(h, owner, 30300); var other = PigmeeCommandGameTests.actor(h, owner, 30332);
        String token = "scoped-gateway-fixture-" + UUID.randomUUID();
        var source = new PigmeeCommandSource(owner, UUID.randomUUID(), "client", java.util.Set.of(actor.getUUID()), java.util.Set.of("pigmee.status"), false, () -> true);
        var endpoint = PigmeeHttpEndpoint.scoped(0, Map.of(token, source), manager.commandQueue()::submit); endpoints.add(endpoint);
        var status = PigmeeCommandGameTests.request(manager.commands(), "pigmee.status", actor.getUUID());
        await(h, send(endpoint, token, status), response -> {
            h.assertTrue(PigmeeCommandGameTests.status(response).equals("COMPLETED"), "scoped credential reads its authorized actor");
            var forbidden = status.deepCopy(); forbidden.addProperty("actor_id", other.getUUID().toString()); forbidden.addProperty("owner_id", owner.toString());
            await(h, send(endpoint, token, forbidden), denied -> {
                h.assertTrue(PigmeeCommandGameTests.status(denied).equals("NO_CONTROL"), "JSON owner field cannot broaden actor scope");
                var acquire = PigmeeCommandGameTests.request(manager.commands(), "pigmee.acquire", actor.getUUID());
                await(h, send(endpoint, token, acquire), blocked -> {
                    h.assertTrue(PigmeeCommandGameTests.status(blocked).equals("NO_CONTROL") && !manager.commands().controlsActor(actor.getUUID()), "token cannot acquire outside its operation scope");
                    endpoint.close(); endpoints.remove(endpoint); manager.deactivate(actor.getUUID()); manager.deactivate(other.getUUID()); h.succeed();
                }, 0);
            }, 0);
        }, 0);
    }
    @GameTest(template = "empty", timeoutTicks = 1000)
    public static void restApiAndSseLifecycleMatchesAuthoritativeState(GameTestHelper h) throws Exception {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer());
        var owner = UUID.randomUUID();
        String token = "rest-sse-fixture-" + UUID.randomUUID();
        var actor = PigmeeCommandGameTests.actor(h, owner, 30400);
        UUID actorId = actor.getUUID();
        var endpoint = new PigmeeHttpEndpoint(0, Map.of(token, owner), manager.commandQueue()::submit, manager.events());
        endpoints.add(endpoint);
        String base = "http://127.0.0.1:" + endpoint.port() + "/api/v1";
        var client = HttpClient.newHttpClient();

        var capsReq = HttpRequest.newBuilder(URI.create(base + "/capabilities")).timeout(java.time.Duration.ofSeconds(7))
                .header("Authorization", "Bearer " + token).GET().build();
        awaitRaw(h, client.sendAsync(capsReq, HttpResponse.BodyHandlers.ofString()), capsResp -> {
            h.assertTrue(capsResp.statusCode() == 200, "GET /api/v1/capabilities returns 200");
            var caps = PigmeeHttpEndpoint.parse(capsResp.body());
            String serverId = caps.get("server_id").getAsString();
            String worldId = caps.get("world_id").getAsString();
            h.assertTrue(worldId.equals(manager.worldId()) && caps.get("events_supported").getAsBoolean(), "capabilities expose world_id and events");

            // Wrong world_id must be rejected as STALE_SERVER.
            var badWorld = new JsonObject();
            badWorld.addProperty("server_id", serverId);
            badWorld.addProperty("world_id", UUID.randomUUID().toString());
            badWorld.addProperty("request_id", "bad-world-1");
            var badReq = HttpRequest.newBuilder(URI.create(base + "/actors/" + actorId + "/sessions")).timeout(java.time.Duration.ofSeconds(7))
                    .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(badWorld.toString())).build();
            awaitRaw(h, client.sendAsync(badReq, HttpResponse.BodyHandlers.ofString()), badResp -> {
                h.assertTrue(PigmeeHttpEndpoint.parse(badResp.body()).get("status").getAsString().equals("STALE_SERVER"), "mismatched world_id rejected");

                var acqBody = new JsonObject();
                acqBody.addProperty("server_id", serverId);
                acqBody.addProperty("world_id", worldId);
                acqBody.addProperty("request_id", "rest-acq-1");
                var acqReq = HttpRequest.newBuilder(URI.create(base + "/actors/" + actorId + "/sessions")).timeout(java.time.Duration.ofSeconds(7))
                        .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(acqBody.toString())).build();
                awaitRaw(h, client.sendAsync(acqReq, HttpResponse.BodyHandlers.ofString()), acqResp -> {
                    var lease = PigmeeHttpEndpoint.parse(acqResp.body());
                    h.assertTrue(acqResp.statusCode() == 200 && lease.get("status").getAsString().equals("COMPLETED"), "POST /actors/{id}/sessions acquires AI lease");
                    String sessionId = lease.get("session_id").getAsString();
                    String generation = lease.get("generation").getAsString();

                    var waitBody = new JsonObject();
                    waitBody.addProperty("server_id", serverId);
                    waitBody.addProperty("world_id", worldId);
                    waitBody.addProperty("request_id", "rest-wait-1");
                    waitBody.addProperty("session_id", sessionId);
                    waitBody.addProperty("generation", generation);
                    waitBody.addProperty("operation", "pigmee.wait");
                    waitBody.addProperty("ticks", 40);
                    var waitReq = HttpRequest.newBuilder(URI.create(base + "/actors/" + actorId + "/commands")).timeout(java.time.Duration.ofSeconds(7))
                            .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(waitBody.toString())).build();
                    awaitRaw(h, client.sendAsync(waitReq, HttpResponse.BodyHandlers.ofString()), waitResp -> {
                        h.assertTrue(waitResp.statusCode() == 202, "async wait command returns HTTP 202: " + waitResp.statusCode());
                        var waitJson = PigmeeHttpEndpoint.parse(waitResp.body());
                        String taskId = waitJson.get("task_id").getAsString();

                        var taskReq = HttpRequest.newBuilder(URI.create(base + "/tasks/" + taskId)).timeout(java.time.Duration.ofSeconds(7))
                                .header("Authorization", "Bearer " + token).GET().build();
                        awaitRaw(h, client.sendAsync(taskReq, HttpResponse.BodyHandlers.ofString()), taskResp -> {
                            h.assertTrue(taskResp.statusCode() == 200 && PigmeeHttpEndpoint.parse(taskResp.body()).get("task_id").getAsString().equals(taskId), "GET /tasks/{id} resolves without actor_id");

                            var cancelBody = new JsonObject();
                            cancelBody.addProperty("server_id", serverId);
                            cancelBody.addProperty("request_id", "rest-cancel-1");
                            cancelBody.addProperty("session_id", sessionId);
                            cancelBody.addProperty("generation", generation);
                            var cancelReq = HttpRequest.newBuilder(URI.create(base + "/tasks/" + taskId + "/cancel")).timeout(java.time.Duration.ofSeconds(7))
                                    .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
                                    .POST(HttpRequest.BodyPublishers.ofString(cancelBody.toString())).build();
                            awaitRaw(h, client.sendAsync(cancelReq, HttpResponse.BodyHandlers.ofString()), cancelResp -> {
                                h.assertTrue(cancelResp.statusCode() == 200 && PigmeeHttpEndpoint.parse(cancelResp.body()).get("status").getAsString().equals("CANCELED"), "POST /tasks/{id}/cancel cancels task");

                                var delReq = HttpRequest.newBuilder(URI.create(base + "/sessions/" + sessionId + "?server_id=" + serverId + "&request_id=rest-rel-1"))
                                        .timeout(java.time.Duration.ofSeconds(7)).header("Authorization", "Bearer " + token).DELETE().build();
                                awaitRaw(h, client.sendAsync(delReq, HttpResponse.BodyHandlers.ofString()), delResp -> {
                                    h.assertTrue(delResp.statusCode() == 200 && !manager.commands().controlsActor(actorId), "DELETE /sessions/{id} releases lease");

                                    // Settle death and verify SSE replay includes lease, task, loading, and the exact persisted death event_id.
                                    actor.hurt(actor.damageSources().fellOutOfWorld(), 1000);
                                    manager.deactivate(actorId);
                                    var deathRecord = manager.death(actorId);
                                    h.assertTrue(deathRecord != null, "actor death settled");
                                    var sseFuture = CompletableFuture.supplyAsync(() -> {
                                        try {
                                            var sseReq = HttpRequest.newBuilder(URI.create(base + "/events?last_event_id=0")).timeout(java.time.Duration.ofSeconds(5))
                                                    .header("Authorization", "Bearer " + token).GET().build();
                                            var sseResp = client.send(sseReq, HttpResponse.BodyHandlers.ofInputStream());
                                            var sb = new StringBuilder();
                                            try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(sseResp.body(), java.nio.charset.StandardCharsets.UTF_8))) {
                                                String line;
                                                while ((line = reader.readLine()) != null) {
                                                    sb.append(line).append('\n');
                                                    if (sb.toString().contains(deathRecord.eventId().toString()) && line.isEmpty()) break;
                                                }
                                            }
                                            return sb.toString();
                                        } catch (Exception e) { throw new RuntimeException(e); }
                                    });
                                    awaitString(h, sseFuture, sseText -> {
                                        h.assertTrue(sseText.contains("event: lease") && sseText.contains("event: task")
                                                && sseText.contains("event: loading") && sseText.contains("event: death")
                                                && sseText.contains(deathRecord.eventId().toString()),
                                                "SSE replay includes lease, task, loading and authoritative death event_id");
                                        endpoint.close(); endpoints.remove(endpoint); h.succeed();
                                    }, 0);
                                }, 0);
                            }, 0);
                        }, 0);
                    }, 0);
                }, 0);
            }, 0);
        }, 0);
    }

    private static CompletableFuture<JsonObject> send(PigmeeHttpEndpoint endpoint, String token, JsonObject request) {
        var http = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + endpoint.port() + "/v1/command"))
                .timeout(java.time.Duration.ofSeconds(7)).header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(request.toString())).build();
        return HttpClient.newHttpClient().sendAsync(http, HttpResponse.BodyHandlers.ofString()).thenApply(response -> PigmeeHttpEndpoint.parse(response.body()));
    }
    private static void await(GameTestHelper h, CompletableFuture<JsonObject> future, java.util.function.Consumer<JsonObject> continuation, int attempts) {
        h.runAfterDelay(2, () -> {
            if (!future.isDone() && attempts < 400) { await(h, future, continuation, attempts + 1); return; }
            h.assertTrue(future.isDone(), "bounded HTTP request completes"); continuation.accept(future.join());
        });
    }
    private static void awaitRaw(GameTestHelper h, CompletableFuture<HttpResponse<String>> future, java.util.function.Consumer<HttpResponse<String>> continuation, int attempts) {
        h.runAfterDelay(2, () -> {
            if (!future.isDone() && attempts < 400) { awaitRaw(h, future, continuation, attempts + 1); return; }
            h.assertTrue(future.isDone(), "bounded REST HTTP request completes"); continuation.accept(future.join());
        });
    }
    private static void awaitString(GameTestHelper h, CompletableFuture<String> future, java.util.function.Consumer<String> continuation, int attempts) {
        h.runAfterDelay(2, () -> {
            if (!future.isDone() && attempts < 400) { awaitString(h, future, continuation, attempts + 1); return; }
            h.assertTrue(future.isDone(), "bounded SSE read completes"); continuation.accept(future.join());
        });
    }
}

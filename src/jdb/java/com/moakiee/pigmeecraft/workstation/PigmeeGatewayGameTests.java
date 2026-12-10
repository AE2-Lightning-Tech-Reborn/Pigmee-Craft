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
}

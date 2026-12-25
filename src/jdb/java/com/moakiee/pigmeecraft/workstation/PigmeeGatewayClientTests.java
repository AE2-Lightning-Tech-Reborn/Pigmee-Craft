package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import com.moakiee.pigmeecraft.client.workstation.PigmeeClientHttpGateway;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Actual client HTTP -> game connection -> shared server queue, plus server HTTP recovery. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeGatewayClientTests {
    private static int ticks, phase, serverPort;
    private static boolean done;
    private static UUID actorId, ownerId;
    private static String epoch, world;
    private static JsonObject lease, drop, dropReply;
    private static ListTag inventory;
    private static CompletableFuture<JsonObject> pending;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeGatewayClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        try {
            if (++ticks > 2000) throw new AssertionError("gateway client timeout phase=" + phase);
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || ticks % 10 != 0) return;
            if (pending != null && !pending.isDone()) return;
            mc.options.pauseOnLostFocus = false;
            if (phase > 0 && phase < 9) mc.setWindowActive(true);
            switch (phase) {
                case 0 -> {
                    if (PigmeeClientHttpGateway.port() < 0) return;
                    org.lwjgl.glfw.GLFW.glfwHideWindow(mc.getWindow().getWindow()); mc.setWindowActive(true);
                    ownerId = mc.player.getUUID();
                    server(() -> {
                        var owner = owner(); var manager = manager(); var level = owner.serverLevel();
                        owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                        for (var id : manager.ids()) manager.deactivate(id);
                        for (int x = -3; x < 12; x++) for (int z = -3; z < 5; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState());
                            for (int y = 100; y < 104; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                        }
                        owner.getInventory().clearContent(); owner.getInventory().selected = 0;
                        owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get())); owner.getInventory().setItem(1, new ItemStack(Items.STICK, 13));
                        var actor = manager.create(ownerId, level, new Vec3(6.5, 100, .5), 0); actorId = actor.getUUID(); actor.getInventory().setItem(2, new ItemStack(Items.DIAMOND, 7));
                        if (ModList.get().isLoaded("mekanism")) mekanism.api.radiation.IRadiationManager.INSTANCE.radiate(actor, 0.01);
                        owner.teleportTo(level, 6.5, 100, -1.5, java.util.Set.of(), 0, 0); PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
                        owner.teleportTo(level, .5, 100, .5, java.util.Set.of(), 0, 0); inventory = owner.getInventory().save(new ListTag()); return PigmeeCommandDispatcher.result("COMPLETED");
                    });
                }
                case 1 -> { expect(pending.join(), "COMPLETED"); pending = send(PigmeeClientHttpGateway.port(), basic("capabilities")); }
                case 2 -> { var response = pending.join(); expect(response, "COMPLETED"); epoch = response.get("server_id").getAsString(); world = response.get("world_id").getAsString(); pending = send(PigmeeClientHttpGateway.port(), request("pigmee.acquire")); }
                case 3 -> { lease = pending.join(); expect(lease, "COMPLETED"); var select = controlled("pigmee.select_slot"); select.addProperty("slot", 2); pending = send(PigmeeClientHttpGateway.port(), select); }
                case 4 -> {
                    expect(pending.join(), "COMPLETED"); drop = controlled("pigmee.interact"); drop.addProperty("action", 11); drop.addProperty("yaw", 0); drop.addProperty("pitch", 0);
                    pending = send(PigmeeClientHttpGateway.port(), drop).thenCombine(send(PigmeeClientHttpGateway.port(), drop), (first, second) -> { require(first.equals(second), "duplicate game packets return identical receipts"); return first; });
                }
                case 5 -> {
                    dropReply = pending.join(); expect(dropReply, "COMPLETED");
                    server(() -> {
                        require(manager().active(actorId).getInventory().getItem(2).isEmpty(), "client request spent actor diamonds");
                        var entry = new JsonObject(); entry.addProperty("owner_id", ownerId.toString()); entry.addProperty("token", System.getenv("PIGMEE_CLIENT_HTTP_TOKEN"));
                        var credentials = new JsonObject(); var entries = new com.google.gson.JsonArray(); entries.add(entry); credentials.add("owners", entries);
                        Files.writeString(Path.of(System.getenv("PIGMEE_HTTP_CREDENTIALS")), credentials.toString());
                        System.setProperty("pigmeecraft.pigmeeServerHttp", "true"); manager().startGateway(); serverPort = manager().httpPort(); require(serverPort > 0, "production server gateway starts with file credentials");
                        return PigmeeCommandDispatcher.result("COMPLETED");
                    });
                }
                case 6 -> { expect(pending.join(), "COMPLETED"); pending = send(serverPort, drop); }
                case 7 -> {
                    require(pending.join().equals(dropReply), "server HTTP retry returns the game-path receipt");
                    if (ModList.get().isLoaded("mekanism")) {
                        var hazards = request("pigmee.hazards");
                        pending = send(PigmeeClientHttpGateway.port(), hazards).thenCombine(send(serverPort, hazards),
                                PigmeeGatewayClientTests::verifyRadiation);
                    }
                }
                case 8 -> {
                    expect(pending.join(), "COMPLETED");
                    mc.setWindowActive(true);
                    server(() -> { var manual = manager().controls().acquire(owner(), actorId); manager().controls().open(manual); return PigmeeCommandDispatcher.result("COMPLETED"); });
                }
                case 9 -> { expect(pending.join(), "COMPLETED"); var late = controlled("pigmee.select_slot"); late.addProperty("slot", 3); pending = send(PigmeeClientHttpGateway.port(), late); }
                case 10 -> {
                    expect(pending.join(), "STALE_SESSION");
                    server(() -> {
                        var actor = manager().active(actorId); require(actor.getInventory().selected == 2 && !manager().commands().controlsActor(actorId), "manual takeover invalidates old AI generation");
                        manager().controls().releaseOwner(owner()); manager().deactivate(actorId);
                        require(owner().getInventory().save(new ListTag()).equals(inventory), "real operator inventory remains independent"); return PigmeeCommandDispatcher.result("COMPLETED");
                    });
                }
                case 11 -> {
                    expect(pending.join(), "COMPLETED");
                    var uri = URI.create("http://127.0.0.1:" + PigmeeClientHttpGateway.port() + "/api/v1/events?last_event_id=0&world_id=" + world);
                    var request = HttpRequest.newBuilder(uri).header("Authorization", "Bearer " + System.getenv("PIGMEE_CLIENT_HTTP_TOKEN")).GET().build();
                    pending = HttpClient.newHttpClient().sendAsync(request, HttpResponse.BodyHandlers.ofLines()).thenApplyAsync(response -> {
                        require(response.statusCode() == 200, "client SSE accepts the current world");
                        boolean connected = false, loaded = false;
                        try (var lines = response.body()) {
                            var iterator = lines.iterator();
                            while (iterator.hasNext()) {
                                String line = iterator.next();
                                if (!line.startsWith("data: ")) continue;
                                var data = PigmeeHttpEndpoint.parse(line.substring(6));
                                if (data.has("actor_id")) require(data.get("actor_id").getAsString().equals(actorId.toString()), "owner event");
                                String type = data.get("type").getAsString();
                                if (type.equals("connection")) connected = true;
                                if (type.equals("loading")) loaded = true;
                                if (type.equals("lease") && data.get("mode").getAsString().equals("AI")) {
                                    require(connected && loaded && data.has("server_event_sequence"), "connection and authoritative loading precede lease");
                                    return PigmeeCommandDispatcher.result("COMPLETED");
                                }
                            }
                        }
                        throw new AssertionError("missing forwarded lease");
                    }).orTimeout(8, java.util.concurrent.TimeUnit.SECONDS);
                }
                case 12 -> { expect(pending.join(), "COMPLETED"); finish(null); return; }
            }
            phase++;
        } catch (Throwable failure) { finish(failure); }
    }
    private static JsonObject verifyRadiation(JsonObject client, JsonObject server) {
        for (var response : java.util.List.of(client, server)) {
            expect(response, "COMPLETED");
            require(response.get("source").getAsString().equals("mekanism_native_radiation")
                    && response.get("dose_available").getAsBoolean()
                    && response.get("dose_sv").getAsDouble() > 0.001, "both paths observe the proxy's native dose");
        }
        System.out.println("PIGMEE_GATEWAY_MEKANISM_PASS: both HTTP paths read the actor dose");
        return client;
    }
    private static JsonObject basic(String operation) { var request = new JsonObject(); request.addProperty("protocol_version", 1); request.addProperty("operation", operation); return request; }
    private static JsonObject request(String operation) { var request = basic(operation); request.addProperty("server_id", epoch); request.addProperty("request_id", UUID.randomUUID().toString()); request.addProperty("actor_id", actorId.toString()); return request; }
    private static JsonObject controlled(String operation) { var request = request(operation); request.add("session_id", lease.get("session_id")); request.add("generation", lease.get("generation")); return request; }
    private static CompletableFuture<JsonObject> send(int port, JsonObject request) {
        var http = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/v1/command")).timeout(java.time.Duration.ofSeconds(8))
                .header("Authorization", "Bearer " + System.getenv("PIGMEE_CLIENT_HTTP_TOKEN")).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(request.toString())).build();
        return HttpClient.newHttpClient().sendAsync(http, HttpResponse.BodyHandlers.ofString()).thenApply(response -> PigmeeHttpEndpoint.parse(response.body()));
    }
    private static net.minecraft.server.level.ServerPlayer owner() { return Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayer(ownerId); }
    private static PigmeeActorManager manager() { return PigmeeWorkstationRuntime.manager(owner().server); }
    private interface Work { JsonObject run() throws Exception; }
    private static void server(Work work) { var future = new CompletableFuture<JsonObject>(); pending = future; Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { future.complete(work.run()); } catch (Throwable failure) { future.completeExceptionally(failure); } }); }
    private static void expect(JsonObject response, String status) { require(response.get("status").getAsString().equals(status), "expected " + status + ", got " + response); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void finish(Throwable failure) {
        done = true; String response = failure == null ? "PIGMEE_GATEWAY_CLIENT_PASS: authenticated client HTTP/game packets, server HTTP recovery, one receipt, actual actor inventory, manual takeover and operator isolation"
                : "PIGMEE_GATEWAY_CLIENT_FAIL phase=" + phase + ": " + failure;
        System.out.println(response); if (failure != null) failure.printStackTrace();
        var mc = Minecraft.getInstance(); try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-gateway-client-result.txt"), response); } catch (Exception ignored) { } mc.stop();
    }
}

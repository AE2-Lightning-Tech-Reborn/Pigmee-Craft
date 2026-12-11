package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import com.moakiee.pigmeecraft.client.workstation.PigmeeClientHttpGateway;
import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Real client HTTP, current control screen, native server menu and framebuffer. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeUiClientTests {
    private static int ticks, phase, first, second;
    private static UUID actorId, ownerId;
    private static boolean done;
    private static ListTag inventory;
    private static JsonObject snapshot, old, pickup;
    private static CompletableFuture<JsonObject> pending;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeUiClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        try {
            if (++ticks > 2400) throw new AssertionError("ui timeout phase=" + phase);
            if (ticks % 100 == 0) System.out.println("PIGMEE_UI_CLIENT_PROGRESS phase=" + phase);
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || ticks % 10 != 0) return;
            mc.options.pauseOnLostFocus = false; mc.setWindowActive(true);
            if (pending != null && !pending.isDone()) return;
            switch (phase) {
                case 0 -> {
                    if (PigmeeClientHttpGateway.port() < 0) return;
                    org.lwjgl.glfw.GLFW.glfwHideWindow(mc.getWindow().getWindow()); mc.setWindowActive(true);
                    mc.getWindow().setWindowed(1100, 800); mc.options.guiScale().set(2); mc.resizeDisplay(); ownerId = mc.player.getUUID();
                    server(() -> {
                        var owner = owner(); var manager = manager(); var level = owner.serverLevel();
                        for (var id : manager.ids()) manager.deactivate(id);
                        for (int x = -3; x < 10; x++) for (int z = -4; z < 4; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState());
                            for (int y = 100; y < 104; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                        }
                        owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); owner.getInventory().clearContent(); owner.getInventory().selected = 0;
                        owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get())); owner.getInventory().setItem(1, new ItemStack(Items.STICK, 19));
                        var actor = manager.create(ownerId, level, new Vec3(.5, 100, .5), 0); actorId = actor.getUUID(); actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
                        owner.teleportTo(level, .5, 100, -2.5, java.util.Set.of(), 0, 0); PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor); inventory = owner.getInventory().save(new ListTag());
                        return PigmeeCommandDispatcher.result("COMPLETED");
                    });
                }
                case 1 -> { expect(pending.join(), "COMPLETED"); mc.player.getInventory().selected = 0; mc.gameMode.tick(); if (!actorId.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem()))) return; mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); }
                case 2 -> { if (!(mc.screen instanceof PigmeeControlScreen)) return; mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_I, 0, 0); }
                case 3 -> { var request = basic("pigmee.ui_inspect"); request.addProperty("screenshot", true); pending = send(request); }
                case 4 -> {
                    snapshot = pending.join(); if (snapshot.get("status").getAsString().equals("UI_UNAVAILABLE")) { phase = 3; return; } expect(snapshot, "COMPLETED");
                    var image = snapshot.getAsJsonObject("screenshot"); var bytes = java.util.Base64.getDecoder().decode(image.get("data").getAsString()); require(bytes.length <= 65536 && image.get("width").getAsInt() <= 320 && image.get("height").getAsInt() <= 320, "bounded PNG");
                    try (var pixels = com.mojang.blaze3d.platform.NativeImage.read(bytes)) { require(pixels.getWidth() > 100 && pixels.getHeight() > 100, "native framebuffer PNG decodes"); }
                    Files.write(mc.gameDirectory.toPath().resolve("pigmee-ui.png"), bytes); snapshot.remove("screenshot");
                    first = slot(snapshot, 1); second = slot(snapshot, 2); old = snapshot.deepCopy(); pickup = action("click"); pickup.addProperty("slot", slot(snapshot, 0)); pickup.addProperty("button", 0);
                    pending = send(pickup).thenCombine(send(pickup), (a, b) -> { require(a.equals(b), "same request returns one receipt"); return a; });
                }
                case 5 -> { snapshot = pending.join(); expect(snapshot, "COMPLETED"); require(snapshot.getAsJsonObject("carried").get("count").getAsInt() == 7 && snapshot.get("completed_clicks").getAsInt() == 1, "one actual pickup"); var request = action("drag"); request.addProperty("button", 0); var slots = new com.google.gson.JsonArray(); slots.add(first); slots.add(second); request.add("slots", slots); pending = send(request); }
                case 6 -> {
                    snapshot = pending.join(); expect(snapshot, "COMPLETED"); require(snapshot.get("completed_clicks").getAsInt() == 4 && snapshot.getAsJsonObject("carried").get("count").getAsInt() == 1, "native drag confirmation and remainder");
                    server(() -> { var actor = manager().active(actorId); require(actor.getInventory().getItem(1).getCount() == 3 && actor.getInventory().getItem(2).getCount() == 3 && actor.containerMenu.getCarried().getCount() == 1, "native even distribution"); return PigmeeCommandDispatcher.result("COMPLETED"); });
                }
                case 7 -> { expect(pending.join(), "COMPLETED"); old = snapshot.deepCopy(); var input = action("input"); input.addProperty("text", "minecraft:diamond"); pending = send(input); }
                case 8 -> { snapshot = pending.join(); expect(snapshot, "COMPLETED"); require(snapshot.getAsJsonArray("slots").size() == 2 && snapshot.get("filter").getAsString().equals("minecraft:diamond"), "actual search widget filters native slots"); mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_O, 0, 0); mc.screen.charTyped('o', 0); var stale = from(old, "click"); stale.addProperty("slot", first); stale.addProperty("button", 0); pending = send(stale); }
                case 9 -> { expect(pending.join(), "STALE_STATE"); pending = send(basic("pigmee.ui_inspect")); }
                case 10 -> { snapshot = pending.join(); expect(snapshot, "COMPLETED"); require(snapshot.get("filter").getAsString().endsWith("o"), "text focus handles typing and O key"); var input = action("input"); input.addProperty("text", ""); pending = send(input); }
                case 11 -> { expect(pending.join(), "COMPLETED"); mc.getWindow().setWindowed(640, 480); mc.resizeDisplay(); pending = send(basic("pigmee.ui_inspect")); }
                case 12 -> { snapshot = pending.join(); expect(snapshot, "COMPLETED"); require(snapshot.get("pages").getAsInt() > 1, "small window pagination"); old = snapshot.deepCopy(); var request = action("button"); request.addProperty("button", "next_page"); pending = send(request); }
                case 13 -> { snapshot = pending.join(); expect(snapshot, "COMPLETED"); require(snapshot.get("page").getAsInt() == 1 && snapshot.get("layout_revision").getAsInt() > old.get("layout_revision").getAsInt(), "real page button"); var stale = from(old, "click"); stale.addProperty("slot", old.getAsJsonArray("slots").get(0).getAsJsonObject().get("slot").getAsInt()); stale.addProperty("button", 0); pending = send(stale); }
                case 14 -> { expect(pending.join(), "STALE_STATE"); var request = action("key"); request.addProperty("client_id", UUID.randomUUID().toString()); request.addProperty("key", "escape"); pending = send(request); }
                case 15 -> { expect(pending.join(), "SOURCE_DISCONNECTED"); server(() -> manager().commands().execute(ownerId, basic("pigmee.ui_inspect"))); }
                case 16 -> { expect(pending.join(), "CLIENT_REQUIRED"); old = snapshot.deepCopy(); var request = action("key"); request.addProperty("key", "escape"); pending = send(request); }
                case 17 -> { expect(pending.join(), "COMPLETED"); server(() -> { var actor = manager().active(actorId); require(actor.getInventory().countItem(Items.DIAMOND) == 7 && actor.containerMenu.getCarried().isEmpty() && owner().getInventory().save(new ListTag()).equals(inventory), "close settles cursor and owner stays independent"); return PigmeeCommandDispatcher.result("COMPLETED"); }); }
                case 18 -> { expect(pending.join(), "COMPLETED"); mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_I, 0, 0); pending = send(basic("pigmee.ui_inspect")); }
                case 19 -> { snapshot = pending.join(); if (snapshot.get("status").getAsString().equals("UI_UNAVAILABLE")) { phase = 18; return; } expect(snapshot, "COMPLETED"); require(!snapshot.get("menu_id").equals(old.get("menu_id")), "new native menu identity"); var stale = from(old, "click"); stale.addProperty("slot", first); stale.addProperty("button", 0); pending = send(stale); }
                case 20 -> { expect(pending.join(), "STALE_STATE"); var request = action("drag"); request.addProperty("button", 0); request.add("slots", new JsonObject()); pending = send(request); }
                case 21 -> {
                    expect(pending.join(), "INVALID_REQUEST");
                    var repo = java.nio.file.Path.of(System.getProperty("pigmeecraft.pigmeeRepo"));
                    var process = new ProcessBuilder(repo.resolve("build/pigmee-mcp-env/Scripts/python.exe").toString(), repo.resolve("tools/pigmee-mcp/tests/ui_probe.py").toString());
                    process.environment().put("PIGMEE_GATEWAY_URL", "http://127.0.0.1:" + PigmeeClientHttpGateway.port() + "/v1/command"); process.environment().put("PIGMEE_GATEWAY_TOKEN", System.getenv("PIGMEE_CLIENT_HTTP_TOKEN")); process.environment().put("PIGMEE_UI_ACTOR", actorId.toString());
                    var log = mc.gameDirectory.toPath().resolve("pigmee-ui-mcp.log"); var running = process.redirectErrorStream(true).redirectOutput(log.toFile()).start();
                    pending = CompletableFuture.supplyAsync(() -> { try { if (!running.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) { running.destroyForcibly(); throw new AssertionError("MCP ui timeout"); } require(running.exitValue() == 0 && Files.readString(log).contains("PIGMEE_UI_MCP_PASS"), "real standard MCP image response"); return PigmeeCommandDispatcher.result("COMPLETED"); } catch (Exception failure) { throw new RuntimeException(failure); } });
                }
                case 22 -> { expect(pending.join(), "COMPLETED"); mc.screen.onClose(); pending = send(basic("pigmee.ui_inspect")); }
                case 23 -> { expect(pending.join(), "UI_UNAVAILABLE"); server(() -> { manager().deactivate(actorId); require(owner().getInventory().save(new ListTag()).equals(inventory), "operator inventory retained"); return PigmeeCommandDispatcher.result("COMPLETED"); }); }
                case 24 -> { expect(pending.join(), "COMPLETED"); finish(null); return; }
            }
            phase++;
        } catch (Throwable failure) { finish(failure); }
    }
    private static int slot(JsonObject state, int inventoryIndex) { for (var value : state.getAsJsonArray("slots")) if (value.getAsJsonObject().get("inventory_index").getAsInt() == inventoryIndex) return value.getAsJsonObject().get("slot").getAsInt(); throw new AssertionError("visible inventory slot " + inventoryIndex); }
    private static JsonObject basic(String operation) { var request = new JsonObject(); request.addProperty("protocol_version", 1); request.addProperty("operation", operation); request.addProperty("actor_id", actorId.toString()); return request; }
    private static JsonObject from(JsonObject state, String kind) { var request = basic("pigmee.ui_action"); for (String field : new String[]{"client_id", "session_id", "menu_id", "revision", "layout_revision"}) request.add(field, state.get(field)); request.addProperty("request_id", UUID.randomUUID().toString()); request.addProperty("kind", kind); return request; }
    private static JsonObject action(String kind) { return from(snapshot, kind); }
    private static CompletableFuture<JsonObject> send(JsonObject request) { var http = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + PigmeeClientHttpGateway.port() + "/v1/command")).timeout(java.time.Duration.ofSeconds(8)).header("Authorization", "Bearer " + System.getenv("PIGMEE_CLIENT_HTTP_TOKEN")).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(request.toString())).build(); return HttpClient.newHttpClient().sendAsync(http, HttpResponse.BodyHandlers.ofString()).thenApply(response -> com.google.gson.JsonParser.parseString(response.body()).getAsJsonObject()); }
    private static net.minecraft.server.level.ServerPlayer owner() { return Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayer(ownerId); }
    private static PigmeeActorManager manager() { return PigmeeWorkstationRuntime.manager(owner().server); }
    private interface Work { JsonObject run() throws Exception; }
    private static void server(Work work) { var result = new CompletableFuture<JsonObject>(); pending = result; Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { result.complete(work.run()); } catch (Throwable failure) { result.completeExceptionally(failure); } }); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void expect(JsonObject response, String status) { require(response.get("status").getAsString().equals(status), "expected " + status + ": " + response); }
    private static void finish(Throwable failure) { done = true; String response = failure == null ? "PIGMEE_UI_CLIENT_PASS: real HTTP menu inspect, native single pickup, even drag, search typing, paging, framebuffer PNG, stale layout/menu/client refusal, cursor settlement and owner isolation" : "PIGMEE_UI_CLIENT_FAIL phase=" + phase + ": " + failure; System.out.println(response); if (failure != null) failure.printStackTrace(); var mc = Minecraft.getInstance(); try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-ui-client-result.txt"), response); } catch (Exception ignored) { } mc.stop(); }
}

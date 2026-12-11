package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.client.workstation.PigmeeRemoteChunkAccess;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.nio.file.Files;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

/** One lease walks local-to-remote-to-local while the body's native cache overlaps twice. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeOverlapClientTests {
    private static final int DIRECTION = Boolean.getBoolean("pigmeecraft.pigmeeOverlapNegative") ? -1 : 1;
    private static int ticks, phase;
    private static boolean done;
    private static volatile UUID actorId;
    private static UUID token;
    private static volatile Throwable failure;
    private static volatile Vec3 stopped;
    private static volatile BlockPos markerPos;
    private static volatile net.minecraft.nbt.ListTag bodyInventory;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeOverlapClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        try {
            if (++ticks > 5000) throw new AssertionError("overlap timeout phase=" + phase);
            if (failure != null) throw new AssertionError(failure);
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || ticks % 20 != 0) return;
            if (ticks % 100 == 0) System.out.println("PIGMEE_OVERLAP_PROGRESS phase=" + phase + " actor=" + (actorId == null ? null : mc.level.getPlayerByUUID(actorId))
                    + " retained=" + cache().pigmeecraft$remoteChunks().count() + " exclusive=" + cache().pigmeecraft$remoteChunks().exclusiveCount());
            switch (phase) {
                case 0 -> {
                    mc.options.pauseOnLostFocus = false; mc.getWindow().setWindowed(1100, 800); mc.options.guiScale().set(2); mc.resizeDisplay();
                    server(() -> {
                        var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); var level = player.serverLevel();
                        var manager = PigmeeWorkstationRuntime.manager(player.server);
                        for (UUID id : manager.ids()) manager.deactivate(id);
                        PigmeeOverlapWatchTests.arm(player.getUUID(), new net.minecraft.world.level.ChunkPos(BlockPos.containing(DIRECTION * 128.5, 100, .5)));
                        for (int x = DIRECTION < 0 ? -256 : -12; x <= (DIRECTION < 0 ? 12 : 256); x++) for (int z = -8; z <= 8; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.BLUE_CONCRETE.defaultBlockState());
                            for (int y = 100; y <= 104; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                        }
                        level.setDayTime(6000); player.setGameMode(GameType.SURVIVAL); player.getInventory().clearContent(); player.getInventory().selected = 0;
                        player.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get())); player.getInventory().setItem(2, new ItemStack(Items.STICK, 19));
                        var actor = manager.create(player.getUUID(), level, new Vec3(DIRECTION * 24.5, 100, .5), DIRECTION * -90); actorId = actor.getUUID();
                        actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
                        player.teleportTo(level, DIRECTION * 22.5, 100, .5, java.util.Set.of(), 0, 0); PigmeeRemoteControlItem.bind(player, player.getMainHandItem(), actor);
                        player.teleportTo(level, .5, 100, .5, java.util.Set.of(), 0, 0); bodyInventory = player.getInventory().save(new net.minecraft.nbt.ListTag());
                    });
                }
                case 1 -> {
                    mc.setWindowActive(true);
                    mc.player.getInventory().selected = 0; mc.gameMode.tick();
                    if (actorId == null || !actorId.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem()))) return;
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                case 2 -> {
                    if (!(mc.screen instanceof PigmeeControlScreen) || PigmeeControlScreen.renderState() == null) return;
                    token = state().token();
                    require(mc.getCameraEntity() == mc.player && cache().pigmeecraft$remoteChunks().exclusiveCount() == 0, "initial near view shares native chunks without duplicate loaded count");
                    mc.screen.keyPressed(GLFW.GLFW_KEY_W, 0, 0);
                }
                case 3 -> {
                    current(); var actor = mc.level.getPlayerByUUID(actorId);
                    if (actor.getX() * DIRECTION < 128) return;
                    mc.screen.keyReleased(GLFW.GLFW_KEY_W, 0, 0);
                    require(cache().pigmeecraft$remoteChunks().exclusiveCount() > 0 && mc.levelRenderer.countRenderedSections() > 0,
                            "same lease crosses 32-block boundary and native cache range into rendered remote terrain");
                    server(() -> {
                        var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); var body = PigmeeWorkstationRuntime.manager(player.server).active(actorId);
                        stopped = body.position(); markerPos = BlockPos.containing(stopped).south(2);
                        player.serverLevel().setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
                        var sign = (SignBlockEntity) player.serverLevel().getBlockEntity(markerPos);
                        sign.setText(sign.getFrontText().setMessage(0, Component.literal("Retained workstation marker")), true);
                        sign.setChanged(); var signState = player.serverLevel().getBlockState(markerPos);
                        player.serverLevel().sendBlockUpdated(markerPos, signState, signState, 3);
                        player.serverLevel().setBlockAndUpdate(markerPos.above(), Blocks.SEA_LANTERN.defaultBlockState());
                        player.teleportTo(player.serverLevel(), stopped.x - DIRECTION * 3, 100, .5, java.util.Set.of(), 0, 0);
                    });
                }
                case 4 -> {
                    current(); if (markerPos == null || mc.player.getX() * DIRECTION < 120) return;
                    if (cache().pigmeecraft$nativeChunk(markerPos.getX() >> 4, markerPos.getZ() >> 4) == null || !markerRetained()) return;
                    require(mc.level.getBrightness(LightLayer.BLOCK, markerPos.above()) == 15, "native overlap retains block light");
                    require(cache().pigmeecraft$remoteChunks().get(markerPos.getX() >> 4, markerPos.getZ() >> 4)
                            == cache().pigmeecraft$nativeChunk(markerPos.getX() >> 4, markerPos.getZ() >> 4), "body and remote window share one native chunk object");
                    server(() -> {
                        var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        player.teleportTo(player.serverLevel(), .5, 100, .5, java.util.Set.of(), 0, 0);
                    });
                }
                case 5 -> {
                    current(); if (mc.player.getX() > 2) return;
                    if (cache().pigmeecraft$nativeChunk(markerPos.getX() >> 4, markerPos.getZ() >> 4) != null) return;
                    require(markerRetained(), "native ring eviction keeps the remote sign text and block entity");
                    require(mc.level.getBrightness(LightLayer.BLOCK, markerPos.above()) == 15, "native ring eviction keeps remote light data");
                    require(mc.level.getBlockState(new BlockPos(0, 99, 0)).is(Blocks.BLUE_CONCRETE), "body collision chunk remains native after return");
                    verifyConcurrentLookup();
                    mc.screen.mouseDragged(100, 100, GLFW.GLFW_MOUSE_BUTTON_MIDDLE, 720, 0);
                    mc.screen.keyPressed(GLFW.GLFW_KEY_W, 0, 0);
                }
                case 6 -> {
                    current(); var actor = mc.level.getPlayerByUUID(actorId);
                    if (actor.getX() * DIRECTION > 24) return;
                    mc.screen.keyReleased(GLFW.GLFW_KEY_W, 0, 0);
                    require(cache().pigmeecraft$nativeChunk(actor.chunkPosition().x, actor.chunkPosition().z) != null, "same actor returns to native body cache");
                    mc.screen.onClose();
                }
                case 7 -> {
                    require(mc.screen == null && cache().pigmeecraft$remoteChunks().count() == 0 && mc.getCameraEntity() == mc.player, "exit clears supplemental references and restores body camera");
                    server(() -> {
                        var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); var manager = PigmeeWorkstationRuntime.manager(player.server);
                        require(player.getInventory().save(new net.minecraft.nbt.ListTag()).equals(bodyInventory), "handoff never changes body inventory");
                        require(manager.active(actorId).getInventory().getItem(0).getCount() == 7 && manager.controls().count() == 0, "handoff preserves actor inventory and releases sole lease");
                        PigmeeOverlapWatchTests.verify();
                        manager.deactivate(actorId);
                    });
                }
                case 8 -> { finish(null); return; }
            }
            phase++;
        } catch (Throwable problem) { finish(problem); }
    }
    private static void current() throws Exception {
        require(Minecraft.getInstance().screen instanceof PigmeeControlScreen && state().token().equals(token), "local/remote handoff preserves the same control lease");
        require(cache().pigmeecraft$remoteChunks().count() <= 25, "handoff retained cache stays bounded");
    }
    private static PigmeeRemoteChunkAccess cache() { return (PigmeeRemoteChunkAccess) Minecraft.getInstance().level.getChunkSource(); }
    private static boolean markerRetained() {
        return Minecraft.getInstance().level.getBlockEntity(markerPos) instanceof SignBlockEntity sign
                && sign.getFrontText().getMessages(false)[0].getString().equals("Retained workstation marker");
    }
    private static void verifyConcurrentLookup() throws Exception {
        var source = Minecraft.getInstance().level.getChunkSource(); var access = (PigmeeRemoteChunkAccess) source;
        int x = markerPos.getX() >> 4, z = markerPos.getZ() >> 4;
        var expected = access.pigmeecraft$remoteChunks().get(x, z);
        var workers = java.util.concurrent.Executors.newFixedThreadPool(2);
        var start = new java.util.concurrent.CountDownLatch(1);
        try {
            var nativeReads = workers.submit(() -> {
                start.await();
                for (int i = 0; i < 200000; i++) access.pigmeecraft$nativeChunk(x, z);
                return 0;
            });
            var remoteReads = workers.submit(() -> {
                start.await(); int missing = 0;
                for (int i = 0; i < 200000; i++) if (source.getChunk(x, z, false) != expected) missing++;
                return missing;
            });
            start.countDown(); nativeReads.get(5, java.util.concurrent.TimeUnit.SECONDS);
            int missing = remoteReads.get(5, java.util.concurrent.TimeUnit.SECONDS);
            require(missing == 0, "native-only reads cannot hide remote chunks from another render thread: missing=" + missing);
        } finally { workers.shutdownNow(); }
    }
    private static PigmeeControlStatePacket state() throws Exception { var field = PigmeeControlScreen.class.getDeclaredField("state"); field.setAccessible(true); return (PigmeeControlStatePacket) field.get(Minecraft.getInstance().screen); }
    private static void server(Runnable work) { Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { work.run(); } catch (Throwable problem) { failure = problem; } }); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void finish(Throwable problem) {
        done = true; var mc = Minecraft.getInstance();
        String result = problem == null ? "PIGMEE_OVERLAP_CLIENT_PASS: direction=" + DIRECTION + ", one lease local/remote/local, native cache overlap and eviction, block entity and light retention, bounded cache, body collision and separate inventories"
                : "PIGMEE_OVERLAP_CLIENT_FAIL phase=" + phase + ": " + problem;
        System.out.println(result); if (problem != null) problem.printStackTrace();
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-overlap-result.txt"), result); } catch (Exception ignored) { }
        mc.stop();
    }
}

package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.client.workstation.PigmeeRemoteChunkAccess;
import java.nio.file.Files;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Actual connected client; body never moves to the remote site. Disposable world only. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeRemoteClientTests {
    private static final Vec3 TARGET = new Vec3(720.5, 100, .5);
    private static final Vec3 BODY = new Vec3(3.5, 100, .5);
    private static final BlockPos MARKER = new BlockPos(723, 100, 3);
    private static int ticks, phase, loadingSamples, movementSamples;
    private static boolean done, waitingForNativeStop, sawUnready;
    private static ClientLevel originalLevel;
    private static volatile UUID id, cowId;
    private static volatile ListTag inventory;
    private static volatile Throwable failure;
    private static volatile int stoppedChunkX, cowRuntimeId;
    private static final java.util.List<net.minecraft.resources.ResourceLocation> HEARD = new java.util.concurrent.CopyOnWriteArrayList<>();
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onPositionSound(net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition event) {
        if (Boolean.getBoolean("pigmeecraft.pigmeeRemoteClientProbe") && event.getLevel().isClientSide() && event.getSound() != null) {
            HEARD.add(event.getSound().value().getLocation());
        }
    }
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onEntitySound(net.neoforged.neoforge.event.PlayLevelSoundEvent.AtEntity event) {
        if (Boolean.getBoolean("pigmeecraft.pigmeeRemoteClientProbe") && event.getLevel().isClientSide() && event.getSound() != null) {
            HEARD.add(event.getSound().value().getLocation());
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (waitingForNativeStop) {
            if (Minecraft.getInstance().getSingleplayerServer() == null) { waitingForNativeStop = false; Minecraft.getInstance().stop(); }
            return;
        }
        if (!Boolean.getBoolean("pigmeecraft.pigmeeRemoteClientProbe") || done) return;
        var mc = Minecraft.getInstance(); mc.options.pauseOnLostFocus = false;
        if (++ticks > 3000) { finish(new AssertionError("timeout phase " + phase)); return; }
        if (mc.player != null && mc.level != null && mc.screen instanceof PigmeeControlScreen && PigmeeControlScreen.renderState() == null) {
            try {
                require(mc.gameRenderer.getMainCamera().getEntity() == mc.player, "unready remote screen keeps render camera on body");
                if (!sawUnready) {
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_W, 0, 0);
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_E, 0, 0);
                    sawUnready = true;
                }
            } catch (Throwable problem) { finish(problem); return; }
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || ticks % 40 != 0) return;
        try {
            if (failure != null) throw new AssertionError(failure);
            System.out.println("PIGMEE_REMOTE_PROGRESS phase=" + phase + " active=" + mc.isWindowActive() + " remote=" + remoteCount()
                    + " actor=" + (id == null ? "none" : mc.level.getPlayerByUUID(id)) + " screen=" + mc.screen);
            switch (phase) {
                case 0 -> {
                    mc.getWindow().setTitle("Pigmee distant view QA - disposable world");
                    mc.getWindow().setWindowed(1100, 800); mc.resizeDisplay();
                    mc.options.gamma().set(1.0); mc.options.fov().set(70); mc.options.renderDistance().set(4);
                    originalLevel = mc.level;
                    String expectedIdentity = Boolean.getBoolean("pigmeecraft.pigmeeRemoteRestoreProbe") ? Files.readString(mc.gameDirectory.toPath().resolve("pigmee-remote-identity.txt")) : null;
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        var manager = PigmeeWorkstationRuntime.manager(p.server); var level = p.serverLevel();
                        id = PigmeeRemoteControlItem.bound(p.getMainHandItem());
                        require(id != null && manager.activeCount() == 3, "three-actor copied fixture with binding");
                        if (expectedIdentity != null) {
                            require(id.toString().equals(expectedIdentity) && manager.active(id).position().distanceToSqr(TARGET) < .01, "same remote identity and saved position restored across process");
                            require(manager.controls().count() == 0 && manager.active(id).getHealth() == 20, "restore has no persisted control lease and retains health");
                            for (UUID actorId : manager.ids()) require(manager.active(actorId) != null && level.getEntity(actorId) == manager.active(actorId), "each of three identities restored exactly once");
                            System.out.println("PIGMEE_REMOTE_RESTORE_PASS: three unique bodies, same bound far identity/position/health, no persisted lease");
                        }
                        level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, p.server);
                        for (int x = -5; x <= 12; x++) for (int z = -5; z <= 5; z++) level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState());
                        for (int x = 712; x <= 800; x++) for (int z = -20; z <= 20; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, 99, z), (x % 16 == 0 ? Blocks.GOLD_BLOCK : Blocks.BLUE_CONCRETE).defaultBlockState());
                            for (int y = 100; y <= 103; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                        }
                        level.setBlockAndUpdate(MARKER, Blocks.EMERALD_BLOCK.defaultBlockState());
                        level.setBlockAndUpdate(MARKER.above(), Blocks.SEA_LANTERN.defaultBlockState());
                        p.setGameMode(GameType.SURVIVAL); p.setHealth(20); p.getFoodData().setFoodLevel(20);
                        p.getInventory().setItem(2, new ItemStack(Items.STICK, 17));
                        p.teleportTo(level, BODY.x, BODY.y, BODY.z, java.util.Set.of(), 0, 0);
                        inventory = p.getInventory().save(new ListTag());
                        if (Boolean.getBoolean("pigmeecraft.pigmeeRemoteTerrainOnly")) {
                            for (UUID actorId : manager.ids()) manager.deactivate(actorId);
                            require(manager.activeCount() == 0 && manager.controls().count() == 0, "terrain-only control has no active proxy or view");
                            if (Boolean.getBoolean("pigmeecraft.pigmeeRemoteRealPlayerControl")) {
                                // Separate shutdown negative control, never remote-view acceptance evidence.
                                p.teleportTo(level, TARGET.x, TARGET.y, TARGET.z, java.util.Set.of(), -90, 0);
                            }
                            return;
                        }
                        PigmeeServerPlayer actor;
                        if (Boolean.getBoolean("pigmeecraft.pigmeeRemoteFreshActivation")) {
                            // Alternate fixture: native admission at a dormant saved destination,
                            // without raw long-distance relocation of a live player entity.
                            manager.deactivate(id);
                            var position = new ListTag();
                            position.add(net.minecraft.nbt.DoubleTag.valueOf(TARGET.x));
                            position.add(net.minecraft.nbt.DoubleTag.valueOf(TARGET.y));
                            position.add(net.minecraft.nbt.DoubleTag.valueOf(TARGET.z));
                            manager.store.records.get(id).playerData.put("Pos", position);
                            actor = manager.activate(id);
                            actor.setYRot(-90); actor.setXRot(0);
                        } else {
                            actor = manager.active(id); actor.moveTo(TARGET.x, TARGET.y, TARGET.z, -90, 0);
                        }
                        actor.setYHeadRot(-90); actor.setDeltaMovement(Vec3.ZERO);
                        // Fixture-only remote relocation must update native player tickets now;
                        // raw Entity.moveTo into a non-ticking section cannot wait for its next tick.
                        level.getChunkSource().move(actor);
                        var cow = EntityType.COW.create(level); require(cow != null, "cow fixture");
                        cow.setNoAi(true); cow.moveTo(724.5, 100, .5, 90, 0); cowId = cow.getUUID(); cowRuntimeId = cow.getId(); level.addFreshEntity(cow);
                        require(PigmeeRemoteView.allowed(p, actor) && !p.getChunkTrackingView().contains(actor.chunkPosition()), "remote site outside body's native view");
                    });
                }
                case 1 -> {
                    if ((!mc.isWindowActive() && !Boolean.getBoolean("pigmeecraft.pigmeeRemoteShutdownControl")) || id == null) return;
                    if (!Boolean.getBoolean("pigmeecraft.pigmeeRemoteRestoreProbe")) Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-remote-identity.txt"), id.toString());
                    if (!Boolean.getBoolean("pigmeecraft.pigmeeRemoteRealPlayerControl")) require(mc.level.getPlayerByUUID(id) == null && mc.level.getChunkSource().getChunk(45, 0, false) == null, "distant actor/chunk absent before subscription");
                    if (!Boolean.getBoolean("pigmeecraft.pigmeeRemoteShutdownControl")) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                case 2 -> {
                    if (Boolean.getBoolean("pigmeecraft.pigmeeRemoteShutdownControl")) {
                        require(remoteCount() == 0 && mc.screen == null, "control has no remote view");
                        done = true; System.out.println("PIGMEE_REMOTE_SHUTDOWN_CONTROL_READY: terrainOnly=" + Boolean.getBoolean("pigmeecraft.pigmeeRemoteTerrainOnly") + "; realPlayerControl=" + Boolean.getBoolean("pigmeecraft.pigmeeRemoteRealPlayerControl") + "; no view subscription; require normal process exit");
                        if (Boolean.getBoolean("pigmeecraft.pigmeeNativeStopControl")) {
                            waitingForNativeStop = true; server(() -> mc.getSingleplayerServer().halt(false));
                        } else mc.stop();
                        return;
                    }
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); var manager = PigmeeWorkstationRuntime.manager(p.server);
                        var actor = manager.active(id); var view = manager.controls().remoteView(p);
                        System.out.println("PIGMEE_REMOTE_SERVER leases=" + manager.controls().count() + " view=" + (view == null ? -1 : view.chunkCount())
                                + " allowed=" + (actor != null && PigmeeRemoteView.allowed(p, actor)) + " held=" + p.getMainHandItem()
                                + " chunk=" + (actor == null ? "no actor" : actor.serverLevel().getChunkSource().chunkMap.getChunkToSend(actor.chunkPosition().toLong())));
                    });
                    System.out.println("PIGMEE_REMOTE_RENDER marker=" + mc.level.getBlockState(MARKER)
                            + " sections=" + mc.levelRenderer.countRenderedSections() + " stats=" + mc.levelRenderer.getSectionStatistics());
                    require(++loadingSamples < 7, "remote startup did not complete in 12 seconds");
                    if (!(mc.screen instanceof PigmeeControlScreen) || PigmeeControlScreen.renderState() == null || mc.level.getPlayerByUUID(id) == null
                            || !mc.level.getBlockState(MARKER).is(Blocks.EMERALD_BLOCK) || mc.levelRenderer.countRenderedSections() == 0) return;
                    require(sawUnready, "remote view observed unready handshake phase before chunks arrived");
                    var readyToken = PigmeeControlScreen.renderState().token();
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        var manager = PigmeeWorkstationRuntime.manager(p.server);
                        require(manager.controls().isReady(p, readyToken), "server accepted client readiness handshake for remote view");
                        require(manager.active(id).position().distanceToSqr(TARGET) < .01, "premature key presses during unready phase did not move actor");
                    });
                    require(mc.getCameraEntity() == mc.player && mc.level == originalLevel, "logical body camera and world unchanged");
                    require(mc.gameRenderer.getMainCamera().getEntity() == mc.level.getPlayerByUUID(id), "render camera observes distant actor");
                    require(mc.level.getBlockState(new BlockPos(3, 99, 0)).is(Blocks.STONE), "body collision chunk still present despite modulo-ring distance");
                    require(remoteCount() > 0 && remoteCount() <= 25 && mc.levelRenderer.countRenderedSections() > 0, "bounded distant chunks are rendered");
                    require(rendererFarChunks() != 0, "optional renderer admits distant chunk data and light");
                    require(mc.level.getEntity(cowRuntimeId) != null, "native distant entity pairing");
                    capture("pigmee-remote-terrain.png");
                    if (Boolean.getBoolean("pigmeecraft.pigmeeRemoteShutdownProbe")) {
                        if (remoteCount() != 25) return;
                        done = true; com.mojang.logging.LogUtils.getLogger().info("PIGMEE_REMOTE_SHUTDOWN_READY: active remote lease and 25 chunks; require normal process exit and clean save marker removal");
                        mc.stop(); return;
                    }
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_W, 0, 0);
                    HEARD.clear();
                    server(() -> {
                        var level = mc.getSingleplayerServer().overworld();
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        var actor = PigmeeWorkstationRuntime.manager(p.server).active(id);
                        level.setBlockAndUpdate(MARKER, Blocks.DIAMOND_BLOCK.defaultBlockState());
                        var cow = level.getEntity(cowId); cow.moveTo(726.5, 100, .5, 90, 0);
                        level.playSound(actor, BlockPos.containing(TARGET), net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                        level.playSound(null, cow, net.minecraft.sounds.SoundEvents.COW_AMBIENT, net.minecraft.sounds.SoundSource.NEUTRAL, 1, 1);
                        actor.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                        level.playSound(null, BlockPos.containing(BODY), net.minecraft.sounds.SoundEvents.BELL_RESONATE, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                    });
                }
                case 3 -> {
                    require(mc.screen instanceof PigmeeControlScreen && mc.level.getBlockState(MARKER).is(Blocks.DIAMOND_BLOCK), "native remote block updates");
                    require(mc.level.getEntity(cowRuntimeId).getX() > 725, "native remote entity movement updates");
                    require(HEARD.contains(net.minecraft.sounds.SoundEvents.BELL_BLOCK.getLocation())
                            && HEARD.contains(net.minecraft.sounds.SoundEvents.COW_AMBIENT.getLocation())
                            && HEARD.contains(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME.getLocation()),
                            "distant positional, entity, and notify sounds reach client audio: " + HEARD);
                    require(!HEARD.contains(net.minecraft.sounds.SoundEvents.BELL_RESONATE.getLocation()),
                            "out-of-range body sound suppressed while listening through distant actor: " + HEARD);
                    require(mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(BODY) > 400000,
                            "audio listener camera sits at distant actor");
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        require(p.position().distanceToSqr(BODY) < .01 && p.getInventory().save(new ListTag()).equals(inventory), "remote input leaves body position/inventory unchanged");
                    });
                }
                case 4 -> {
                    require(mc.screen instanceof PigmeeControlScreen, "remote view remains active across movement");
                    if (mc.level.getPlayerByUUID(id).chunkPosition().x <= 45) {
                        require(++movementSamples < 7, "remote movement did not cross chunk boundary: " + mc.level.getPlayerByUUID(id).position());
                        return;
                    }
                    mc.screen.keyReleased(org.lwjgl.glfw.GLFW.GLFW_KEY_W, 0, 0);
                    require(mc.level.getPlayerByUUID(id).chunkPosition().x > 45 && remoteCount() <= 25, "remote player crosses chunk boundary with bounded moving window");
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); var at = p.blockPosition();
                        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                            p.serverLevel().setBlockAndUpdate(at.offset(dx, -1, dz), Blocks.AIR.defaultBlockState());
                            p.serverLevel().setBlockAndUpdate(at.offset(dx, -7, dz), Blocks.STONE.defaultBlockState());
                        }
                        p.hurt(p.damageSources().generic(), 3); p.knockback(.4, 1, 0);
                    });
                }
                case 5 -> {
                    require(mc.screen instanceof PigmeeControlScreen && mc.player.getY() < 96 && mc.getCameraEntity() == mc.player, "body falls while remote render view remains active");
                    double clientY = mc.player.getY();
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        require(Math.abs(p.getY() - clientY) < .25 && Math.abs(p.getX() - BODY.x) > .1 && p.getHealth() < 20, "body fall/knockback/damage packets sync during far view");
                        require(p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && p.getInventory().save(new ListTag()).equals(inventory), "body mode/inventory remain isolated");
                    });
                    capture("pigmee-remote-body-physics.png"); mc.screen.onClose();
                }
                case 6 -> {
                    require(mc.screen == null && remoteCount() == 0 && mc.level.getChunkSource().getChunk(46, 0, false) == null, "exit releases supplemental chunks");
                    require(rendererFarChunks() <= 0, "exit removes distant ready chunks from optional renderer tracker");
                    require(mc.level.getPlayerByUUID(id) == null && mc.level.getEntity(cowRuntimeId) == null, "exit unpairs distant entities");
                    require(mc.level == originalLevel && mc.getCameraEntity() == mc.player && mc.level.getBlockState(new BlockPos(3, 93, 0)).is(Blocks.STONE), "body world/camera/collision remain intact after release");
                    HEARD.clear();
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); var manager = PigmeeWorkstationRuntime.manager(p.server);
                        var actor = manager.active(id); stoppedChunkX = actor.chunkPosition().x;
                        require(manager.controls().count() == 0 && !PigmeeRemoteView.watches(p, stoppedChunkX, 0), "server subscription/lease released");
                        manager.deactivate(id);
                        p.serverLevel().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.BELL_RESONATE, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                    });
                }
                case 7 -> require(HEARD.contains(net.minecraft.sounds.SoundEvents.BELL_RESONATE.getLocation())
                        && mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(mc.player.position()) < 25,
                        "exit restores operator body audio reception and listener position: " + HEARD);
                case 12 -> server(() -> {
                    var level = mc.getSingleplayerServer().overworld();
                    require(level.getChunkSource().getChunkNow(stoppedChunkX, 0) == null, "actor stop actually unloads far chunk without view ticket leak");
                });
                case 13 -> finish(null);
            }
            phase++;
        } catch (Throwable problem) { finish(problem); }
    }
    private static int remoteCount() { return ((PigmeeRemoteChunkAccess) Minecraft.getInstance().level.getChunkSource()).pigmeecraft$remoteChunks().count(); }
    private static long rendererFarChunks() throws Exception {
        String prefix;
        if (net.neoforged.fml.ModList.get().isLoaded("sodium")) prefix = "net.caffeinemc.mods.sodium.client.render.chunk.map.";
        else if (net.neoforged.fml.ModList.get().isLoaded("embeddium")) prefix = "org.embeddedt.embeddium.impl.render.chunk.map.";
        else return -1;
        var tracker = Class.forName(prefix + "ChunkTrackerHolder").getMethod("get", ClientLevel.class).invoke(null, Minecraft.getInstance().level);
        var chunks = (it.unimi.dsi.fastutil.longs.LongCollection) tracker.getClass().getMethod("getReadyChunks").invoke(tracker);
        return chunks.longStream().filter(key -> Math.abs(net.minecraft.world.level.ChunkPos.getX(key) - 45) <= 8
                && Math.abs(net.minecraft.world.level.ChunkPos.getZ(key)) <= 8).count();
    }
    private static void server(Runnable task) { Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { task.run(); } catch (Throwable problem) { failure = problem; } }); }
    private static void require(boolean value, String reason) { if (!value) throw new AssertionError(reason); }
    private static void capture(String name) throws Exception { var mc = Minecraft.getInstance(); try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(mc.gameDirectory.toPath().resolve(name)); } }
    private static void finish(Throwable problem) {
        done = true; var mc = Minecraft.getInstance();
        String result = problem == null ? "PIGMEE_REMOTE_CLIENT_PASS: 720-block distant terrain/entities/block updates, moving bounded window, unchanged logical body/world with native fall/knockback sync, exit releases client/server view and actor stop unloads chunk" : "PIGMEE_REMOTE_CLIENT_FAIL phase=" + phase + ": " + problem;
        System.out.println(result); if (problem != null) problem.printStackTrace();
        if (problem != null) try { capture("pigmee-remote-failure.png"); } catch (Exception ignored) { }
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-remote-result.txt"), result); } catch (Exception ignored) { }
        mc.stop();
    }
}

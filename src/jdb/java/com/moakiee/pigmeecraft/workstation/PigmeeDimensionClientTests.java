package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeDimensionClientTests {
    private static final BlockPos FLOOR = new BlockPos(24, 99, 24);
    private static final BlockPos TARGET = FLOOR.offset(0, 1, 2);
    private static final BlockPos LIGHT = FLOOR.offset(2, 1, 0);
    private static final BlockPos HANDOFF = FLOOR.offset(49, 0, 0);
    private static int ticks, phase;
    private static volatile UUID netherActor, endActor, standId, token;
    private static boolean done, inNetherFrame, inEndFrame;
    private static CompletableFuture<Void> work;
    private static Vec3 ownerPosition;
    private static double actorStartZ;
    private static final java.util.List<String> HEARD = new java.util.concurrent.CopyOnWriteArrayList<>();

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onPositionSound(net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition event) {
        if (Boolean.getBoolean("pigmeecraft.pigmeeDimensionClientProbe") && event.getLevel().isClientSide() && event.getSound() != null) {
            HEARD.add(event.getLevel().dimension().location() + "|" + event.getSound().value().getLocation());
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onEntitySound(net.neoforged.neoforge.event.PlayLevelSoundEvent.AtEntity event) {
        if (Boolean.getBoolean("pigmeecraft.pigmeeDimensionClientProbe") && event.getLevel().isClientSide() && event.getSound() != null) {
            HEARD.add(event.getLevel().dimension().location() + "|" + event.getSound().value().getLocation());
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeDimensionClientProbe")
                || event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var subject = event.getCamera().getEntity();
        if (subject == null || event.getLevelRenderer().countRenderedSections() == 0) return;
        if (subject.getUUID().equals(netherActor) && subject.level().dimension() == Level.NETHER) inNetherFrame = true;
        if (subject.getUUID().equals(endActor) && subject.level().dimension() == Level.END) inEndFrame = true;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeDimensionClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        try {
            if (++ticks > 1600) {
                var view = PigmeeControlScreen.dimensionLevel();
                throw new AssertionError("dimension client timeout at phase " + phase + " screen=" + mc.screen
                        + " rendered=" + inNetherFrame + "/" + inEndFrame
                        + " body=" + (mc.player == null ? "missing" : mc.player.position() + " held="
                                + PigmeeRemoteControlItem.bound(mc.player.getMainHandItem()) + " expected=" + netherActor
                                + " block=" + mc.level.getBlockState(TARGET))
                        + " view=" + (view == null ? "closed" : view.dimension().location() + " "
                                + view.getBlockState(TARGET) + " light=" + view.getBrightness(LightLayer.BLOCK, LIGHT)
                                + " stand=" + hasStand(view) + " chunks=" + view.getChunkSource().getLoadedChunksCount())
                                + " heard=" + HEARD);
            }
            if (mc.player == null || mc.getSingleplayerServer() == null || mc.level == null || ticks % 10 != 0) return;
            if (work != null) {
                if (!work.isDone()) return;
                work.join();
                work = null;
            }
            mc.setWindowActive(true);
            switch (phase) {
                case 0 -> server(mc, owner -> {
                    var body = owner.serverLevel();
                    var nether = owner.server.getLevel(Level.NETHER);
                    var end = owner.server.getLevel(Level.END);
                    PigmeeCarrierGameTests.buildSpace(body, FLOOR);
                    buildNetherRoom(nether, FLOOR);
                    buildNetherRoom(nether, HANDOFF);
                    PigmeeCarrierGameTests.buildSpace(end, FLOOR);
                    body.setBlockAndUpdate(TARGET, Blocks.OBSIDIAN.defaultBlockState());
                    nether.setBlockAndUpdate(TARGET, Blocks.NETHERRACK.defaultBlockState());
                    end.setBlockAndUpdate(TARGET, Blocks.END_STONE.defaultBlockState());
                    nether.setBlockAndUpdate(LIGHT, Blocks.GLOWSTONE.defaultBlockState());
                    var stand = EntityType.ARMOR_STAND.create(nether);
                    stand.moveTo(FLOOR.getX() - .5, FLOOR.getY() + 1, FLOOR.getZ() + .5);
                    standId = stand.getUUID();
                    nether.addFreshEntity(stand);
                    owner.setGameMode(GameType.SURVIVAL);
                    ownerPosition = new Vec3(FLOOR.getX() + .5, FLOOR.getY() + 1, FLOOR.getZ() - 1.5);
                    owner.teleportTo(body, ownerPosition.x, ownerPosition.y, ownerPosition.z, 0, 0);
                    owner.getInventory().clearContent();
                    owner.getInventory().selected = 0;
                    var manager = PigmeeWorkstationRuntime.manager(owner.server);
                    var actor = manager.create(owner.getUUID(), nether, Vec3.atBottomCenterOf(FLOOR.above()), 0);
                    actor.setXRot(27);
                    actor.getInventory().setItem(0, Items.SMOOTH_STONE.getDefaultInstance());
                    netherActor = actor.getUUID();
                    endActor = manager.create(owner.getUUID(), end, Vec3.atBottomCenterOf(FLOOR.above()), 0).getUUID();
                    manager.deactivate(endActor);
                    giveRemote(owner, netherActor);
                });
                case 1 -> {
                    if (!netherActor.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem())) || mc.screen != null) return;
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                case 2 -> {
                    var view = PigmeeControlScreen.dimensionLevel();
                    if (view == null || !inNetherFrame || !view.getBlockState(TARGET).is(Blocks.NETHERRACK)
                            || view.getBrightness(LightLayer.BLOCK, LIGHT) < 14
                            || !hasStand(view)) return;
                    require(mc.level.dimension() == Level.OVERWORLD && mc.player.level() == mc.level
                            && mc.getCameraEntity() == mc.player && mc.level.getBlockState(TARGET).is(Blocks.OBSIDIAN)
                            && mc.player.position().distanceToSqr(ownerPosition) < .01, "body remains in the Overworld");
                    token = PigmeeControlScreen.renderState().token();
                    HEARD.clear();
                    server(mc, owner -> {
                        var manager = PigmeeWorkstationRuntime.manager(owner.server);
                        require(manager.controls().isReady(owner, token),
                                "server accepted client readiness handshake for detached dimension view");
                        var actor = manager.active(netherActor);
                        var nether = actor.serverLevel();
                        var stand = nether.getEntity(standId);
                        nether.playSound(actor, FLOOR, net.minecraft.sounds.SoundEvents.GHAST_AMBIENT, net.minecraft.sounds.SoundSource.HOSTILE, 1, 1);
                        nether.playSound(null, stand, net.minecraft.sounds.SoundEvents.ARMOR_STAND_HIT, net.minecraft.sounds.SoundSource.NEUTRAL, 1, 1);
                        actor.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                        owner.serverLevel().playSound(null, FLOOR, net.minecraft.sounds.SoundEvents.VILLAGER_CELEBRATE, net.minecraft.sounds.SoundSource.NEUTRAL, 1, 1);
                    });
                    require(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getBlockPos().equals(TARGET),
                            "native pick hits the Nether block at overlapping coordinates");
                    mc.screen.keyPressed(GLFW.GLFW_KEY_E, 0, 0);
                    mc.screen.keyReleased(GLFW.GLFW_KEY_E, 0, 0);
                }
                case 3 -> {
                    var view = PigmeeControlScreen.dimensionLevel();
                    if (view == null || !view.getBlockState(TARGET.north()).is(Blocks.SMOOTH_STONE)) return;
                    require(HEARD.contains(Level.NETHER.location() + "|" + net.minecraft.sounds.SoundEvents.GHAST_AMBIENT.getLocation())
                            && HEARD.contains(Level.NETHER.location() + "|" + net.minecraft.sounds.SoundEvents.ARMOR_STAND_HIT.getLocation())
                            && HEARD.contains(Level.NETHER.location() + "|" + net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME.getLocation()),
                            "cross-dimension positional, entity, and notify sounds play on detached Nether level: " + HEARD);
                    require(HEARD.stream().noneMatch(entry -> entry.endsWith("|" + net.minecraft.sounds.SoundEvents.VILLAGER_CELEBRATE.getLocation())),
                            "overlapping-coordinate Overworld sound is suppressed while observing Nether: " + HEARD);
                    actorStartZ = view.getPlayerByUUID(netherActor).getZ();
                    mc.screen.keyPressed(GLFW.GLFW_KEY_W, 0, 0);
                }
                case 4 -> {
                    var view = PigmeeControlScreen.dimensionLevel();
                    if (view == null || view.getPlayerByUUID(netherActor).getZ() <= actorStartZ + .1) return;
                    mc.screen.keyReleased(GLFW.GLFW_KEY_W, 0, 0);
                    server(mc, owner -> {
                        var actor = PigmeeWorkstationRuntime.manager(owner.server).active(netherActor);
                        require(actor.getInventory().getItem(0).isEmpty() && owner.getInventory().countItem(Items.SMOOTH_STONE) == 0,
                                "native placement consumes only the remote actor's item");
                        require(actor.getZ() > actorStartZ + .1 && owner.position().distanceToSqr(ownerPosition) < .01,
                                "movement input moves only the remote actor");
                        float actorHealth = actor.getHealth();
                        owner.hurt(owner.damageSources().generic(), 3);
                        require(owner.getHealth() < 20 && actor.getHealth() == actorHealth, "damage stays on the operator's body");
                        actor.serverLevel().setBlockAndUpdate(HANDOFF, Blocks.GOLD_BLOCK.defaultBlockState());
                        actor.teleportTo(HANDOFF.getX() + .5, HANDOFF.getY() + 1, HANDOFF.getZ() + .5);
                    });
                }
                case 5 -> {
                    var view = PigmeeControlScreen.dimensionLevel();
                    if (view == null || !view.getBlockState(HANDOFF).is(Blocks.GOLD_BLOCK)
                            || view.getBlockState(TARGET).is(Blocks.NETHERRACK)) return;
                    require(view.getChunkSource().getLoadedChunksCount() <= 25, "detached remote cache is capped at 25 chunks");
                    mc.setWindowActive(false);
                    mc.screen.tick();
                    mc.setWindowActive(true);
                    require(PigmeeControlScreen.dimensionLevel() == null && mc.level.getBlockState(TARGET).is(Blocks.OBSIDIAN),
                            "focus loss releases the detached view and restores the body cache");
                    server(mc, owner -> giveRemote(owner, endActor));
                }
                case 6 -> {
                    if (!endActor.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem()))) return;
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                case 7 -> {
                    var view = PigmeeControlScreen.dimensionLevel();
                    if (view == null || !inEndFrame || !view.getBlockState(TARGET).is(Blocks.END_STONE)) return;
                    var state = PigmeeControlScreen.renderState();
                    require(state.actor().equals(endActor) && !state.token().equals(token), "new lease opens the parked End actor");
                    PigmeeControlScreen.receiveDimension(new PigmeeDimensionFramePacket(token, 0, 1, new byte[] {0}));
                    require(PigmeeControlScreen.dimensionLevel() == view, "late frame for old lease is discarded");
                    server(mc, owner -> {
                        var manager = PigmeeWorkstationRuntime.manager(owner.server);
                        var actor = manager.active(endActor);
                        require(actor.serverLevel().dimension() == Level.END, "parked actor resumes in its saved dimension");
                        require(!manager.controls().input(owner, token, 1000, 1, 0, 0), "old input stays rejected");
                        actor.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(Items.EMERALD, 11));
                        var keep = actor.level().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
                        boolean prior = keep.get();
                        keep.set(true, owner.server);
                        try { actor.hurt(actor.damageSources().genericKill(), 1000); }
                        finally { keep.set(prior, owner.server); }
                    });
                }
                case 8 -> {
                    if (mc.screen instanceof PigmeeControlScreen) return;
                    require(PigmeeControlScreen.dimensionLevel() == null && mc.level.getBlockState(TARGET).is(Blocks.OBSIDIAN),
                            "remote death releases the detached cache and leaves the body world intact");
                    HEARD.clear();
                    server(mc, owner -> {
                        var manager = PigmeeWorkstationRuntime.manager(owner.server);
                        var embedded = owner.server.getWorldData().getLoadedPlayerTag();
                        require(embedded != null, "source world has an older embedded host snapshot");
                        var original = embedded.copy();
                        var result = manager.recoverDeathInventory(owner, endActor);
                        require(result.received() == 11 && result.remaining() == 0, "host claims the End actor's retained inventory");
                        require(embedded.equals(original) && PigmeeDeathRecovery.selectHostSnapshot(owner, embedded) == null,
                                "the earlier embedded inventory and receipt remain an independent baseline");
                        var reloaded = owner.server.getPlayerList().load(owner).orElseThrow();
                        require(reloaded != embedded && owner.getInventory().countItem(Items.EMERALD) == 11,
                                "native host loading prefers the newer playerdata over its older embedded snapshot");
                        require(manager.recoverDeathInventory(owner, endActor).received() == 0,
                                "host reload keeps the claim receipt");
                        owner.serverLevel().playSound(null, FLOOR, net.minecraft.sounds.SoundEvents.VILLAGER_CELEBRATE, net.minecraft.sounds.SoundSource.NEUTRAL, 1, 1);
                        System.out.println("PIGMEE_INTEGRATED_RECOVERY_PASS");
                    });
                }
                case 9 -> {
                    if (!HEARD.contains(Level.OVERWORLD.location() + "|" + net.minecraft.sounds.SoundEvents.VILLAGER_CELEBRATE.getLocation())) return;
                    finish(null);
                    return;
                }
                default -> throw new AssertionError("unexpected phase");
            }
            System.out.println("PIGMEE_DIMENSION_CLIENT_PHASE " + phase);
            phase++;
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private static void giveRemote(ServerPlayer owner, UUID id) {
        var remote = PigmeeItems.PIGMEE_REMOTE_CONTROL.toStack();
        CustomData.update(DataComponents.CUSTOM_DATA, remote, nbt -> nbt.putUUID("PigmeeActor", id));
        owner.setItemInHand(InteractionHand.MAIN_HAND, remote);
        owner.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
        owner.containerMenu.broadcastFullState();
    }

    private static void buildNetherRoom(net.minecraft.server.level.ServerLevel level, BlockPos floor) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = 0; dy <= 4; dy++) {
                    boolean shell = Math.abs(dx) == 4 || Math.abs(dz) == 4 || dy == 0 || dy == 4;
                    level.setBlock(floor.offset(dx, dy, dz), (shell ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
                }
            }
        }
    }

    private static boolean hasStand(net.minecraft.client.multiplayer.ClientLevel view) {
        for (var entity : view.entitiesForRendering()) {
            if (entity.getUUID().equals(standId)) return entity.isAlive();
        }
        return false;
    }

    private static void server(Minecraft mc, java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        var owner = mc.player.getUUID();
        work = server.submit(() -> action.accept(server.getPlayerList().getPlayer(owner)));
    }

    private static void require(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }

    private static void finish(Throwable failure) {
        done = true;
        var mc = Minecraft.getInstance();
        var message = failure == null ? "PIGMEE_DIMENSION_CLIENT_PASS" : "PIGMEE_DIMENSION_CLIENT_FAIL phase " + phase + " " + failure;
        if (failure != null) failure.printStackTrace();
        System.out.println(message);
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-dimension-client-result.txt"), message); }
        catch (java.io.IOException error) { throw new AssertionError(error); }
        mc.stop();
    }
}

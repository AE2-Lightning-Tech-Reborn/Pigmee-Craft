package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_release")
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeReleaseGameTests {
    private static final Map<UUID, Hook> HOOKS = new HashMap<>();
    private static final Map<UUID, Runnable> CLOSE_HOOKS = new HashMap<>(), LEAVE_HOOKS = new HashMap<>();
    private static int nextFixture;
    private static final class Hook {
        final ChunkPos pos; Runnable action; int count;
        Hook(ChunkPos pos, Runnable action) { this.pos = pos; this.action = action; }
    }
    @SubscribeEvent public static void unwatch(ChunkWatchEvent.UnWatch event) {
        var hook = HOOKS.get(event.getPlayer().getUUID());
        if (hook == null || !hook.pos.equals(event.getPos())) return;
        hook.count++; var action = hook.action; hook.action = null;
        if (action != null) action.run();
    }
    @SubscribeEvent public static void close(net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Close event) {
        var hook = CLOSE_HOOKS.remove(event.getEntity().getUUID());
        if (hook != null) hook.run();
    }
    @SubscribeEvent public static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
        var hook = LEAVE_HOOKS.remove(event.getEntity().getUUID());
        if (hook != null) hook.run();
    }

    @GameTest(template = "empty")
    public static void deathDuringStopCloseKeepsNativeTombstone(GameTestHelper h) {
        try (var f = new Fixture(h, false)) {
            f.level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY).set(false, f.level.getServer());
            f.actor.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 7));
            CLOSE_HOOKS.put(f.actor.getUUID(), () -> f.actor.hurt(f.level.damageSources().genericKill(), 1000));
            f.manager.deactivate(f.actor.getUUID());
            h.assertTrue(f.manager.active(f.actor.getUUID()) == null && f.manager.status(f.actor.getUUID()).contains("DEAD")
                    && f.manager.death(f.actor.getUUID()) != null && f.actor.getInventory().getItem(0).isEmpty(),
                    "death in native close settles the tombstone and cannot become a dormant inventory");
            boolean refused = false;
            try { f.manager.activate(f.actor.getUUID()); } catch (IllegalStateException expected) { refused = true; }
            h.assertTrue(refused, "the dead identity cannot be restarted");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void nestedStopWaitsForCloseInventorySettlement(GameTestHelper h) {
        try (var f = new Fixture(h, false)) {
            f.actor.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 7));
            CLOSE_HOOKS.put(f.actor.getUUID(), () -> {
                f.manager.deactivate(f.actor.getUUID());
                f.actor.getInventory().getItem(0).grow(4);
            });
            f.manager.deactivate(f.actor.getUUID());
            var restored = f.manager.activate(f.actor.getUUID());
            h.assertTrue(restored != f.actor && restored.getInventory().getItem(0).is(Items.DIAMOND)
                    && restored.getInventory().getItem(0).getCount() == 11,
                    "one snapshot captures the inventory after the outer native close returns");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void nativeLeaveCannotRestartIdentityBeforeStopCompletes(GameTestHelper h) {
        try (var f = new Fixture(h, false)) {
            int[] attempts = {0}, refusals = {0};
            CLOSE_HOOKS.put(f.actor.getUUID(), () -> {
                attempts[0]++;
                try { f.manager.activate(f.actor.getUUID()); } catch (IllegalStateException expected) { refusals[0]++; }
            });
            LEAVE_HOOKS.put(f.actor.getUUID(), () -> {
                attempts[0]++;
                try { f.manager.activate(f.actor.getUUID()); } catch (IllegalStateException expected) { refusals[0]++; }
            });
            f.manager.deactivate(f.actor.getUUID());
            h.assertTrue(attempts[0] == 2 && refusals[0] == 2 && f.manager.active(f.actor.getUUID()) == null,
                    "native close and leave reject activation until the original body is fully detached");
            var restored = f.manager.activate(f.actor.getUUID());
            h.assertTrue(restored != f.actor && f.manager.active(f.actor.getUUID()) == restored,
                    "ordinary activation works after stop settlement");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void miningReleaseKeepsShieldAndBothButtonsCanReleaseInOneTick(GameTestHelper h) {
        try (var f = new Fixture(h, false)) {
            f.actor.setItemInHand(InteractionHand.OFF_HAND, Items.SHIELD.getDefaultInstance());
            f.actor.startUsingItem(InteractionHand.OFF_HAND);
            h.assertTrue(f.act(0, PigmeeNativeActions.STOP_BREAK) && f.actor.isUsingItem(),
                    "left-button release does not release the held offhand shield");
            h.assertTrue(f.act(1, PigmeeNativeActions.RELEASE_USE) && !f.actor.isUsingItem(),
                    "right-button release still executes in the same tick as mining release");
            h.assertTrue(!f.act(2, PigmeeNativeActions.STOP_BREAK) && !f.act(3, PigmeeNativeActions.RELEASE_USE),
                    "each release kind remains limited to once per tick");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void unwatchReleaseDoesNotRepeatEventOrReopenOldWindow(GameTestHelper h) {
        try (var f = new Fixture(h, true)) {
            var hook = f.arm(() -> f.manager.controls().release(f.owner, f.lease.token));
            f.moveWindow();
            h.assertTrue(hook.count == 1 && f.ghostOpenings() == 0 && f.view.chunkCount() == 0
                    && !f.manager.controls().isCurrent(f.owner, f.lease.token),
                    "unwatch release is final: events=" + hook.count + ", late active frames=" + f.ghostOpenings());
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void unwatchRenewalPreservesNewLeaseAndNeverSendsOldActiveWindow(GameTestHelper h) {
        try (var f = new Fixture(h, true)) {
            PigmeeControlLeases.Lease[] renewed = new PigmeeControlLeases.Lease[1];
            var hook = f.arm(() -> {
                f.manager.controls().release(f.owner, f.lease.token);
                renewed[0] = f.manager.controls().acquire(f.owner, f.actor.getUUID());
            });
            f.moveWindow();
            h.assertTrue(hook.count == 1 && f.ghostOpenings() == 0 && renewed[0] != null
                    && f.manager.controls().isCurrent(f.owner, renewed[0].token),
                    "callback renewal retains only new generation: events=" + hook.count + ", late active frames=" + f.ghostOpenings());
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void unwatchDeactivationCannotSendAnyLaterActiveWindow(GameTestHelper h) {
        try (var f = new Fixture(h, true)) {
            var hook = f.arm(() -> f.manager.deactivate(f.actor.getUUID()));
            f.moveWindow();
            h.assertTrue(hook.count == 1 && f.ghostOpenings() == 0 && f.manager.active(f.actor.getUUID()) == null,
                    "callback stop closes window once: events=" + hook.count + ", late active frames=" + f.ghostOpenings());
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void unwatchNativeHandoffPreservesPendingBodyChunk(GameTestHelper h) {
        try (var f = new Fixture(h, true)) {
            var pos = f.actor.chunkPosition();
            var hook = f.arm(() -> {
                f.owner.setChunkTrackingView(ChunkTrackingView.of(pos, 2));
                f.owner.connection.chunkSender.markChunkPendingToSend(f.level.getChunk(pos.x, pos.z));
            });
            f.moveWindow();
            h.assertTrue(hook.count == 1 && f.owner.connection.chunkSender.isPending(pos.toLong()),
                    "body subscription acquired in UnWatch hook retains its native pending send");
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void clientReadinessHandshakeAndGating(GameTestHelper h) {
        var f = new Fixture(h, false);
        var stranger = new Principal(f.level);
        stranger.moveTo(f.owner.getX(), f.owner.getY(), f.owner.getZ(), 0, 0);
        f.actor.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 7));
        f.actor.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(Items.COBBLESTONE, 16));
        var leases = f.manager.controls();
        UUID id = f.actor.getUUID();

        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), f.level.registryAccess(), net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        try {
            var encoded = new PigmeeControlReadyPacket(id);
            PigmeeControlReadyPacket.STREAM_CODEC.encode(buffer, encoded);
            var decoded = PigmeeControlReadyPacket.STREAM_CODEC.decode(buffer);
            h.assertTrue(decoded.token().equals(id) && !buffer.isReadable(), "ready packet codec round-trip");
        } finally { buffer.release(); }

        leases.awaitReady(f.lease);
        h.assertTrue(leases.isCurrent(f.owner, f.lease.token) && !leases.isReady(f.owner, f.lease.token), "opened lease starts unready");
        h.assertTrue(!leases.input(f.owner, f.lease.token, 0, 1, 90, 15), "movement rejected before client ready");
        h.assertTrue(!leases.action(f.owner, f.lease.token, 0, 0, 1, 90, 15), "slot action rejected before client ready");
        h.assertTrue(!leases.action(f.owner, f.lease.token, 0, PigmeeNativeActions.OPEN_INVENTORY, 0, 0, 0), "menu open rejected before client ready");
        h.assertTrue(!leases.menuClick(f.owner, new PigmeeMenuClickPacket(f.lease.token, f.lease.menus.generation(), 0, 0, 0, 0, net.minecraft.world.inventory.ClickType.PICKUP.ordinal())), "menu click rejected before client ready");
        h.assertTrue(!f.actor.hasControlInput() && f.actor.getInventory().selected == 0 && !f.lease.menus.visible() && f.actor.getYRot() == 0, "rejected premature packets do not mutate actor");
        h.assertTrue(!leases.confirmReady(stranger, f.lease.token), "stranger cannot confirm ready");
        h.assertTrue(!leases.confirmReady(f.owner, UUID.randomUUID()), "wrong token cannot confirm ready");
        h.assertTrue(leases.confirmReady(f.owner, f.lease.token) && leases.isReady(f.owner, f.lease.token) && "ready".equals(f.lease.actionResult), "owner confirms ready once");
        h.assertTrue(!leases.confirmReady(f.owner, f.lease.token), "duplicate ready confirmation rejected");
        h.assertTrue(leases.input(f.owner, f.lease.token, 0, 1, 45, 5), "first input accepted immediately after ready with sequence 0");
        h.assertTrue(leases.action(f.owner, f.lease.token, 0, 0, 1, 45, 5) && f.actor.getInventory().selected == 1, "first action accepted after ready with sequence 0");

        var cancelled = leases.acquire(f.owner, id);
        leases.awaitReady(cancelled);
        h.assertTrue(!leases.isReady(f.owner, cancelled.token), "new lease starts unready");
        leases.release(f.owner, cancelled.token);
        h.assertTrue(!leases.isCurrent(f.owner, cancelled.token) && !leases.controlsActor(id) && !leases.confirmReady(f.owner, cancelled.token), "unready lease can be released early");

        var expiring = leases.acquire(f.owner, id);
        leases.awaitReady(expiring);
        h.runAtTickTime(PigmeeControlLeases.HANDSHAKE_TIMEOUT_TICKS + 5, () -> {
            try {
                h.assertTrue(!leases.isCurrent(f.owner, expiring.token) && !leases.controlsActor(id) && !leases.confirmReady(f.owner, expiring.token),
                        "unconfirmed lease times out cleanly");
            } finally { f.close(); }
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "remote_ready", timeoutTicks = 80)
    public static void remoteReadinessRequiresDeliveredCenterChunk(GameTestHelper h) {
        var f = new Fixture(h, true);
        var pos = f.actor.chunkPosition();
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(f.level.getChunkSource().chunkMap.getChunkToSend(pos.toLong()) != null,
                            "actor chunk reaches sendable state");
                })
                .thenExecute(() -> {
                    try {
                        var leases = f.manager.controls();
                        var lease = leases.acquire(f.owner, f.actor.getUUID());
                        leases.open(lease);
                        h.assertTrue(leases.isCurrent(f.owner, lease.token) && !leases.isReady(f.owner, lease.token),
                                "opened remote lease waits for client readiness");
                        h.assertTrue(f.owner.connection.chunkSender.isPending(pos.toLong()),
                                "distant actor chunk starts pending delivery");
                        h.assertTrue(!leases.confirmReady(f.owner, lease.token) && !leases.isReady(f.owner, lease.token),
                                "server rejects ready confirmation before center chunk is sent");
                        h.assertTrue(!leases.input(f.owner, lease.token, 0, 1, 0, 0) && !leases.action(f.owner, lease.token, 0, 0, 0, 0, 0),
                                "input and action remain blocked while center chunk is pending");
                        for (int batch = 0; batch < 16 && f.owner.connection.chunkSender.isPending(pos.toLong()); batch++) {
                            f.owner.connection.chunkSender.sendNextChunks(f.owner);
                            f.owner.connection.chunkSender.onChunkBatchReceivedByClient(64.0F);
                        }
                        h.assertTrue(!f.owner.connection.chunkSender.isPending(pos.toLong()),
                                "chunk sender delivers pending actor chunk");
                        h.assertTrue(leases.confirmReady(f.owner, lease.token) && leases.isReady(f.owner, lease.token),
                                "ready confirmation succeeds once center chunk is delivered");
                        h.assertTrue(!leases.confirmReady(f.owner, lease.token),
                                "duplicate ready confirmation is rejected");
                        h.assertTrue(leases.input(f.owner, lease.token, 0, 1, 0, 0) && leases.action(f.owner, lease.token, 0, 0, 0, 0, 0),
                                "input and action succeed after readiness confirmation");
                    } finally { f.close(); }
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "remote_audio", timeoutTicks = 120)
    public static void remoteAndCrossDimensionAudioForwarding(GameTestHelper h) {
        var f = new Fixture(h, true);
        var pos = f.actor.chunkPosition();
        var nether = f.level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        var netherPos = new BlockPos(32, 100, 32);
        nether.setBlockAndUpdate(netherPos.below(), Blocks.NETHERRACK.defaultBlockState());
        var netherActor = f.manager.create(f.owner.getUUID(), nether, Vec3.atBottomCenterOf(netherPos), 0);
        var netherChunk = netherActor.chunkPosition();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(
                        f.level.getChunkSource().chunkMap.getChunkToSend(pos.toLong()) != null
                                && nether.getChunkSource().chunkMap.getChunkToSend(netherChunk.toLong()) != null,
                        "remote and cross-dimension actor chunks reach sendable state"))
                .thenExecute(() -> {
                    var leases = f.manager.controls();
                    try {
                        var lease = leases.acquire(f.owner, f.actor.getUUID());
                        leases.open(lease);
                        f.owner.audioPackets.clear();

                        // No audio forwards before client readiness confirmation.
                        f.level.playSound(f.actor, f.actor.blockPosition(), net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                        f.level.playSound(null, f.actor, net.minecraft.sounds.SoundEvents.VILLAGER_YES, net.minecraft.sounds.SoundSource.NEUTRAL, 1, 1);
                        f.level.levelEvent(f.actor, 2001, f.actor.blockPosition(), net.minecraft.world.level.block.Block.getId(Blocks.STONE.defaultBlockState()));
                        f.actor.playNotifySound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, 1, 1);
                        h.assertTrue(f.owner.audioPackets.isEmpty(), "audio blocked before readiness confirmation: " + f.owner.audioPackets.size());

                        for (int batch = 0; batch < 16 && f.owner.connection.chunkSender.isPending(pos.toLong()); batch++) {
                            f.owner.connection.chunkSender.sendNextChunks(f.owner);
                            f.owner.connection.chunkSender.onChunkBatchReceivedByClient(64.0F);
                        }
                        h.assertTrue(leases.confirmReady(f.owner, lease.token), "remote lease ready");
                        f.owner.audioPackets.clear();

                        // Forward distant positional (including except==actor), entity, levelEvent, notify and stop sound packets.
                        f.level.playSound(f.actor, f.actor.blockPosition(), net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                        f.level.playSound(null, f.actor, net.minecraft.sounds.SoundEvents.VILLAGER_YES, net.minecraft.sounds.SoundSource.NEUTRAL, 1, 1);
                        f.level.levelEvent(f.actor, 2001, f.actor.blockPosition(), net.minecraft.world.level.block.Block.getId(Blocks.STONE.defaultBlockState()));
                        f.actor.playNotifySound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, 1, 1);
                        f.actor.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(
                                net.minecraft.sounds.SoundEvents.ANVIL_LAND.getLocation(), net.minecraft.sounds.SoundSource.BLOCKS));
                        h.assertTrue(f.owner.audioPackets.size() == 5, "all five distant audio packets forwarded once: " + f.owner.audioPackets.size());

                        // Excluded owner, out-of-range sound, global level event, and already-within-owner-radius sound do not duplicate.
                        f.owner.audioPackets.clear();
                        f.level.playSound(f.owner, f.actor.blockPosition(), net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                        f.level.playSound(null, f.actor.getX() + 100, f.actor.getY(), f.actor.getZ(), net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                        f.level.globalLevelEvent(1023, f.actor.blockPosition(), 0);
                        f.owner.moveTo(f.actor.getX() - 2, f.actor.getY(), f.actor.getZ(), 0, 0);
                        f.level.playSound(f.actor, f.actor.blockPosition(), net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                        h.assertTrue(f.owner.audioPackets.isEmpty(), "excluded, far, global, and already-local sounds are not duplicated: " + f.owner.audioPackets.size());

                        leases.release(f.owner, lease.token);
                        f.owner.moveTo(f.actor.getX() - 720, f.actor.getY(), f.actor.getZ(), 0, 0);
                        f.owner.audioPackets.clear();
                        f.level.playSound(f.actor, f.actor.blockPosition(), net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                        h.assertTrue(f.owner.audioPackets.isEmpty(), "released lease forwards no further sounds");

                        // Cross-dimension forwarding through PigmeeDimensionFramePacket.
                        UUID netherId = netherActor.getUUID();
                        f.owner.setItemInHand(InteractionHand.MAIN_HAND, PigmeeItems.PIGMEE_REMOTE_CONTROL.get().getDefaultInstance());
                        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                                f.owner.getMainHandItem(), tag -> tag.putUUID("PigmeeActor", netherId));
                        f.owner.dimensionFrames.clear();
                        var crossLease = leases.acquire(f.owner, netherId);
                        leases.open(crossLease);
                        f.owner.dimensionFrames.clear();
                        nether.playSound(netherActor, netherPos, net.minecraft.sounds.SoundEvents.GHAST_AMBIENT, net.minecraft.sounds.SoundSource.HOSTILE, 1, 1);
                        h.assertTrue(f.owner.dimensionFrames.isEmpty(), "cross-dimension audio blocked before ready");

                        h.assertTrue(leases.confirmReady(f.owner, crossLease.token), "cross-dimension lease ready");
                        f.owner.dimensionFrames.clear();
                        nether.playSound(netherActor, netherPos, net.minecraft.sounds.SoundEvents.GHAST_AMBIENT, net.minecraft.sounds.SoundSource.HOSTILE, 1, 1);
                        nether.playSound(null, netherActor, net.minecraft.sounds.SoundEvents.BLAZE_AMBIENT, net.minecraft.sounds.SoundSource.HOSTILE, 1, 1);
                        nether.levelEvent(netherActor, 2001, netherPos, net.minecraft.world.level.block.Block.getId(Blocks.NETHERRACK.defaultBlockState()));
                        netherActor.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                        netherActor.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(
                                net.minecraft.sounds.SoundEvents.GHAST_AMBIENT.getLocation(), net.minecraft.sounds.SoundSource.HOSTILE));
                        // Overworld sound at the exact same coordinates must never enter the Nether stream.
                        f.level.playSound(null, netherPos, net.minecraft.sounds.SoundEvents.VILLAGER_CELEBRATE, net.minecraft.sounds.SoundSource.NEUTRAL, 1, 1);

                        var codec = net.minecraft.network.protocol.game.GameProtocols.CLIENTBOUND_TEMPLATE.bind(buf ->
                                new net.minecraft.network.RegistryFriendlyByteBuf(buf, f.level.registryAccess(),
                                        net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE)).codec();
                        int soundCount = 0, entitySoundCount = 0, levelEventCount = 0, stopCount = 0;
                        for (var frame : f.owner.dimensionFrames) {
                            h.assertTrue(frame.token().equals(crossLease.token) && frame.offset() == 0 && frame.data().length == frame.length(),
                                    "audio frame bound to active cross-dimension lease");
                            var buf = io.netty.buffer.Unpooled.wrappedBuffer(frame.data());
                            try {
                                h.assertTrue(buf.readUnsignedByte() == 0, "native packet frame kind");
                                var decoded = PigmeeDimensionFramePacket.decode(buf, codec);
                                if (decoded instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket) soundCount++;
                                else if (decoded instanceof net.minecraft.network.protocol.game.ClientboundSoundEntityPacket) entitySoundCount++;
                                else if (decoded instanceof net.minecraft.network.protocol.game.ClientboundLevelEventPacket) levelEventCount++;
                                else if (decoded instanceof net.minecraft.network.protocol.game.ClientboundStopSoundPacket) stopCount++;
                            } finally { buf.release(); }
                        }
                        h.assertTrue(soundCount == 2 && entitySoundCount == 1 && levelEventCount == 1 && stopCount == 1,
                                "exact five cross-dimension audio packets forwarded without Overworld bleed: sound=" + soundCount
                                        + " entity=" + entitySoundCount + " levelEvent=" + levelEventCount + " stop=" + stopCount);
                    } finally {
                        f.manager.deactivate(netherActor.getUUID());
                        f.close();
                    }
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "death_controller_notice", timeoutTicks = 80)
    public static void actorDeathNotifiesControllerEvenWhenBroadcastDisabledAndOperatorDeathExitsImmediately(GameTestHelper h) {
        var broadcastConfig = (net.neoforged.neoforge.common.ModConfigSpec.BooleanValue)
                com.moakiee.pigmeecraft.config.PigmeeCommonConfig.SPEC.getValues().get("workstation.broadcastDeaths");
        boolean originalBroadcast = broadcastConfig.get();
        var f = new Fixture(h, false);
        try {
            broadcastConfig.set(false);
            f.owner.controlStates.clear();
            f.owner.systemMessages.clear();
            f.actor.hurt(f.actor.damageSources().fellOutOfWorld(), 1000);
            f.manager.deactivate(f.actor.getUUID());
            h.assertTrue(f.manager.death(f.actor.getUUID()) != null, "controlled actor death settled");
            h.assertTrue(!f.manager.controls().isCurrent(f.owner, f.lease.token), "actor death releases manual lease");
            h.assertTrue(f.owner.isAlive() && f.owner.getHealth() == f.owner.getMaxHealth(), "operator body remains alive and unharmed");
            h.assertTrue(f.owner.controlStates.stream().anyMatch(state -> !state.active() && "actor_dead".equals(state.actionResult())),
                    "displaced controller receives dedicated actor_dead close state");
            h.assertTrue(f.owner.systemMessages.stream().filter(msg -> msg.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc
                    && tc.getKey().equals("message.pigmeecraft.pigmee_death")).count() == 1,
                    "displaced controller still receives dedicated proxy death notice once when broadcastDeaths is false");

            // Now verify immediate operator-death release on LivingDeathEvent.
            var second = f.manager.create(f.owner.getUUID(), f.level, f.actor.position(), 0);
            f.owner.setItemInHand(InteractionHand.MAIN_HAND, PigmeeItems.PIGMEE_REMOTE_CONTROL.get().getDefaultInstance());
            PigmeeRemoteControlItem.bind(f.owner, f.owner.getMainHandItem(), second);
            var secondLease = f.manager.controls().acquire(f.owner, second.getUUID());
            h.assertTrue(f.manager.controls().isCurrent(f.owner, secondLease.token), "second lease active before operator death");
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                    new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(f.owner, f.owner.damageSources().generic()));
            h.assertTrue(!f.manager.controls().isCurrent(f.owner, secondLease.token) && !f.manager.controls().controlsActor(second.getUUID()),
                    "operator death immediately releases active remote control lease");
            f.manager.deactivate(second.getUUID());
            h.succeed();
        } finally {
            broadcastConfig.set(originalBroadcast);
            f.close();
        }
    }

    private static final class Fixture implements AutoCloseable {
        final ServerLevel level; final PigmeeActorManager manager; final Principal owner;
        final PigmeeServerPlayer actor; final PigmeeControlLeases.Lease lease; final PigmeeRemoteView view;
        final String remoteFlag; final boolean remote;
        Fixture(GameTestHelper h, boolean remote) {
            this.remote = remote; remoteFlag = System.getProperty("pigmeecraft.pigmeeRemoteView");
            if (remote) System.setProperty("pigmeecraft.pigmeeRemoteView", "true");
            level = h.getLevel(); manager = PigmeeWorkstationRuntime.manager(level.getServer()); owner = new Principal(level);
            var base = new BlockPos(92008 + 32 * nextFixture++, 100, 92008);
            level.setBlockAndUpdate(base.below(), Blocks.STONE.defaultBlockState());
            actor = manager.create(owner.getUUID(), level, Vec3.atBottomCenterOf(base), 0);
            owner.moveTo(actor.getX(), 100, actor.getZ() - 2, 0, 0);
            owner.setItemInHand(InteractionHand.MAIN_HAND, PigmeeItems.PIGMEE_REMOTE_CONTROL.get().getDefaultInstance());
            PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
            if (remote) {
                owner.moveTo(actor.getX() - 720, 100, actor.getZ(), 0, 0);
                level.addNewPlayer(owner);
            }
            lease = manager.controls().acquire(owner, actor.getUUID()); view = manager.controls().remoteView(owner);
            owner.windows.clear();
        }
        boolean act(int sequence, int action) { return manager.controls().action(owner, lease.token, sequence, action, 0, 0, 0); }
        Hook arm(Runnable action) {
            var pos = actor.chunkPosition();
            // Seed one subscribed coordinate; the test exercises the real native UnWatch callback path.
            try {
                var field = PigmeeRemoteView.class.getDeclaredField("queued"); field.setAccessible(true);
                @SuppressWarnings("unchecked") var queued = (Set<Long>) field.get(view); queued.add(pos.toLong());
            } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
            var hook = new Hook(pos, action); HOOKS.put(owner.getUUID(), hook); return hook;
        }
        void moveWindow() { actor.setPos(actor.position().add(80, 0, 0)); view.tick(); }
        int ghostOpenings() {
            boolean closed = false; int ghosts = 0;
            for (var window : owner.windows) if (window.token().equals(lease.token)) {
                if (!window.active()) closed = true; else if (closed) ghosts++;
            }
            return ghosts;
        }
        @Override public void close() {
            HOOKS.remove(owner.getUUID());
            CLOSE_HOOKS.remove(actor.getUUID()); LEAVE_HOOKS.remove(actor.getUUID());
            try { manager.controls().releaseOwner(owner); manager.deactivate(actor.getUUID()); }
            finally {
                if (remote) level.removePlayerImmediately(owner, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                if (remote) { if (remoteFlag == null) System.clearProperty("pigmeecraft.pigmeeRemoteView"); else System.setProperty("pigmeecraft.pigmeeRemoteView", remoteFlag); }
            }
        }
    }
    private static final class Principal extends ServerPlayer {
        final ArrayList<PigmeeRemoteViewPacket> windows = new ArrayList<>();
        final ArrayList<net.minecraft.network.protocol.Packet<?>> audioPackets = new ArrayList<>();
        final ArrayList<PigmeeDimensionFramePacket> dimensionFrames = new ArrayList<>();
        final ArrayList<PigmeeControlStatePacket> controlStates = new ArrayList<>();
        final ArrayList<net.minecraft.network.chat.Component> systemMessages = new ArrayList<>();
        Principal(ServerLevel level) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "ReleaseQA"), ClientInformation.createDefault());
            connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                    new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), this,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(getGameProfile(), false)) {
                @Override public boolean isAcceptingMessages() { return true; }
                @Override public boolean hasChannel(net.minecraft.resources.ResourceLocation id) {
                    return id.equals(PigmeeDimensionViewPacket.TYPE.id()) || id.equals(PigmeeDimensionFramePacket.TYPE.id());
                }
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { send(packet, null); }
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener listener) {
                    if (packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload) {
                        if (payload.payload() instanceof PigmeeRemoteViewPacket window) windows.add(window);
                        else if (payload.payload() instanceof PigmeeDimensionFramePacket frame) dimensionFrames.add(frame);
                        else if (payload.payload() instanceof PigmeeControlStatePacket state) controlStates.add(state);
                    } else if (packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket chat) {
                        systemMessages.add(chat.content());
                    } else if (packet instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket
                            || packet instanceof net.minecraft.network.protocol.game.ClientboundSoundEntityPacket
                            || packet instanceof net.minecraft.network.protocol.game.ClientboundStopSoundPacket
                            || packet instanceof net.minecraft.network.protocol.game.ClientboundLevelEventPacket) {
                        audioPackets.add(packet);
                    }
                }
            };
        }
        @Override public void sendSystemMessage(net.minecraft.network.chat.Component message, boolean overlay) {
            if (!overlay) systemMessages.add(message);
        }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}

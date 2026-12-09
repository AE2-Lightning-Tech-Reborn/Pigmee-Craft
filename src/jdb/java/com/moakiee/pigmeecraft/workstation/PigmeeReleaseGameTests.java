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
        Principal(ServerLevel level) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "ReleaseQA"), ClientInformation.createDefault());
            connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                    new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), this,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(getGameProfile(), false)) {
                @Override public boolean isAcceptingMessages() { return true; }
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { send(packet, null); }
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener listener) {
                    if (packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload
                            && payload.payload() instanceof PigmeeRemoteViewPacket window) windows.add(window);
                }
            };
        }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}

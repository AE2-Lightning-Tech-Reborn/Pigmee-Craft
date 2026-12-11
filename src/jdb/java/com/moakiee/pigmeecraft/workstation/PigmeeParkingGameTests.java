package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_parking")
@PrefixGameTestTemplate(false)
@net.neoforged.fml.common.EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeParkingGameTests {
    private static UUID denyJoinActor;

    @net.neoforged.bus.api.SubscribeEvent
    public static void denyJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (denyJoinActor != null && denyJoinActor.equals(event.getEntity().getUUID())) {
            event.setCanceled(true);
        }
    }

    @GameTest(template = "empty", batch = "startup_tickets", timeoutTicks = 120)
    public static void startupTicketsHandOffValidateAndIsolate(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var manager = PigmeeWorkstationRuntime.manager(server);
        var savedData = level.getDataStorage().computeIfAbsent(net.minecraft.world.level.ForcedChunksSavedData.factory(), "chunks");
        var position = new Vec3(17200.5, 96, 17200.5);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            level.setBlockAndUpdate(BlockPos.containing(position).offset(x, -1, z), Blocks.STONE.defaultBlockState());
        }
        var chunk = new ChunkPos(BlockPos.containing(position));
        var wrongChunk = new ChunkPos(chunk.x + 1, chunk.z);
        UUID owner = UUID.randomUUID();
        var a = manager.create(owner, level, position, 0);
        var b = manager.create(owner, level, position.add(1, 0, 0), 0);
        var dead = manager.create(owner, level, position.add(2, 0, 0), 0);
        UUID idA = a.getUUID(), idB = b.getUUID(), idDead = dead.getUUID();
        helper.assertTrue(PigmeeChunkTickets.trackedTotal(server) == 0, "active bodies hand off startup tickets to native player loading");
        helper.assertTrue(level.getChunkSource().chunkMap.getDistanceManager().hasPlayersNearby(chunk.toLong()), "native player loading active after handoff");

        // Overlapping UUID-owned startup tickets must stay isolated per actor.
        helper.assertTrue(PigmeeChunkTickets.acquire(level, idA, chunk), "acquire startup ticket for A");
        helper.assertTrue(PigmeeChunkTickets.acquire(level, idB, chunk), "acquire overlapping startup ticket for B");
        helper.assertTrue(PigmeeChunkTickets.trackedCount(server, idA) == 1 && PigmeeChunkTickets.trackedCount(server, idB) == 1, "both tracked independently");
        PigmeeChunkTickets.release(level, idA, chunk);
        helper.assertTrue(PigmeeChunkTickets.trackedCount(server, idA) == 0 && PigmeeChunkTickets.trackedCount(server, idB) == 1,
                "releasing A must not drop B's startup ticket");
        helper.assertTrue(!savedData.getEntityForcedChunks().isEmpty(), "B's startup ticket still present in ForcedChunksSavedData");
        PigmeeChunkTickets.release(level, idB, chunk);
        helper.assertTrue(PigmeeChunkTickets.trackedTotal(server) == 0, "all temporary startup tickets released");

        // Activation failure must release its startup ticket instead of leaking.
        var deniedRecord = manager.prepare(owner, level, position.add(0, 0, 1), 0, PigmeeVariant.NORMAL);
        denyJoinActor = deniedRecord.id;
        try {
            denied(helper, () -> manager.activate(deniedRecord.id), "canceled join rejects activation");
        } finally {
            denyJoinActor = null;
        }
        helper.assertTrue(PigmeeChunkTickets.trackedCount(server, deniedRecord.id) == 0, "failed activation releases its startup ticket");

        // Park A and kill dead actor, then verify LoadingValidationCallback preserves valid saved-chunk ticking tickets and prunes stale ones.
        manager.deactivate(idA);
        manager.deactivate(idB);
        dead.hurt(dead.damageSources().fellOutOfWorld(), 1000);
        manager.deactivate(idDead);
        helper.assertTrue(manager.death(idDead) != null, "dead fixture settled");

        UUID unknown = UUID.randomUUID();
        PigmeeChunkTickets.CONTROLLER.forceChunk(level, idA, chunk.x, chunk.z, true, true);
        PigmeeChunkTickets.CONTROLLER.forceChunk(level, idA, wrongChunk.x, wrongChunk.z, true, true);
        PigmeeChunkTickets.CONTROLLER.forceChunk(level, idA, chunk.x, chunk.z, true, false);
        PigmeeChunkTickets.CONTROLLER.forceChunk(level, idDead, chunk.x, chunk.z, true, true);
        PigmeeChunkTickets.CONTROLLER.forceChunk(level, unknown, chunk.x, chunk.z, true, true);

        net.neoforged.neoforge.common.world.chunk.ForcedChunkManager.reinstatePersistentChunks(level, savedData);
        helper.assertTrue(PigmeeChunkTickets.trackedCount(server, idA) == 1, "validation retains valid saved-chunk ticking ticket for dormant actor");
        helper.assertTrue(PigmeeChunkTickets.trackedCount(server, idDead) == 0 && PigmeeChunkTickets.trackedCount(server, unknown) == 0,
                "validation discards dead and unknown actor tickets");

        // Clean up the manually injected region tickets for pruned entries and release retained dormant ticket after restore.
        PigmeeChunkTickets.CONTROLLER.forceChunk(level, idA, wrongChunk.x, wrongChunk.z, false, true);
        PigmeeChunkTickets.CONTROLLER.forceChunk(level, idA, chunk.x, chunk.z, false, false);
        PigmeeChunkTickets.CONTROLLER.forceChunk(level, idDead, chunk.x, chunk.z, false, true);
        PigmeeChunkTickets.CONTROLLER.forceChunk(level, unknown, chunk.x, chunk.z, false, true);
        PigmeeChunkTickets.releaseStaleAfterRestore(server, manager.store);
        helper.assertTrue(PigmeeChunkTickets.trackedTotal(server) == 0, "stale retained startup tickets released after restore");
        helper.assertTrue(savedData.getEntityForcedChunks().isEmpty(), "no leaked entity forced chunks remain");

        // Reactivating A restores cleanly with zero leftover temporary tickets.
        var restored = manager.activate(idA);
        helper.assertTrue(restored.getUUID().equals(idA) && PigmeeChunkTickets.trackedTotal(server) == 0, "reactivation hands off cleanly");
        manager.deactivate(idA);
        helper.assertTrue(savedData.getEntityForcedChunks().isEmpty(), "no leaked tickets after final deactivation");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 220)
    public static void idleGraceRenewalAndSafeResume(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        var owner = new Principal(level);
        var stranger = new Principal(level);
        var position = new Vec3(16000.5, 96, 16000.5);
        for (int x = -2; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            level.setBlockAndUpdate(BlockPos.containing(position).offset(x, -1, z), Blocks.STONE.defaultBlockState());
        }
        owner.moveTo(position.x, position.y, position.z - 2, 0, 0);
        stranger.moveTo(owner.getX(), owner.getY(), owner.getZ(), 0, 0);
        ModConfigSpec.IntValue grace = PigmeeCommonConfig.SPEC.getValues().get("workstation.idleGraceTicks");
        int originalGrace = grace.get();
        grace.set(0);
        var actor = manager.create(owner.getUUID(), level, position, 0);
        var other = manager.create(stranger.getUUID(), level, position.add(2, 0, 0), 0);
        UUID id = actor.getUUID();
        actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
        var remote = new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get());
        owner.getInventory().setItem(0, remote);
        PigmeeRemoteControlItem.bind(owner, remote, actor);
        stranger.getInventory().setItem(0, remote.copy());
        var controls = manager.controls();
        var first = controls.acquire(owner, id);
        controls.release(owner, first.token);

        helper.runAtTickTime(20, () -> {
            helper.assertTrue(manager.active(id) == actor && manager.active(other.getUUID()) == other, "zero grace keeps uncontrolled bodies active");
            grace.set(20);
            controls.acquire(owner, id);
        });
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(manager.active(id) == actor && controls.controlsActor(id), "active lease overrides elapsed idle time");
            helper.assertTrue(manager.active(other.getUUID()) == null, "never-controlled body parks after elapsed idle time");
            var chunk = new ChunkPos(BlockPos.containing(position));
            helper.assertTrue(level.getChunkSource().chunkMap.getDistanceManager().hasPlayersNearby(chunk.toLong()),
                    "overlapping parked body leaves other body's player tickets intact");
        });
        helper.runAtTickTime(70, () -> {
            helper.assertTrue(!controls.controlsActor(id) && manager.active(id) == actor, "heartbeat expiry begins a fresh grace");
            helper.assertTrue(!controls.input(owner, first.token, 0, 1, 0, 0), "expired token cannot send movement");
            controls.acquire(owner, id);
        });
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(manager.active(id) == actor && controls.controlsActor(id), "reattach within grace reuses the same body");
            controls.releaseOwner(owner);
        });
        helper.runAtTickTime(98, () -> helper.assertTrue(manager.active(id) == actor, "second release receives the full grace"));
        helper.runAtTickTime(103, () -> {
            helper.assertTrue(manager.active(id) == null && actor.isRemoved() && manager.death(id) == null, "idle body parks without death");
            denied(helper, () -> controls.acquire(stranger, id), "copied remote cannot restore a parked body");
            owner.moveTo(position.x + 33, position.y, position.z, 0, 0);
            denied(helper, () -> controls.acquire(owner, id), "out-of-range player cannot restore a parked body");
            owner.moveTo(position.x, position.y, position.z - 2, 0, 0);
            owner.spectator = true;
            denied(helper, () -> controls.acquire(owner, id), "spectator cannot restore a parked body");
            owner.spectator = false;
            helper.assertTrue(manager.activeCount() == 0, "failed acquires create no live bodies");
            owner.getInventory().setItem(0, ItemStack.EMPTY);
            owner.getInventory().offhand.set(0, remote);
            var restored = controls.acquire(owner, id);
            helper.assertTrue(restored.actor != actor && restored.actor.getUUID().equals(id) && restored.actor.position().equals(actor.position()),
                    "offhand remote restores one new body at the saved position with the same identity");
            helper.assertTrue(restored.actor.getInventory().getItem(0).getCount() == 7 && !restored.actor.hasControlInput()
                    && manager.activeCount() == 1 && controls.isCurrent(owner, restored.token), "resume restores inventory without stale control");
            manager.deactivate(id);
            grace.set(originalGrace);
            helper.succeed();
        });
    }

    private static void denied(GameTestHelper helper, Runnable action, String message) {
        boolean rejected = false;
        try { action.run(); }
        catch (IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected, message);
    }

    private static final class Principal extends ServerPlayer {
        boolean spectator;

        Principal(ServerLevel level) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "ParkingQA"), ClientInformation.createDefault());
        }

        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
        @Override public boolean isSpectator() { return spectator; }
    }
}

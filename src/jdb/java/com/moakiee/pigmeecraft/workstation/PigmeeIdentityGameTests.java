package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_identity")
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeIdentityGameTests {
    private static java.util.function.Consumer<PigmeeServerPlayer> joinHook;
    private static Runnable modeHook;
    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (joinHook != null && event.getEntity() instanceof PigmeeServerPlayer actor) joinHook.accept(actor);
    }
    @SubscribeEvent public static void mode(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangeGameModeEvent event) {
        if (modeHook != null && event.getEntity() instanceof PigmeeServerPlayer) modeHook.run();
    }
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void newFumoAtOriginDoesNotQuarantineExistingActor(GameTestHelper h) {
        var level = h.getLevel(); var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        int before = manager.ids().size();
        var owner = new Principal(level); var pos = new BlockPos(22000, 96, 22000);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) level.setBlockAndUpdate(pos.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
        var state = PigmeeFumos.PIGMEE_FUMO.get().defaultBlockState(); level.setBlockAndUpdate(pos, state);
        var original = (FumoBlockEntity) level.getBlockEntity(pos);
        original.setCustomName(Component.literal("Original")); original.toggleSpinning();
        var saved = original.saveWithFullMetadata(level.registryAccess());
        owner.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() - 1.5, 0, 0);
        var actor = PigmeeFumoActivation.activate(owner, pos); var id = actor.getUUID();
        actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7)); manager.deactivate(id);
        level.setBlockAndUpdate(pos, state); var replacement = (FumoBlockEntity) level.getBlockEntity(pos);
        replacement.setCustomName(Component.literal("Replacement")); replacement.toggleSpinning();
        h.assertTrue(saved.hasUUID(FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID) && !replacement.workstationSourceId().equals(saved.getUUID(FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID)), "new placement has a different durable source UUID");
        var copy = new FumoBlockEntity(pos, state); copy.loadWithComponents(saved, level.registryAccess());
        h.assertTrue(copy.workstationSourceId().equals(saved.getUUID(FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID)) && copy.isSpinning(), "source identity and rotation survive native block entity round trip");
        var restored = manager.activate(id);
        h.assertTrue(restored.getUUID().equals(id) && restored.getInventory().getItem(0).getCount() == 7, "newly placed Fumo does not block original actor inventory and identity");
        h.assertTrue(replacement == level.getBlockEntity(pos) && replacement.getCustomName().getString().equals("Replacement") && replacement.isSpinning(), "actor restoration preserves new Fumo contents");
        h.assertTrue(manager.ids().size() == before + 1, "origin replacement creates no additional actor");
        manager.deactivate(id); level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()); level.setBlockAndUpdate(pos, state);
        level.getBlockEntity(pos).loadWithComponents(saved, level.registryAccess());
        boolean denied = false; try { manager.activate(id); } catch (IllegalStateException expected) { denied = true; }
        h.assertTrue(denied && manager.status(id).contains("QUARANTINED") && manager.active(id) == null, "restored original source still quarantines duplicate activation");
        h.assertTrue(level.getBlockState(pos).equals(state) && manager.store.records.get(id).playerData.getList("Inventory", 10).getCompound(0).getInt("count") == 7, "duplicate-source refusal preserves source and saved inventory");
        var snapshot = manager.store.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
        var originRow = snapshot.getList("Actors", 10).stream().map(row -> (net.minecraft.nbt.CompoundTag) row).filter(row -> row.getUUID("Id").equals(id)).findFirst().orElseThrow();
        originRow.getCompound("Origin").getCompound("BlockEntity").putString(FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID, "corrupt");
        var corrupt = PigmeeActorStore.FACTORY.deserializer().apply(snapshot, level.registryAccess());
        h.assertTrue(!corrupt.writable() && corrupt.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()).equals(snapshot), "malformed saved source identity is preserved without restoring inventory");
        var malformedTag = saved.copy(); malformedTag.putString(FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID, "corrupt");
        copy.loadWithComponents(malformedTag, level.registryAccess());
        denied(h, copy::workstationSourceId, "malformed Fumo source cannot acquire a new identity");
        h.assertTrue(copy.saveWithFullMetadata(level.registryAccess()).getString(FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID).equals("corrupt"), "malformed block entity source tag remains preserved");
        var record = manager.store.records.get(id); record.origin.getCompound("BlockEntity").remove(FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID); record.state = PigmeeActorStore.State.DORMANT;
        denied(h, () -> manager.activate(id), "legacy source without a fingerprint remains protected against duplication");
        System.out.println("PIGMEE_ORIGIN_IDENTITY_PASS: new placement preserved, original actor restored once, exact restored source quarantined");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void ownerAndActiveCapacityReleaseWithoutLosingDeathHistory(GameTestHelper h) {
        var level = h.getLevel(); var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        UUID owner = UUID.randomUUID(), other = UUID.randomUUID(); var pos = new Vec3(23000.5, 96, 23000.5);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) level.setBlockAndUpdate(BlockPos.containing(pos).offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
        try (var limits = new Limits(2, 3)) {
            var first = manager.create(owner, level, pos, 0); var second = manager.create(owner, level, pos.add(1, 0, 0), 0);
            int before = manager.ids().size(); denied(h, () -> manager.create(owner, level, pos, 0), "owner quota applies before allocating a record");
            h.assertTrue(manager.ids().size() == before, "owner refusal adds no identity");
            var otherFirst = manager.create(other, level, pos.add(2, 0, 0), 0);
            denied(h, () -> manager.create(other, level, pos, 0), "global active quota protects admission");
            h.assertTrue(manager.activate(first.getUUID()) == first, "repeat activation succeeds at full capacity without a new body");
            manager.deactivate(second.getUUID());
            var otherSecond = manager.create(other, level, pos.add(3, 0, 0), 0);
            denied(h, () -> manager.activate(second.getUUID()), "dormant restore honors active quota");
            h.assertTrue(manager.status(second.getUUID()).contains("DORMANT"), "capacity refusal preserves restorable identity");
            h.assertTrue(first.hurt(level.damageSources().genericKill(), 1000), "native death frees first body"); manager.deactivate(first.getUUID());
            for (int i = 0; i < 10; i++) {
                var replacement = manager.create(owner, level, pos, 0);
                h.assertTrue(replacement.hurt(level.damageSources().genericKill(), 1000), "replacement dies natively"); manager.deactivate(replacement.getUUID());
                h.assertTrue(manager.status(replacement.getUUID()).contains("DEAD") && manager.death(replacement.getUUID()) != null, "dead history retained while owner quota becomes reusable");
            }
            var saved = manager.store.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
            h.assertTrue(saved.getInt("Schema") == PigmeeActorStore.SCHEMA && saved.getList("Actors", 10).size() > 8, "more than eight identities use expanded schema");
            var loaded = PigmeeActorStore.FACTORY.deserializer().apply(saved, level.registryAccess());
            h.assertTrue(loaded.writable() && loaded.records.size() == manager.ids().size() && loaded.records.values().stream().filter(r -> r.state == PigmeeActorStore.State.DEAD).count() >= 11, "expanded save preserves all death records");
            var oversized = saved.copy(); var rows = new net.minecraft.nbt.ListTag();
            for (int i = 0; i <= PigmeeActorStore.MAX_RECORDS; i++) rows.add(new net.minecraft.nbt.CompoundTag());
            oversized.put("Actors", rows); var rejected = PigmeeActorStore.FACTORY.deserializer().apply(oversized, level.registryAccess());
            h.assertTrue(!rejected.writable() && rejected.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()).equals(oversized), "oversized store is preserved intact");
            manager.deactivate(otherFirst.getUUID()); manager.deactivate(otherSecond.getUUID());
            var restored = manager.activate(second.getUUID()); h.assertTrue(restored.getUUID().equals(second.getUUID()), "released global slot restores dormant UUID once"); manager.deactivate(restored.getUUID());
            System.out.println("PIGMEE_CAPACITY_PASS: per-owner and global limits, dormant admission, repeat activation, eleven deaths, expanded snapshots and oversized-store preservation");
            h.succeed();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeJoinReentryCannotOverbookCapacity(GameTestHelper h) {
        var level = h.getLevel(); var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        var owner = UUID.randomUUID(); var pos = new Vec3(24000.5, 96, 24000.5); int before = manager.ids().size();
        try (var limits = new Limits(2, 1)) {
            joinHook = joining -> {
                denied(h, () -> manager.activate(joining.getUUID()), "same identity cannot reenter admission");
                denied(h, () -> manager.create(owner, level, pos, 0), "pending native admission reserves active slot");
            };
            PigmeeServerPlayer actor;
            try { actor = manager.create(owner, level, pos, 0); } finally { joinHook = null; }
            h.assertTrue(manager.activeCount() == 1 && manager.ids().size() == before + 1, "one reserved admission produces exactly one body and record");
            manager.deactivate(actor.getUUID()); h.succeed();
        } finally { joinHook = null; }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeModeHookCannotOverbookOwnerQuota(GameTestHelper h) {
        var level = h.getLevel(); var manager = PigmeeWorkstationRuntime.manager(level.getServer()); var owner = UUID.randomUUID();
        int before = manager.ids().size(); var calls = new int[1]; var pos = new Vec3(25000.5, 96, 25000.5);
        try (var limits = new Limits(1, 4)) {
            modeHook = () -> { calls[0]++; denied(h, () -> manager.create(owner, level, pos, 0), "native preparation reserves owner identity quota"); };
            PigmeeActorStore.Record record;
            try { record = manager.prepare(owner, level, pos, 0, PigmeeVariant.CREATIVE); } finally { modeHook = null; }
            h.assertTrue(calls[0] > 0 && manager.ids().size() == before + 1, "game mode callback produces one prepared record");
            var actor = manager.activate(record.id); h.assertTrue(actor.isCreative() && !actor.hasPermissions(1), "prepared record admits once after reservation release"); manager.deactivate(record.id); h.succeed();
        } finally { modeHook = null; }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void invalidCreationPoseAllocatesNoIdentity(GameTestHelper h) {
        var level = h.getLevel(); var manager = PigmeeWorkstationRuntime.manager(level.getServer()); var owner = UUID.randomUUID(); int before = manager.ids().size();
        for (var pos : new Vec3[] {new Vec3(Double.NaN, 96, 0), new Vec3(0, Double.POSITIVE_INFINITY, 0), new Vec3(0, 96, Double.NEGATIVE_INFINITY), new Vec3(30_000_001, 96, 0), new Vec3(0, 20_000_001, 0), new Vec3(0, 96, -30_000_001)}) {
            boolean refused = false; try { manager.create(owner, level, pos, 0); } catch (IllegalArgumentException expected) { refused = true; }
            h.assertTrue(refused, "non-finite or outside native bounds refused before player construction");
        }
        boolean refused = false; try { manager.create(owner, level, Vec3.ZERO, Float.NaN); } catch (IllegalArgumentException expected) { refused = true; }
        h.assertTrue(refused && manager.ids().size() == before, "invalid yaw and positions allocate no identity"); h.succeed();
    }

    private static void denied(GameTestHelper h, Runnable work, String reason) { boolean refused = false; try { work.run(); } catch (IllegalStateException expected) { refused = true; } h.assertTrue(refused, reason); }
    private static final class Limits implements AutoCloseable {
        private final ModConfigSpec.IntValue owned = com.moakiee.pigmeecraft.config.PigmeeCommonConfig.SPEC.getValues().get("workstation.maxOwnedActors");
        private final ModConfigSpec.IntValue active = com.moakiee.pigmeecraft.config.PigmeeCommonConfig.SPEC.getValues().get("workstation.maxActiveActors");
        private final int oldOwned = owned.get(), oldActive = active.get();
        Limits(int owned, int active) { this.owned.set(owned); this.active.set(active); }
        @Override public void close() { owned.set(oldOwned); active.set(oldActive); }
    }
    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level) { super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "IdentityQA"), ClientInformation.createDefault()); }
        @Override protected int getPermissionLevel() { return 2; }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}

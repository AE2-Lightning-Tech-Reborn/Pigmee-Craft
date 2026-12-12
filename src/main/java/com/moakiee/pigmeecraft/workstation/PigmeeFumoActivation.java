package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.block.FumoBlock;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Converts one placed source into one identity, committing controller cost after native admission. */
public final class PigmeeFumoActivation {
    private enum Entry { ADMIN, CREATIVE, CONTROLLER }
    private record Source(net.minecraft.server.level.ServerLevel level, BlockPos pos) { }
    private static final java.util.Set<Source> CONVERTING = new java.util.HashSet<>();
    private PigmeeFumoActivation() { }

    public static PigmeeServerPlayer activate(ServerPlayer owner, BlockPos pos) {
        return activate(owner, pos, Entry.ADMIN, null);
    }

    public static PigmeeServerPlayer activateCreative(ServerPlayer owner, BlockPos pos) {
        return activate(owner, pos, Entry.CREATIVE, null);
    }

    public static PigmeeServerPlayer activateWithController(ServerPlayer owner, BlockPos pos,
            net.minecraft.world.InteractionHand hand) {
        return activate(owner, pos, Entry.CONTROLLER, java.util.Objects.requireNonNull(hand));
    }

    public static boolean isController(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(com.moakiee.pigmeecraft.registry.PigmeeItems.PIGMEE_CORE.get())) return true;
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return "ae2lt".equals(id.getNamespace()) && "overloaded_controller".equals(id.getPath());
    }

    private static PigmeeServerPlayer activate(ServerPlayer owner, BlockPos pos, Entry entry,
            net.minecraft.world.InteractionHand hand) {
        var level = owner.serverLevel();
        if (!PigmeeWorkstationRuntime.enabled() || !owner.server.isSameThread()
                || owner.isFakePlayer() || !owner.isAlive() || owner.isRemoved() || owner.isSpectator()
                || entry == Entry.ADMIN && !owner.hasPermissions(2)
                || entry == Entry.CREATIVE && !owner.isCreative()) {
            throw new IllegalStateException("Workstation activation requires an authorized real player");
        }
        var sourceKey = new Source(level, pos.immutable());
        if (!CONVERTING.add(sourceKey)) throw new IllegalStateException("This Pigmee source is already being activated");
        try { return convert(owner, pos, entry, hand); }
        finally { CONVERTING.remove(sourceKey); }
    }

    private static PigmeeServerPlayer convert(ServerPlayer owner, BlockPos pos, Entry entry,
            net.minecraft.world.InteractionHand hand) {
        var level = owner.serverLevel();
        boolean creative = owner.isCreative();
        var controller = hand == null ? net.minecraft.world.item.ItemStack.EMPTY : owner.getItemInHand(hand);
        var controllerSnapshot = controller.copy();
        if (entry == Entry.CONTROLLER && !isController(controller)) throw new IllegalStateException("A held workstation controller is required");
        if (!level.hasChunkAt(pos) || !level.mayInteract(owner, pos) || !owner.canInteractWithBlock(pos, 0)) {
            throw new PigmeeWorkstationFailure("access", "Activation target is unloaded, protected or out of reach");
        }
        var source = level.getBlockState(pos);
        PigmeeVariant variant = PigmeeVariant.fromBlock(source);
        if (variant == null) throw new IllegalArgumentException("Target is not one of the three workstation Pigmees");
        var feet = Vec3.atBottomCenterOf(pos.above());
        if (pos.getY() + 3 >= level.getMaxBuildHeight() || !level.getWorldBorder().isWithinBounds(pos)
                || !level.noCollision(new AABB(feet.x - .3, feet.y, feet.z - .3, feet.x + .3, feet.y + 1.8, feet.z + .3))) {
            throw new PigmeeWorkstationFailure("space", "No safe player-sized activation space above Fumo");
        }
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, source, owner)).isCanceled()) {
            throw new PigmeeWorkstationFailure("protected", "Activation denied by block protection event");
        }
        verifyOwner(owner, level, pos, entry, hand, controller, controllerSnapshot, creative);
        // Event handlers can change the source. Never overwrite that change.
        if (!level.getBlockState(pos).equals(source)) throw new IllegalStateException("Activation source changed");
        var be = level.getBlockEntity(pos);
        if (!(be instanceof com.moakiee.pigmeecraft.blockentity.FumoBlockEntity fumo)) throw new IllegalStateException("Activation source block entity unavailable");
        fumo.workstationSourceId();
        CompoundTag sourceData = be.saveWithFullMetadata(level.registryAccess());
        var manager = PigmeeWorkstationRuntime.manager(owner.server);
        Direction facing = source.getValue(FumoBlock.FACING);
        var record = manager.prepare(owner.getUUID(), level, feet, facing.toYRot(), variant);
        CompoundTag origin = new CompoundTag();
        origin.putString("Dimension", level.dimension().location().toString());
        origin.putLong("Pos", pos.asLong());
        origin.putString("Block", variant.blockId().toString());
        origin.put("BlockEntity", sourceData.copy());
        if (entry == Entry.CONTROLLER) {
            origin.put("Controller", controllerSnapshot.copyWithCount(1).save(level.registryAccess()));
            origin.putInt("ControllerCost", creative ? 0 : 1);
            origin.putBoolean("ControllerCommitted", false);
            origin.putBoolean("ControllerRolledBack", false);
        }
        record.origin = origin;
        if (sourceData.contains("CustomName", net.minecraft.nbt.Tag.TAG_STRING)) {
            record.playerData.putString("CustomName", sourceData.getString("CustomName"));
        }
        var replacement = source.getFluidState().createLegacyBlock();
        boolean removed = false;
        try {
            verifyOwner(owner, level, pos, entry, hand, controller, controllerSnapshot, creative);
            if (!level.getBlockState(pos).equals(source) || level.getBlockEntity(pos) != be
                    || !fumo.workstationSourceId().equals(sourceData.getUUID(FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID))) {
                throw new IllegalStateException("Activation source changed during preparation");
            }
            // Preserve changes made to this same source by the native player-preparation hooks.
            sourceData = be.saveWithFullMetadata(level.registryAccess());
            origin.put("BlockEntity", sourceData.copy());
            if (sourceData.contains("CustomName", net.minecraft.nbt.Tag.TAG_STRING)) record.playerData.putString("CustomName", sourceData.getString("CustomName"));
            else record.playerData.remove("CustomName");
            // No drops: the placed Fumo is converted into the one runtime identity.
            removed = level.setBlock(pos, replacement, Block.UPDATE_ALL);
            if (!removed) throw new IllegalStateException("Source removal rejected");
            var actor = entry == Entry.CONTROLLER ? manager.activateControllerConversion(record.id) : manager.activate(record.id);
            verifyOwner(owner, level, pos, entry, hand, controller, controllerSnapshot, creative);
            if (manager.active(record.id) != actor || actor.isRemoved() || !actor.isAlive() || actor.deactivationRequested()) {
                throw new IllegalStateException("Pigmee became unavailable during activation");
            }
            if (entry == Entry.CONTROLLER) {
                // All native callbacks have returned. shrink() invokes no further world callbacks.
                if (!creative) controller.shrink(1);
                origin.putBoolean("ControllerCommitted", true);
                owner.getInventory().setChanged();
                manager.store.setDirty();
            }
            return actor;
        } catch (RuntimeException failed) {
            if (manager.active(record.id) != null) manager.deactivate(record.id);
            if (record.state != PigmeeActorStore.State.DEAD && manager.active(record.id) == null) record.state = PigmeeActorStore.State.QUARANTINED;
            record.diagnostic = "Activation did not complete: " + failed.getMessage();
            manager.store.setDirty();
            if (removed && record.state != PigmeeActorStore.State.DEAD
                    && level.getBlockState(pos).equals(replacement) && manager.active(record.id) == null) {
                level.setBlock(pos, source, Block.UPDATE_ALL);
                var restored = level.getBlockEntity(pos);
                if (restored != null) restored.loadWithComponents(sourceData, level.registryAccess());
            }
            if (entry == Entry.CONTROLLER && record.state == PigmeeActorStore.State.QUARANTINED
                    && manager.active(record.id) == null && level.getBlockState(pos).equals(source)
                    && sameSource(level.getBlockEntity(pos), sourceData)) {
                origin.putBoolean("ControllerRolledBack", true);
                manager.store.setDirty();
            }
            throw failed;
        }
    }

    private static boolean sameSource(net.minecraft.world.level.block.entity.BlockEntity source, CompoundTag snapshot) {
        try {
            return source instanceof FumoBlockEntity fumo && snapshot.hasUUID(FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID)
                    && fumo.workstationSourceId().equals(snapshot.getUUID(FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID));
        } catch (IllegalStateException malformed) { return false; }
    }

    private static void verifyOwner(ServerPlayer owner, net.minecraft.server.level.ServerLevel level, BlockPos pos,
            Entry entry, net.minecraft.world.InteractionHand hand, net.minecraft.world.item.ItemStack controller,
            net.minecraft.world.item.ItemStack snapshot, boolean creative) {
        if (!owner.isAlive() || owner.isRemoved() || owner.isSpectator() || owner.serverLevel() != level
                || !owner.server.isRunning() || entry == Entry.ADMIN && !owner.hasPermissions(2)
                || entry == Entry.CREATIVE && !owner.isCreative()
                || entry == Entry.CONTROLLER && (owner.isCreative() != creative || owner.getItemInHand(hand) != controller
                    || !isController(controller) || !net.minecraft.world.item.ItemStack.isSameItemSameComponents(controller, snapshot))
                || !owner.canInteractWithBlock(pos, 0) || !level.mayInteract(owner, pos)) {
            throw new IllegalStateException("Activation authorization or held controller changed during native callbacks");
        }
    }
}

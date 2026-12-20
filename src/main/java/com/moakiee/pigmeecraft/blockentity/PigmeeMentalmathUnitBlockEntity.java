package com.moakiee.pigmeecraft.blockentity;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.orientation.BlockOrientation;
import appeng.api.util.AECableType;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.hooks.ticking.TickHandler;
import appeng.me.helpers.MachineSource;
import com.moakiee.ae2lt.crafting.timewheel.TimeWheelCraftingCpuPool;
import com.moakiee.ae2lt.crafting.timewheel.TimeWheelCraftingCpuPoolHost;
import com.moakiee.ae2lt.crafting.timewheel.TimeWheelCraftingCpuPoolProvider;
import com.moakiee.ae2lt.logic.tianshu.CpuInternalCoreProfile;
import com.moakiee.pigmeecraft.integration.ae2.Ae2BlockEntities;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Thunderbolt-backed CPU host for the Pigmee mental arithmetic unit. AE2 indexes machine owners by
 * exact class, so a CraftingBlockEntity subclass cannot participate in its base-class CPU scan.
 */
public class PigmeeMentalmathUnitBlockEntity extends AENetworkedBlockEntity
        implements TimeWheelCraftingCpuPoolHost {
    public static final long STORAGE_BYTES = 256L;
    public static final int PARALLELISM = 1;
    private static final String TAG_CPU_POOL = "CpuPool";

    private final IActionSource actionSource = new MachineSource(getMainNode()::getNode);
    protected final TimeWheelCraftingCpuPool cpuPool;
    private long lastCpuDirtyTick = Long.MIN_VALUE;

    public PigmeeMentalmathUnitBlockEntity(BlockPos pos, BlockState state) {
        this(Ae2BlockEntities.PIGMEE_MENTALMATH_UNIT.get(), pos, state, null);
    }

    protected PigmeeMentalmathUnitBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
            CpuInternalCoreProfile profile) {
        super(type, pos, state);
        cpuPool = profile == null
                ? new TimeWheelCraftingCpuPool(this, STORAGE_BYTES, PARALLELISM, 1L, false)
                : new TimeWheelCraftingCpuPool(this, profile.storageBytes(), profile.coProcessors(),
                        profile.maxCopiesPerTick(), profile.unboundedBatch());
    }

    @Override
    protected IManagedGridNode createMainNode() {
        return super.createMainNode()
                .setTagName("pigmee_mentalmath_unit")
                .setVisualRepresentation(getBlockState().getBlock())
                .setIdlePowerUsage(1.0D)
                .setFlags(GridFlags.REQUIRE_CHANNEL)
                .addService(
                        com.moakiee.thunderbolt.api.crafting.cpu.ExtendedCraftingCpuClusterProvider.class,
                        this)
                .addService(TimeWheelCraftingCpuPoolProvider.class, this);
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return AECableType.DENSE_SMART;
    }

    @Override
    public Set<Direction> getGridConnectableSides(BlockOrientation orientation) {
        return EnumSet.allOf(Direction.class);
    }

    @Override
    public TimeWheelCraftingCpuPool getTimeWheelCraftingCpuPool() {
        return cpuPool;
    }

    protected final boolean hasCreativePigmee() {
        return !isRemoved() && getLevel() instanceof ServerLevel level
                && level.getBlockState(getBlockPos().above()).is(PigmeeFumos.CREATIVE_PIGMEE_FUMO.get());
    }

    // Optional LT hook. The multidimensional unit already runs at these limits.
    public CpuInternalCoreProfile temporaryCpuProfile() {
        return getBlockState().is(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get()) && hasCreativePigmee()
                ? BigPigmeeMentalmathUnitBlockEntity.BIG_PROFILE : null;
    }

    @Override
    public IActionSource getActionSource() {
        return actionSource;
    }

    @Override
    public IGrid getGrid() {
        return getMainNode().getGrid();
    }

    @Override
    public boolean isCpuActive() {
        return getMainNode().isActive() && getMainNode().getGrid() != null;
    }

    @Override
    public void markCpuDirty() {
        long now = TickHandler.instance().getCurrentTick();
        if (lastCpuDirtyTick != now) {
            lastCpuDirtyTick = now;
            saveChanges();
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        super.saveAdditional(output);
        var registries = level != null ? level.registryAccess() : net.minecraft.core.RegistryAccess.EMPTY;
        saveJobs(com.moakiee.pigmeecraft.util.PigmeeValueIo.writableTag(output), registries);
    }

    protected void saveJobs(CompoundTag tag, HolderLookup.Provider registries) {
        tag.remove(TAG_CPU_POOL);
        if (cpuPool.hasPersistentState()) {
            var poolTag = new CompoundTag();
            cpuPool.writeToNBT(poolTag, registries);
            if (!poolTag.isEmpty()) tag.put(TAG_CPU_POOL, poolTag);
        }
    }

    @Override
    public void loadTag(net.minecraft.world.level.storage.ValueInput input) {
        super.loadTag(input);
        loadJobs(com.moakiee.pigmeecraft.util.PigmeeValueIo.readableTag(input), input.lookup());
    }

    protected void loadJobs(CompoundTag tag, HolderLookup.Provider registries) {
        cpuPool.readFromNBT(tag.getCompoundOrEmpty(TAG_CPU_POOL), registries);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        cpuPool.resolvePendingLoad();
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        releaseOnRemoval(level, pos, drops);
    }

    protected void releaseOnRemoval(Level level, BlockPos pos, List<ItemStack> drops) {
        cpuPool.addRemovalDrops(level, pos, drops);
    }

    @Override
    public void clearContent() {
        super.clearContent();
        cpuPool.clearRemovedContent();
    }

    @Override
    protected net.minecraft.world.item.Item getItemFromBlockEntity() {
        return getBlockState().getBlock().asItem();
    }
}

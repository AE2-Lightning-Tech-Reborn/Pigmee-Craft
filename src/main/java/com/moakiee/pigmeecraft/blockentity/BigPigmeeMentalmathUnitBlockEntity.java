package com.moakiee.pigmeecraft.blockentity;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.util.SettingsFrom;
import com.google.common.collect.ImmutableSet;
import com.moakiee.ae2lt.crafting.big.BigCraftingMenus;
import com.moakiee.ae2lt.crafting.big.BigCraftingService;
import com.moakiee.ae2lt.logic.tianshu.CpuInternalCoreCalculator;
import com.moakiee.ae2lt.logic.tianshu.CpuInternalCoreProfile;
import com.moakiee.ae2lt.logic.tianshu.CpuMainCoreTier;
import com.moakiee.ae2lt.logic.tianshu.TianshuCraftingCpuHost;
import com.moakiee.ae2lt.logic.tianshu.TianshuFunctionProfile;
import com.moakiee.ae2lt.logic.tianshu.loop.ClosedLoopPatternRepository;
import com.moakiee.ae2lt.logic.tianshu.maintenance.TianshuInventoryMaintenanceHost;
import com.moakiee.ae2lt.logic.tianshu.maintenance.TianshuInventoryMaintenanceService;
import com.moakiee.pigmeecraft.integration.ae2.Ae2BlockEntities;
import com.moakiee.thunderbolt.api.crafting.CraftingAlgorithmProvider;
import com.moakiee.thunderbolt.core.crafting.planner.ThunderboltV2PlanningEngine;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Multidimensional single-block CPU. Only registered with standalone exact CPU support. */
public final class BigPigmeeMentalmathUnitBlockEntity extends PigmeeMentalmathUnitBlockEntity
        implements CraftingAlgorithmProvider, TianshuCraftingCpuHost, TianshuInventoryMaintenanceHost,
        ICraftingProvider, ICraftingRequester {
    static final CpuInternalCoreProfile BIG_PROFILE =
            CpuInternalCoreCalculator.calculate(CpuMainCoreTier.MULTIDIMENSIONAL, 0, 0);
    private static final String TAG_EXACT = "BigCrafting";
    private static final String TAG_RETURN = "PigmeeCpuReturn";
    private final BigCraftingService exact;
    private final BigMentalmathFunctions functions = new BigMentalmathFunctions(this);
    private UUID returnId;

    public BigPigmeeMentalmathUnitBlockEntity(BlockPos pos, BlockState state) {
        super(Ae2BlockEntities.BIG_PIGMEE_MENTALMATH_UNIT.get(), pos, state, BIG_PROFILE);
        exact = Objects.requireNonNull(BigCraftingMenus.service(cpuPool));
    }

    // This hook is optional so the main source set still compiles against pre-BI LT releases.
    public CpuInternalCoreProfile standaloneExactProfile() { return BIG_PROFILE; }

    public boolean isInstantCraftingEnabled() { return hasCreativePigmee(); }

    @Override
    protected IManagedGridNode createMainNode() {
        return super.createMainNode()
                .setTagName("big_pigmee_mentalmath_unit")
                .setIdlePowerUsage(BIG_PROFILE.mainCore().idlePowerUsage())
                .addService(CraftingAlgorithmProvider.class, this)
                .addService(ICraftingProvider.class, this)
                .addService(ICraftingRequester.class, this);
    }

    @Override public Identifier getProvidedAlgorithm() { return ThunderboltV2PlanningEngine.ID; }
    @Override public Identifier getSelectedAlgorithm() { return getProvidedAlgorithm(); }
    @Override public int getPriority() { return 0; }

    public void serverTick() {
        functions.tick();
        exact.tick();
    }

    @Override public UUID getTianshuId() { return functions.id; }
    @Override public boolean isFormed() { return !isRemoved(); }
    @Override public TianshuFunctionProfile getFunctionProfile() {
        return BigMentalmathFunctions.PROFILE;
    }
    @Override public IGridNode getActionableNode() { return getMainNode().getNode(); }
    @Override public void maintenanceStateChanged() { markCpuDirty(); }
    public TianshuInventoryMaintenanceService getInventoryMaintenance() {
        return functions.maintenance;
    }
    public ClosedLoopPatternRepository getClosedLoopPatternRepository() {
        return functions.patterns;
    }
    public void closedLoopPatternsChanged() {
        functions.patternsChanged();
    }
    public KeyCounter reusableSeedSnapshot() {
        return functions.seedSnapshot();
    }
    @Override public long insertReusableSeed(AEKey key, long amount, Actionable mode) {
        return functions.move(key, amount, mode, true);
    }
    @Override public long extractReusableSeed(AEKey key, long amount, Actionable mode) {
        return functions.move(key, amount, mode, false);
    }
    @Override public KeyCounter extractReusableSeedVariants(
            AEKey planned, long amount, Predicate<AEKey> accepts, Actionable mode) {
        return functions.extractVariants(planned, amount, accepts, mode);
    }
    @Override public List<IPatternDetails> getAvailablePatterns() {
        return functions.availablePatterns();
    }
    // Closed loops expand to the actual member providers during planning.
    @Override public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) { return false; }
    @Override public boolean isBusy() { return !isCpuActive(); }
    @Override public ImmutableSet<ICraftingLink> getRequestedJobs() {
        return functions.maintenance.getRequestedJobs();
    }
    @Override public long insertCraftedItems(ICraftingLink link, AEKey key, long amount, Actionable mode) {
        return functions.maintenance.insertCraftedItems(link, key, amount, mode);
    }
    @Override public void jobStateChange(ICraftingLink link) {
        functions.maintenance.jobStateChange(link);
    }
    @Override public void setRemoved() {
        functions.maintenance.shutdownCalculations();
        super.setRemoved();
    }
    @Override public void onChunkUnloaded() {
        functions.maintenance.shutdownCalculations();
        super.onChunkUnloaded();
    }

    @Override
    protected void saveJobs(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveJobs(tag, registries);
        functions.write(tag, registries);
        tag.remove(TAG_EXACT);
        if (exact.busy()) tag.put(TAG_EXACT, exact.save(registries));
    }

    @Override
    protected void loadJobs(CompoundTag tag, HolderLookup.Provider registries) {
        functions.read(tag, registries);
        exact.load(tag.getCompoundOrEmpty(TAG_EXACT), registries);
        super.loadJobs(tag, registries);
    }

    @Override
    protected void releaseOnRemoval(Level level, BlockPos pos, List<ItemStack> drops) {
        if (level instanceof ServerLevel server) {
            // A huge escrow cannot be expanded into item entities or sent as item NBT.
            functions.maintenance.shutdownCalculations();
            exact.cancel();
            cpuPool.tryReleaseContents();
            if (hasStoredState()) {
                var pending = new CompoundTag();
                saveJobs(pending, server.registryAccess());
                PigmeeCpuReturns.get(server).store(returnId(), pending);
            }
        }
    }

    private boolean hasStoredState() {
        return cpuPool.hasPersistentState() || exact.busy() || functions.hasContents();
    }

    private UUID returnId() {
        if (returnId == null) returnId = UUID.randomUUID();
        return returnId;
    }

    @Override
    public void exportSettings(SettingsFrom from, DataComponentMap.Builder builder, Player player) {
        super.exportSettings(from, builder, player);
        if (from == SettingsFrom.DISMANTLE_ITEM && (hasStoredState() || returnId != null)) {
            var tag = new CompoundTag();
            tag.store(TAG_RETURN, net.minecraft.core.UUIDUtil.CODEC, returnId());
            builder.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    @Override
    public void importSettings(SettingsFrom from, DataComponentMap components, Player player) {
        super.importSettings(from, components, player);
        if (from != SettingsFrom.DISMANTLE_ITEM || hasStoredState()
                || !(level instanceof ServerLevel server)) return;
        var tag = components.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        var id = tag.read(TAG_RETURN, net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        if (id == null) return;
        var pending = PigmeeCpuReturns.get(server).take(id);
        if (pending != null) {
            loadJobs(pending, server.registryAccess());
            cpuPool.resolvePendingLoad();
            saveChanges();
        }
    }

    @Override
    public void clearContent() {
        super.clearContent();
        if (level != null) loadJobs(new CompoundTag(), level.registryAccess());
    }
}

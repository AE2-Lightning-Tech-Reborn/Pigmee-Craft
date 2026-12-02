package com.moakiee.pigmeecraft.blockentity;

import appeng.capabilities.Capabilities;
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.config.Settings;
import appeng.api.config.SortDir;
import appeng.api.config.SortOrder;
import appeng.api.config.ViewItems;
import appeng.capabilities.Capabilities;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.MEStorage;
import appeng.api.util.IConfigManager;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.parts.reporting.CraftingTerminalPart;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;
import appeng.util.ConfigManager;
import com.moakiee.pigmeecraft.block.PigmeeSynthesisStationBlock;
import com.moakiee.pigmeecraft.integration.ae2.Ae2BlockEntities;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.menu.PigmeeSynthesisStationMenu;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

/**
 * Terminal host for {@link PigmeeSynthesisStationBlock}.
 *
 * <p>External-storage strategies from all six neighbours are combined. In
 * particular, a neighbour exposing {@link Capabilities#ME_STORAGE} is
 * skipped entirely; this keeps the station from becoming a disguised terminal
 * merely by placing it next to an interface.</p>
 */
public final class PigmeeSynthesisStationBlockEntity extends AEBaseBlockEntity
        implements ITerminalHost, InternalInventoryHost, IEnergySource {
    public static final ResourceLocation INV_CRAFTING =
            CraftingTerminalPart.INV_CRAFTING;

    private static final String TAG_CRAFTING = "CraftingInventory";
    private final AppEngInternalInventory craftingInventory =
            new AppEngInternalInventory(this, 9);
    private final IConfigManager configManager = createConfigManager();

    private final StationAdjacentStorage terminalStorage = new StationAdjacentStorage(this, this::saveChanges);
    private LazyOptional<StationAdjacentStorage> storageCapability = LazyOptional.of(() -> terminalStorage);

    private IConfigManager createConfigManager() {
        var manager = new ConfigManager(this::saveChanges);
        manager.registerSetting(Settings.SORT_BY, SortOrder.NAME);
        manager.registerSetting(Settings.SORT_DIRECTION, SortDir.ASCENDING);
        manager.registerSetting(Settings.VIEW_MODE, ViewItems.ALL);
        return manager;
    }

    public PigmeeSynthesisStationBlockEntity(BlockPos pos, BlockState state) {
        super(Ae2BlockEntities.PIGMEE_SYNTHESIS_STATION.get(), pos, state);
    }

    @Override
    public MEStorage getInventory() {
        return terminalStorage;
    }

    public boolean isConnected() {
        return terminalStorage.isConnected();
    }

    /** Manual crafting and adjacent inventory access do not require AE power. */
    @Override
    public double extractAEPower(double amount, Actionable mode, PowerMultiplier multiplier) {
        return amount;
    }

    @Override
    public IConfigManager getConfigManager() {
        return configManager;
    }

    @Override
    public InternalInventory getSubInventory(ResourceLocation id) {
        return INV_CRAFTING.equals(id)
                ? craftingInventory
                : InternalInventory.empty();
    }

    @Override
    public void returnToMainMenu(Player player, ISubMenu subMenu) {
        if (level != null && !level.isClientSide()) {
            MenuOpener.open(
                    PigmeeSynthesisStationMenu.TYPE,
                    player,
                    MenuLocators.forBlockEntity(this));
        }
    }

    @Override
    public ItemStack getMainMenuIcon() {
        return Ae2Blocks.PIGMEE_SYNTHESIS_STATION.get().asItem().getDefaultInstance();
    }

    public void saveChangedInventory(AppEngInternalInventory inventory) {
        saveChanges();
    }

    @Override
    public void onChangeInventory(InternalInventory inventory, int slot) {
        saveChanges();
    }

    @Override
    public boolean isClientSide() {
        return level == null || level.isClientSide();
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability == Capabilities.STORAGE) {
            return storageCapability.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        storageCapability.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        storageCapability = LazyOptional.of(() -> terminalStorage);
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        for (ItemStack stack : craftingInventory) {
            if (!stack.isEmpty()) {
                drops.add(stack.copy());
            }
        }
    }

    @Override
    public void clearContent() {
        super.clearContent();
        craftingInventory.clear();
    }

    @Override
    public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        craftingInventory.writeToNBT(tag, TAG_CRAFTING);
        configManager.writeToNBT(tag);
    }

    @Override
    public void loadTag(CompoundTag tag) {
        super.loadTag(tag);
        craftingInventory.readFromNBT(tag, TAG_CRAFTING);
        configManager.readFromNBT(tag);
    }

    @Override
    public void setRemoved() {
        terminalStorage.invalidate();
        super.setRemoved();
    }

    @Override
    public void clearRemoved() {
        terminalStorage.invalidate();
        super.clearRemoved();
    }

}

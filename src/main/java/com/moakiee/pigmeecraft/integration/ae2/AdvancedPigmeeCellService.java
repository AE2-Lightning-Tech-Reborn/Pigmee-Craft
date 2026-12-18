package com.moakiee.pigmeecraft.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.ids.AEComponents;
import appeng.api.implementations.blockentities.IChestOrDrive;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridService;
import appeng.api.networking.IGridServiceProvider;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.blockentity.storage.MEChestBlockEntity;
import appeng.me.cells.BasicCellInventory;
import com.moakiee.pigmeecraft.item.AdvancedPigmeeStorageCellItem;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** AE2 owns registration, grid changes and unloads; only actual drive/chest cells are fed. */
public final class AdvancedPigmeeCellService implements IGridService, IGridServiceProvider {
    private static final String CLOCK = "pigmeecraft:advanced_cell_clock";
    private final IGrid grid;
    private final Map<IGridNode, TrackedHost> hosts = new IdentityHashMap<>();

    private record TrackedHost(IChestOrDrive host, FoodSnapshot[] slots) {
        TrackedHost(IChestOrDrive host) { this(host, new FoodSnapshot[host.getCellCount()]); }

        long foodIn(int slot, ItemStack cell) {
            var contents = cell.getOrDefault(AEComponents.STORAGE_CELL_INV, List.<GenericStack>of());
            var snapshot = slots[slot];
            if (snapshot == null || snapshot.contents() != contents) {
                slots[slot] = snapshot = FoodSnapshot.read(contents);
            }
            return snapshot.carrots();
        }
    }

    // BasicCellInventory.persist replaces this component list on inventory writes. A named
    // carrot counts too, so a lookup of just the plain carrot key would not be equivalent.
    private record FoodSnapshot(List<GenericStack> contents, long carrots) {
        static FoodSnapshot read(List<GenericStack> contents) {
            long carrots = 0;
            for (var stack : contents) {
                if (AdvancedPigmeeStorageCellItem.isFood(stack.what())) carrots += stack.amount();
            }
            return new FoodSnapshot(contents, carrots);
        }
    }

    public AdvancedPigmeeCellService(IGrid grid) {
        this.grid = grid;
    }

    @Override
    public void addNode(IGridNode node, @Nullable CompoundTag savedData) {
        if (node.getOwner() instanceof DriveBlockEntity drive) hosts.put(node, new TrackedHost(drive));
        else if (node.getOwner() instanceof MEChestBlockEntity chest) hosts.put(node, new TrackedHost(chest));
    }

    @Override
    public void removeNode(IGridNode node) {
        hosts.remove(node);
    }

    @Override
    public void onServerEndTick() {
        boolean contentsChanged = false;
        for (var tracked : hosts.values()) {
            IChestOrDrive host = tracked.host();
            BlockEntity blockEntity = (BlockEntity) host;
            if (blockEntity.isRemoved() || !(blockEntity.getLevel() instanceof ServerLevel level)
                    || !host.isPowered()) continue;
            boolean died = false;
            for (int slot = 0; slot < host.getCellCount(); slot++) {
                if (!(host.getCellItem(slot) instanceof AdvancedPigmeeStorageCellItem)) {
                    tracked.slots()[slot] = null;
                    continue;
                }
                // The chest also works on its internal battery, outside an online ME network.
                if (host instanceof MEChestBlockEntity chest) chest.getCellStatus(slot);
                var original = host.getOriginalCellInventory(slot);
                MEStorage inventory = host.getCellInventory(slot);
                if (original == null || inventory == null) continue;
                original.persist();
                ItemStack stack = cellStack(host, slot);
                boolean mealDue = advanceClock(stack, level.getGameTime());
                blockEntity.setChanged();

                long carrots = original.getClass() == BasicCellInventory.class
                        ? tracked.foodIn(slot, stack) : countLiveFood(inventory);
                // Check before eating: 65 carrots must not become a safe stack of 64.
                // Both death conditions apply on the next running tick, including between meals.
                boolean lethalFood = carrots == 0 || carrots > AdvancedPigmeeStorageCellItem.MAX_FOOD;
                if (!lethalFood && !mealDue) continue;
                var source = IActionSource.ofMachine(host);
                long eaten = 0;
                if (!lethalFood) {
                    for (var stored : inventory.getAvailableStacks()) {
                        if (AdvancedPigmeeStorageCellItem.isFood(stored.getKey())) {
                            eaten = inventory.extract(stored.getKey(), 1, Actionable.MODULATE, source);
                            if (eaten > 0) break;
                        }
                    }
                }
                if (lethalFood || carrots == eaten) {
                    // Empty every live cached handler before unmounting it. Nothing becomes a drop.
                    for (var stored : inventory.getAvailableStacks()) {
                        inventory.extract(stored.getKey(), stored.getLongValue(), Actionable.MODULATE, source);
                    }
                    original.persist();
                    stack.setCount(0);
                    removeCell(host, slot);
                    tracked.slots()[slot] = null;
                    died = true;
                } else {
                    original.persist();
                }
                contentsChanged = true;
            }
            if (died) {
                var pos = blockEntity.getBlockPos();
                level.sendParticles(ParticleTypes.POOF, pos.getX() + .5, pos.getY() + .6,
                        pos.getZ() + .5, 8, .25, .25, .25, .02);
                level.playSound(null, pos, SoundEvents.PIG_SOUNDS.get(net.minecraft.world.entity.animal.pig.PigSoundVariants.SoundSet.CLASSIC).adultSounds().deathSound().value(), SoundSource.BLOCKS, .5F, 1.2F);
            }
        }
        if (contentsChanged) grid.getStorageService().invalidateCache();
    }

    // Other cell handlers may not use AE2's persisted list representation.
    private static long countLiveFood(MEStorage inventory) {
        long carrots = 0;
        for (var stored : inventory.getAvailableStacks()) {
            if (AdvancedPigmeeStorageCellItem.isFood(stored.getKey())) carrots += stored.getLongValue();
        }
        return carrots;
    }

    private static ItemStack cellStack(IChestOrDrive host, int slot) {
        return host instanceof DriveBlockEntity drive ? drive.getInternalInventory().getStackInSlot(slot)
                : ((MEChestBlockEntity) host).getCell();
    }

    private static void removeCell(IChestOrDrive host, int slot) {
        if (host instanceof DriveBlockEntity drive) drive.getInternalInventory().setItemDirect(slot, ItemStack.EMPTY);
        else ((MEChestBlockEntity) host).setCell(ItemStack.EMPTY);
    }

    private static boolean advanceClock(ItemStack stack, long gameTime) {
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        var clock = data.getCompoundOrEmpty(CLOCK);
        // A grid split/merge can move the same host between services within the same server tick.
        if (clock.contains("LastTick") && clock.getLongOr("LastTick", 0L) == gameTime) return false;
        int ticks = Math.max(0, Math.min(19, clock.getIntOr("ActiveTicks", 0))) + 1;
        clock.putLong("LastTick", gameTime);
        clock.putInt("ActiveTicks", ticks % 20);
        data.put(CLOCK, clock);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return ticks == 20;
    }
}

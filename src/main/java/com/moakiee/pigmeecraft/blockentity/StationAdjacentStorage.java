package com.moakiee.pigmeecraft.blockentity;

import appeng.capabilities.Capabilities;
import appeng.api.behaviors.ExternalStorageStrategy;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.me.storage.ExternalStorageFacade;
import net.minecraftforge.items.IItemHandler;
import appeng.parts.automation.ForgeExternalStorageStrategy;
import appeng.parts.automation.HandlerStrategy;
import appeng.parts.automation.StackWorldBehaviors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import org.jetbrains.annotations.Nullable;

/** Live terminal view: cache per-side strategies, never the neighbour or its inventory. */
final class StationAdjacentStorage implements MEStorage {
    private static final Direction[] SIDES = Direction.values();
    private final PigmeeSynthesisStationBlockEntity host;
    private final Runnable onChanged;
    private final Map<Direction, Map<AEKeyType, ExternalStorageStrategy>> strategiesBySide =
            new EnumMap<>(Direction.class);

    StationAdjacentStorage(PigmeeSynthesisStationBlockEntity host, Runnable onChanged) {
        this.host = host;
        this.onChanged = onChanged;
    }

    void invalidate() { strategiesBySide.clear(); }
    boolean isConnected() { return !findAdjacentStorages(null).isEmpty(); }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount <= 0) {
            return 0;
        }
        long remaining = amount;
        for (var storage : findAdjacentStorages(what.getType())) {
            remaining -= storage.insert(what, remaining, mode, source);
            if (remaining == 0) {
                break;
            }
        }
        return amount - remaining;
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount <= 0) {
            return 0;
        }
        long remaining = amount;
        for (var storage : findAdjacentStorages(what.getType())) {
            remaining -= storage.extract(what, remaining, mode, source);
            if (remaining == 0) {
                break;
            }
        }
        return amount - remaining;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        for (var storage : findAdjacentStorages(null)) {
            storage.getAvailableStacks(out);
        }
    }

    @Override
    public Component getDescription() {
        return Component.translatable("block.pigmeecraft.pigmee_synthesis_station");
    }

    private List<MEStorage> findAdjacentStorages(@Nullable AEKeyType requestedType) {
        var worldPosition = host.getBlockPos();
        if (!(host.getLevel() instanceof ServerLevel level) || host.isRemoved()
                || !level.hasChunkAt(worldPosition) || level.getBlockEntity(worldPosition) != host) {
            return List.of();
        }

        var storages = new ArrayList<MEStorage>(6);
        Map<AEKeyType, Set<Object>> seenHandlers = new IdentityHashMap<>();
        for (Direction side : SIDES) {
            BlockPos targetPos = worldPosition.relative(side);
            if (!level.hasChunkAt(targetPos)) {
                strategiesBySide.remove(side);
                continue;
            }

            BlockEntity target = level.getBlockEntity(targetPos);
            BlockState targetState = level.getBlockState(targetPos);
            if (target != null && target.isRemoved()) {
                strategiesBySide.remove(side);
                continue;
            }

            // ME storage is intentionally not a valid station source. This is
            // the important distinction from simply mounting an interface.
            MEStorage mountedStorage = target == null ? null : target.getCapability(
                    Capabilities.STORAGE, side.getOpposite()).resolve().orElse(null);
            if (mountedStorage != null) {
                strategiesBySide.remove(side);
                continue;
            }

            var strategies = strategiesBySide.computeIfAbsent(side, direction ->
                    StackWorldBehaviors.createExternalStorageStrategies(
                            level, targetPos, direction.getOpposite()));
            if (strategies.isEmpty()) {
                continue;
            }

            for (var entry : strategies.entrySet()) {
                if (requestedType != null && requestedType != entry.getKey()) continue;
                Object identity = null;
                MEStorage wrapper;
                // A multiblock can replace its inventory without invalidating
                // every part's capability cache. Use the actual live handler
                // for AE2's standard adapters, including when it becomes null.
                // The wrapper and the deduplication identity must be the same
                // handler, not a cached wrapper paired with a fresh identity.
                if (entry.getValue() instanceof ForgeExternalStorageStrategy<?, ?>
                        && entry.getKey() == AEKeyType.items()) {
                    IItemHandler handler = target == null ? null : target.getCapability(
                            ForgeCapabilities.ITEM_HANDLER, side.getOpposite()).resolve().orElse(null);
                    identity = handler;
                    ExternalStorageFacade facade = handler == null ? null : HandlerStrategy.ITEMS.getFacade(handler);
                    if (facade != null) {
                        facade.setChangeListener(onChanged);
                        facade.setExtractableOnly(false);
                    }
                    wrapper = facade;
                } else if (entry.getValue() instanceof ForgeExternalStorageStrategy<?, ?>
                        && entry.getKey() == AEKeyType.fluids()) {
                    var handler = target == null ? null : target.getCapability(
                            ForgeCapabilities.FLUID_HANDLER, side.getOpposite()).resolve().orElse(null);
                    identity = handler;
                    ExternalStorageFacade facade = handler == null ? null : HandlerStrategy.FLUIDS.getFacade(handler);
                    if (facade != null) {
                        facade.setChangeListener(onChanged);
                        facade.setExtractableOnly(false);
                    }
                    wrapper = facade;
                } else {
                    wrapper = entry.getValue().createWrapper(false, onChanged);
                }
                if (wrapper != null) {
                    // Multiple ports may expose the exact same handler. Count
                    // and simulate it only once, independently for each key type.
                    if (identity == null && entry.getKey() == AEKeyType.items()) {
                        identity = target == null ? null : target.getCapability(
                                ForgeCapabilities.ITEM_HANDLER, side.getOpposite()).resolve().orElse(null);
                    } else if (identity == null && entry.getKey() == AEKeyType.fluids()) {
                        identity = target == null ? null : target.getCapability(
                                ForgeCapabilities.FLUID_HANDLER, side.getOpposite()).resolve().orElse(null);
                    }
                    if (seenHandlers.computeIfAbsent(entry.getKey(), key ->
                            Collections.newSetFromMap(new IdentityHashMap<>()))
                            .add(identity != null ? identity : wrapper)) {
                        storages.add(wrapper);
                    }
                }
            }
        }
        return storages;
    }
}

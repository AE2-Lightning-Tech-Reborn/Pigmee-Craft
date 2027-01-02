package com.moakiee.pigmeecraft.blockentity;

import appeng.api.AECapabilities;
import appeng.api.behaviors.ExternalStorageStrategy;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.parts.automation.ForgeExternalStorageStrategy;
import appeng.parts.automation.HandlerStrategy;
import appeng.parts.automation.StackWorldBehaviors;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

/** Live terminal view. Revalidate the handler before reusing a standard AE2 facade. */
final class StationAdjacentStorage implements MEStorage {
    private static final Direction[] SIDES = Direction.values();
    private final PigmeeSynthesisStationBlockEntity host;
    private final Runnable onChanged;
    private @Nullable StorageSnapshot spare;

    private static final class TypedStrategy {
        final AEKeyType type;
        final ExternalStorageStrategy resolver;
        final boolean standard;
        @Nullable Object identity;
        @Nullable MEStorage wrapper;

        TypedStrategy(AEKeyType type, ExternalStorageStrategy resolver) {
            this.type = type;
            this.resolver = resolver;
            this.standard = resolver.getClass() == ForgeExternalStorageStrategy.class
                    && (type == AEKeyType.items() || type == AEKeyType.fluids());
        }
    }

    // Positions and strategy resolvers have the same lifetime. A moving station must
    // discard both, even if its block entity instance survives the move.
    private @Nullable Neighbors neighbors;

    private static final class Neighbors {
        final ServerLevel level;
        final BlockPos origin;
        final BlockPos[] positions = new BlockPos[SIDES.length];
        final TypedStrategy[][] strategies = new TypedStrategy[SIDES.length][];

        Neighbors(ServerLevel level, BlockPos origin) {
            this.level = level;
            this.origin = origin.immutable();
            for (Direction side : SIDES) positions[side.ordinal()] = this.origin.relative(side);
        }
    }

    StationAdjacentStorage(PigmeeSynthesisStationBlockEntity host, Runnable onChanged) {
        this.host = host;
        this.onChanged = onChanged;
    }

    void invalidate() { neighbors = null; }
    boolean isConnected() { return scanAdjacentStorages(null, null); }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        return transfer(what, amount, mode, source, true);
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        return transfer(what, amount, mode, source, false);
    }

    private long transfer(AEKey what, long amount, Actionable mode, IActionSource source, boolean insert) {
        if (amount <= 0) return 0;
        long remaining = amount;
        try (var snapshot = borrowSnapshot()) {
            scanAdjacentStorages(what.getType(), snapshot);
            for (int i = 0; i < snapshot.size && remaining > 0; i++) {
                var storage = snapshot.storages[i];
                remaining -= insert ? storage.insert(what, remaining, mode, source)
                        : storage.extract(what, remaining, mode, source);
            }
        }
        return amount - remaining;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        try (var snapshot = borrowSnapshot()) {
            scanAdjacentStorages(null, snapshot);
            for (int i = 0; i < snapshot.size; i++) snapshot.storages[i].getAvailableStacks(out);
        }
    }

    @Override
    public Component getDescription() {
        return Component.translatable("block.pigmeecraft.pigmee_synthesis_station");
    }

    private StorageSnapshot borrowSnapshot() {
        // A handler may call back into the terminal during discovery or transfer. Only
        // snapshots that have already been closed can be borrowed by a nested operation.
        var snapshot = spare;
        spare = null;
        return snapshot == null ? new StorageSnapshot() : snapshot;
    }

    /** A null snapshot asks only for link status. Transfers still snapshot all live ports
     * before the first inventory operation, which may change the neighbouring blocks. */
    private boolean scanAdjacentStorages(@Nullable AEKeyType requestedType, @Nullable StorageSnapshot snapshot) {
        var worldPosition = host.getBlockPos();
        if (!(host.getLevel() instanceof ServerLevel level) || host.isRemoved()
                || !level.hasChunkAt(worldPosition) || level.getBlockEntity(worldPosition) != host) {
            return false;
        }

        var adjacent = neighbors;
        if (adjacent == null || adjacent.level != level || !adjacent.origin.equals(worldPosition)) {
            neighbors = adjacent = new Neighbors(level, worldPosition);
        }

        for (Direction side : SIDES) {
            int index = side.ordinal();
            BlockPos targetPos = adjacent.positions[index];
            if (!level.hasChunkAt(targetPos)) {
                adjacent.strategies[index] = null;
                continue;
            }

            BlockEntity target = level.getBlockEntity(targetPos);
            BlockState targetState = level.getBlockState(targetPos);
            if (target != null && target.isRemoved()) {
                adjacent.strategies[index] = null;
                continue;
            }

            // ME storage is intentionally not a valid station source. This is
            // the important distinction from simply mounting an interface.
            if (level.getCapability(
                    AECapabilities.ME_STORAGE,
                    targetPos,
                    targetState,
                    target,
                    side.getOpposite()) != null) {
                adjacent.strategies[index] = null;
                continue;
            }

            var face = side.getOpposite();
            var strategies = adjacent.strategies[index];
            if (strategies == null) {
                // Snapshot only AE2's strategy order. Keep capability lookup live,
                // including on scans where no neighbouring block changed.
                var created = StackWorldBehaviors.createExternalStorageStrategies(level, targetPos, face);
                strategies = new TypedStrategy[created.size()];
                int next = 0;
                for (var entry : created.entrySet()) {
                    strategies[next++] = new TypedStrategy(entry.getKey(), entry.getValue());
                }
                adjacent.strategies[index] = strategies;
            }

            for (var strategy : strategies) {
                if (requestedType != null && requestedType != strategy.type) continue;
                if (collectPort(level, targetPos, targetState, target, face, strategy, snapshot)
                        && snapshot == null) return true;
            }
        }
        return snapshot != null && snapshot.size != 0;
    }

    private boolean collectPort(ServerLevel level, BlockPos pos, BlockState state, @Nullable BlockEntity target,
                                Direction face, TypedStrategy cached, @Nullable StorageSnapshot snapshot) {
        AEKeyType type = cached.type;
        ExternalStorageStrategy strategy = cached.resolver;
        Object identity;
        MEStorage wrapper;
        if (cached.standard) {
            // A multiblock may silently swap its live handler. Never pair the old facade
            // with a new identity, even if the target block and position have not changed.
            identity = liveHandler(level, pos, state, target, face, type);
            if (identity == null) {
                cached.identity = null;
                cached.wrapper = null;
                return false;
            }
            if (identity == cached.identity && cached.wrapper != null) {
                wrapper = cached.wrapper;
            } else {
                wrapper = type == AEKeyType.items()
                        ? wrapHandler(HandlerStrategy.ITEMS, (net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource>) identity)
                        : wrapHandler(HandlerStrategy.FLUIDS,
                                (net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource>) identity);
                cached.identity = identity;
                cached.wrapper = wrapper;
            }
        } else {
            // A third-party wrapper can represent a one-shot snapshot, or materialize the
            // capability during creation. Only ask for its deduplication identity afterwards.
            wrapper = strategy.createWrapper(false, onChanged);
            if (wrapper == null || snapshot == null) return wrapper != null;
            identity = liveHandler(level, pos, state, target, face, type);
        }
        if (wrapper == null) return false;
        if (snapshot != null) snapshot.add(type, identity != null ? identity : wrapper, wrapper);
        return true;
    }

    private static @Nullable Object liveHandler(ServerLevel level, BlockPos pos, BlockState state,
            @Nullable BlockEntity target, Direction face, AEKeyType type) {
        if (type == AEKeyType.items()) {
            return level.getCapability(Capabilities.Item.BLOCK, pos, state, target, face);
        }
        if (type == AEKeyType.fluids()) {
            return level.getCapability(Capabilities.Fluid.BLOCK, pos, state, target, face);
        }
        return null;
    }

    private <T> @Nullable MEStorage wrapHandler(HandlerStrategy<T, ?> strategy, T handler) {
        var facade = strategy.getFacade(handler);
        if (facade != null) {
            facade.setChangeListener(onChanged);
            facade.setExtractableOnly(false);
        }
        return facade;
    }

    /** The six faces usually expose at most twelve ports, including items and fluids. */
    private final class StorageSnapshot implements AutoCloseable {
        private int size;
        private MEStorage[] storages = new MEStorage[SIDES.length];
        private Object[] handlers = new Object[SIDES.length];
        private AEKeyType[] types = new AEKeyType[SIDES.length];

        void add(AEKeyType type, Object handler, MEStorage wrapper) {
            for (int i = 0; i < size; i++) {
                if (handlers[i] == handler && types[i] == type) return;
            }
            if (size == storages.length) {
                storages = Arrays.copyOf(storages, size * 2);
                handlers = Arrays.copyOf(handlers, size * 2);
                types = Arrays.copyOf(types, size * 2);
            }
            storages[size] = wrapper;
            handlers[size] = handler;
            types[size++] = type;
        }

        @Override
        public void close() {
            Arrays.fill(storages, 0, size, null);
            Arrays.fill(handlers, 0, size, null);
            Arrays.fill(types, 0, size, null);
            size = 0;
            spare = this;
        }
    }
}

package com.moakiee.pigmeecraft.blockentity;

import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Unreturned job contents follow a dismantled BI unit once, even if its item gets copied. */
final class PigmeeCpuReturns extends SavedData {
    private static final Factory<PigmeeCpuReturns> FACTORY = new Factory<>(
            () -> new PigmeeCpuReturns(new CompoundTag()), (tag, registries) -> new PigmeeCpuReturns(tag), null);
    private final CompoundTag entries;

    private PigmeeCpuReturns(CompoundTag entries) { this.entries = entries; }

    static PigmeeCpuReturns get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, "pigmeecraft_cpu_returns");
    }

    void store(UUID id, CompoundTag state) {
        entries.put(id.toString(), state);
        setDirty();
    }

    CompoundTag take(UUID id) {
        String key = id.toString();
        if (!entries.contains(key)) return null;
        var state = entries.getCompound(key);
        entries.remove(key);
        setDirty();
        return state;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return tag.merge(entries);
    }
}

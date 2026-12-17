package com.moakiee.pigmeecraft.blockentity;

import com.moakiee.pigmeecraft.PigmeeCraft;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Unreturned job contents follow a dismantled BI unit once, even if its item gets copied. */
final class PigmeeCpuReturns extends SavedData {
    private static final SavedDataType<PigmeeCpuReturns> TYPE = new SavedDataType<>(
            PigmeeCraft.id("cpu_returns"),
            () -> new PigmeeCpuReturns(new CompoundTag()),
            CompoundTag.CODEC.xmap(
                    tag -> new PigmeeCpuReturns(tag.copy()),
                    data -> data.entries.copy()));
    private final CompoundTag entries;

    private PigmeeCpuReturns(CompoundTag entries) { this.entries = entries; }

    static PigmeeCpuReturns get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    void store(UUID id, CompoundTag state) {
        entries.put(id.toString(), state);
        setDirty();
    }

    CompoundTag take(UUID id) {
        String key = id.toString();
        if (!entries.contains(key)) return null;
        var state = entries.getCompound(key).orElse(null);
        entries.remove(key);
        setDirty();
        return state;
    }
}

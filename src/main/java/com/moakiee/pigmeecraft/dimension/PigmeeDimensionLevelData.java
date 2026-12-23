package com.moakiee.pigmeecraft.dimension;

import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.WorldData;

/** Keeps Pigmee dimensions at fixed clear noon without mirroring overworld rain or night time. */
public final class PigmeeDimensionLevelData extends DerivedLevelData {
    public PigmeeDimensionLevelData(WorldData worldData, ServerLevelData wrapped) {
        super(worldData, wrapped);
    }

    @Override
    public long getDayTime() {
        return PigmeeDimensions.FIXED_TIME;
    }

    @Override
    public int getClearWeatherTime() {
        return 0;
    }

    @Override
    public boolean isRaining() {
        return false;
    }

    @Override
    public int getRainTime() {
        return 0;
    }

    @Override
    public boolean isThundering() {
        return false;
    }

    @Override
    public int getThunderTime() {
        return 0;
    }
}

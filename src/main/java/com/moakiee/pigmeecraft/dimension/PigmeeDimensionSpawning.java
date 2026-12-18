package com.moakiee.pigmeecraft.dimension;

import com.moakiee.pigmeecraft.PigmeeCraft;
import net.minecraft.world.entity.EntitySpawnReason;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

@EventBusSubscriber(modid = PigmeeCraft.MODID)
public final class PigmeeDimensionSpawning {
    private PigmeeDimensionSpawning() {}

    public static boolean blocks(EntitySpawnReason reason) {
        return reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION
                || reason == EntitySpawnReason.PATROL || reason == EntitySpawnReason.STRUCTURE;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void checkPlacement(MobSpawnEvent.SpawnPlacementCheck event) {
        if (PigmeeDimensions.isPigmee(event.getLevel().getLevel()) && blocks(event.getSpawnType())) {
            event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void checkPosition(MobSpawnEvent.PositionCheck event) {
        if (PigmeeDimensions.isPigmee(event.getLevel().getLevel()) && blocks(event.getSpawnType())) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }
}

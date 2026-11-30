package com.moakiee.pigmeecraft.dimension;

import com.moakiee.pigmeecraft.PigmeeCraft;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(modid = PigmeeCraft.MODID)
public final class PigmeeDimensionSpawning {
    private PigmeeDimensionSpawning() {}

    public static boolean blocks(MobSpawnType reason) {
        return reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION
                || reason == MobSpawnType.PATROL || reason == MobSpawnType.STRUCTURE;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void checkPlacement(MobSpawnEvent.SpawnPlacementCheck event) {
        if (PigmeeDimensions.isPigmee(event.getLevel().getLevel()) && blocks(event.getSpawnType())) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void checkPosition(MobSpawnEvent.PositionCheck event) {
        if (PigmeeDimensions.isPigmee(event.getLevel().getLevel()) && blocks(event.getSpawnType())) {
            event.setResult(Event.Result.DENY);
        }
    }
}

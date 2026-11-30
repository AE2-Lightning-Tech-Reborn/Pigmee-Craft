package com.moakiee.pigmeecraft.event;

import com.moakiee.pigmeecraft.integration.lt.RainbowPigmeeTransformation;
import com.moakiee.pigmeecraft.logic.research.ResearchRitualService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class PigmeeLightningEvents {
    @SubscribeEvent
    public static void onLightningJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof LightningBolt bolt) {
            RainbowPigmeeTransformation.handleLightning(level, bolt);
            ResearchRitualService.handleLightning(level, bolt);
        }
    }
}

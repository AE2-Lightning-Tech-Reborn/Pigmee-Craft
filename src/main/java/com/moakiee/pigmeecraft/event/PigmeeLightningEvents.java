package com.moakiee.pigmeecraft.event;

import com.moakiee.pigmeecraft.integration.lt.RainbowPigmeeTransformation;
import com.moakiee.pigmeecraft.logic.research.ResearchRitualService;
import net.neoforged.bus.api.SubscribeEvent;

public final class PigmeeLightningEvents {
    @SubscribeEvent
    public static void onIonizerLightning(com.moakiee.ae2lt.api.event.IonizerLightningEvent event) {
        ResearchRitualService.markRitualLightning(event.lightning(), event.ionizerPos());
    }

    @SubscribeEvent
    public static void onLightning(com.moakiee.ae2lt.api.event.LightningTransformEvent event) {
        RainbowPigmeeTransformation.handleLightning(event.level(), event.lightning());
        ResearchRitualService.handleLightning(event.level(), event.lightning());
    }
}

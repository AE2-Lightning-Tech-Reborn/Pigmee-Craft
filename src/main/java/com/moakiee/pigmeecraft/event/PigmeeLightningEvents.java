package com.moakiee.pigmeecraft.event;

import com.moakiee.ae2lt.api.event.IonizerLightningEvent;
import com.moakiee.ae2lt.api.event.LightningTransformEvent;
import com.moakiee.pigmeecraft.integration.lt.RainbowPigmeeTransformation;
import com.moakiee.pigmeecraft.logic.research.ResearchRitualService;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class PigmeeLightningEvents {
    @SubscribeEvent
    public static void onIonizerLightning(IonizerLightningEvent event) {
        ResearchRitualService.markRitualLightning(event.lightning(), event.ionizerPos());
    }

    @SubscribeEvent
    public static void onLightning(LightningTransformEvent event) {
        RainbowPigmeeTransformation.handleLightning(event.level(), event.lightning());
        ResearchRitualService.handleLightning(event.level(), event.lightning());
    }
}

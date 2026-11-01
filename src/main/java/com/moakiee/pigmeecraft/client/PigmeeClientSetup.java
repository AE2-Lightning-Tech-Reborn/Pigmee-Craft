package com.moakiee.pigmeecraft.client;

import com.moakiee.pigmeecraft.client.render.FumoBlockRenderer;
import com.moakiee.pigmeecraft.client.equipment.PigmeeCuriosClientBridge;
import com.moakiee.pigmeecraft.client.render.PigmeeFumoAppearance;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(
        modid = com.moakiee.pigmeecraft.PigmeeCraft.MODID,
        bus = EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class PigmeeClientSetup {
    private static final int HAKIMI_COLOR = 0xFFFFC45C;

    @SubscribeEvent
    public static void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> HAKIMI_COLOR, PigmeeFumos.HAKIMI_FUMO.get());
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(
                () -> {
                    if (net.neoforged.fml.ModList.get().isLoaded("guideme"))
                        com.moakiee.pigmeecraft.integration.guideme.PigmeeGuideIntegration.registerClientGuide();
                    PigmeeFireworkShape.register();
                    if (net.neoforged.fml.ModList.get().isLoaded("curios"))
                        PigmeeCuriosClientBridge.registerRenderers();
                    FumoBlockRenderer.registerAppearance(
                            PigmeeFumos.RAINBOW_PIGMEE_FUMO.get(), PigmeeFumoAppearance::render);
                    if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()) FumoBlockRenderer.registerAppearance(
                            PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO.get(),
                            PigmeeFumoAppearance::render);
                    if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
                        com.moakiee.pigmeecraft.integration.ae2.Ae2ClientIntegration.setup();
                });
    }

    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> HAKIMI_COLOR, PigmeeFumos.HAKIMI_FUMO_ITEM.get());
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
            com.moakiee.pigmeecraft.integration.ae2.Ae2ClientIntegration.colors(event);
    }
}

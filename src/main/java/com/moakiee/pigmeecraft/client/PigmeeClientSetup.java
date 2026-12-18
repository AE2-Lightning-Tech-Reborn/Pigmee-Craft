package com.moakiee.pigmeecraft.client;

import com.moakiee.pigmeecraft.client.equipment.PigmeeCuriosClientBridge;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(
        modid = com.moakiee.pigmeecraft.PigmeeCraft.MODID,
        value = Dist.CLIENT)
public final class PigmeeClientSetup {
    private static final int HAKIMI_COLOR = 0xFFFFC45C;

    @SubscribeEvent
    public static void registerReloadListeners(AddClientReloadListenersEvent event) {
        if (net.neoforged.fml.ModList.get().isLoaded("guideme")) {
            com.moakiee.pigmeecraft.integration.guideme.PigmeeGuideIntegration.registerClientGuide();
        }
    }

    @SubscribeEvent
    public static void blockColors(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(java.util.List.of(net.minecraft.client.color.block.BlockTintSources.constant(HAKIMI_COLOR)), PigmeeFumos.HAKIMI_FUMO.get());
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(PigmeeClientKeybinds::onClientTick);
        event.enqueueWork(
                () -> {
                    PigmeeFireworkShape.register();
                    if (net.neoforged.fml.ModList.get().isLoaded("curios"))
                        PigmeeCuriosClientBridge.registerRenderers();
                    if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
                        com.moakiee.pigmeecraft.integration.ae2.Ae2ClientIntegration.setup();
                });
    }

}

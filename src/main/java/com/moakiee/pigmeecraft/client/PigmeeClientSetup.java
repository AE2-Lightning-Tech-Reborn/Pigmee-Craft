package com.moakiee.pigmeecraft.client;

import com.moakiee.pigmeecraft.client.equipment.PigmeeCuriosClientBridge;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(
        modid = com.moakiee.pigmeecraft.PigmeeCraft.MODID,
        bus = EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class PigmeeClientSetup {
    private static final int HAKIMI_COLOR = 0xFFFFC45C;

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        if (net.neoforged.fml.ModList.get().isLoaded("guideme")) {
            com.moakiee.pigmeecraft.integration.guideme.PigmeeGuideIntegration.registerClientGuide();
        }
    }

    @SubscribeEvent
    public static void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> HAKIMI_COLOR, PigmeeFumos.HAKIMI_FUMO.get());
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(PigmeeClientKeybinds::onClientTick);
        if (com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()) {
            var forgeBus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
            forgeBus.addListener(PigmeeClientKeybinds::onRemoteTooltip);
            forgeBus.register(com.moakiee.pigmeecraft.client.workstation.PigmeeClientAudio.class);
            forgeBus.register(com.moakiee.pigmeecraft.client.workstation.PigmeeClientHttpGateway.class);
            forgeBus.register(com.moakiee.pigmeecraft.client.workstation.PigmeeClientIdentity.class);
            forgeBus.register(com.moakiee.pigmeecraft.client.workstation.PigmeeSnapshotReceiver.class);
        }
        event.enqueueWork(
                () -> {
                    PigmeeFireworkShape.register();
                    if (com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()) {
                        if (com.moakiee.pigmeecraft.registry.PigmeeItems.PIGMEE_REMOTE_CONTROL != null) {
                            net.minecraft.client.renderer.item.ItemProperties.register(
                                    com.moakiee.pigmeecraft.registry.PigmeeItems.PIGMEE_REMOTE_CONTROL.get(),
                                    com.moakiee.pigmeecraft.PigmeeCraft.id("bound"),
                                    (stack, level, entity, seed) ->
                                            com.moakiee.pigmeecraft.workstation.PigmeeRemoteControlItem.bound(stack) != null
                                                    ? 1.0F : 0.0F);
                        }
                        if (com.moakiee.pigmeecraft.registry.PigmeeItems.PIGMEE_CARRIER != null) {
                            net.minecraft.client.renderer.item.ItemProperties.register(
                                    com.moakiee.pigmeecraft.registry.PigmeeItems.PIGMEE_CARRIER.get(),
                                    com.moakiee.pigmeecraft.PigmeeCraft.id("filled"),
                                    (stack, level, entity, seed) ->
                                            com.moakiee.pigmeecraft.workstation.PigmeeCarrierItem.hasPackedPigmee(stack)
                                                    ? 1.0F : 0.0F);
                        }
                    }
                    if (net.neoforged.fml.ModList.get().isLoaded("curios"))
                        PigmeeCuriosClientBridge.registerRenderers();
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

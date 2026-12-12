package com.moakiee.pigmeecraft.client;

import com.moakiee.pigmeecraft.client.equipment.PigmeeCuriosClientBridge;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(
        modid = com.moakiee.pigmeecraft.PigmeeCraft.MODID,
        bus = EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class PigmeeClientSetup {
    private static final int HAKIMI_COLOR = 0xFFFFC45C;

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        if (ModList.get().isLoaded("guideme")) {
            com.moakiee.pigmeecraft.integration.guideme.PigmeeGuideIntegration.registerClientGuide();
        }
    }

    @SubscribeEvent
    public static void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> HAKIMI_COLOR, PigmeeFumos.HAKIMI_FUMO.get());
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        MinecraftForge.EVENT_BUS.addListener(PigmeeClientKeybinds::onClientTick);
        if (com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()) {
            MinecraftForge.EVENT_BUS.addListener(PigmeeClientKeybinds::onRemoteTooltip);
            MinecraftForge.EVENT_BUS.register(com.moakiee.pigmeecraft.client.workstation.PigmeeClientAudio.class);
            MinecraftForge.EVENT_BUS.register(com.moakiee.pigmeecraft.client.workstation.PigmeeClientHttpGateway.class);
            MinecraftForge.EVENT_BUS.register(com.moakiee.pigmeecraft.client.workstation.PigmeeClientIdentity.class);
            MinecraftForge.EVENT_BUS.register(com.moakiee.pigmeecraft.client.workstation.PigmeeSnapshotReceiver.class);
        }
        event.enqueueWork(
                () -> {
                    PigmeeScreens.register();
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
                    if (net.minecraftforge.fml.ModList.get().isLoaded("curios"))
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

package com.moakiee.pigmeetech.client.easteregg;

import com.moakiee.pigmeetech.client.easteregg.EasterEggOverlay;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = com.moakiee.pigmeetech.PigmeeTech.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class EasterEggClientInit {
    private EasterEggClientInit() {
    }

    @SubscribeEvent
    public static void registerOverlay(RegisterGuiLayersEvent event) {
        event.registerAbove(
                VanillaGuiLayers.CHAT,
                ResourceLocation.fromNamespaceAndPath(com.moakiee.pigmeetech.PigmeeTech.MODID, "easter_egg"),
                EasterEggOverlay.INSTANCE);
    }
}

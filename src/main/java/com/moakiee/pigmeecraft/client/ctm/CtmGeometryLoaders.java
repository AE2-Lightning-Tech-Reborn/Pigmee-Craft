package com.moakiee.pigmeecraft.client.ctm;

import com.moakiee.pigmeecraft.PigmeeCraft;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Registers the {@code pigmeecraft:connected_texture} geometry loader. */
@EventBusSubscriber(modid = PigmeeCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CtmGeometryLoaders {

    private CtmGeometryLoaders() {
    }

    @SubscribeEvent
    public static void registerGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(
                ResourceLocation.fromNamespaceAndPath(PigmeeCraft.MODID, "connected_texture"),
                new ConnectedTextureLoader());
    }
}

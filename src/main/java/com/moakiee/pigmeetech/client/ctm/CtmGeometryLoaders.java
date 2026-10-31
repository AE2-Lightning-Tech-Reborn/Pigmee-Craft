package com.moakiee.pigmeetech.client.ctm;

import com.moakiee.pigmeetech.PigmeeTech;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Registers the {@code pigmeetech:connected_texture} geometry loader. */
@EventBusSubscriber(modid = PigmeeTech.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CtmGeometryLoaders {

    private CtmGeometryLoaders() {
    }

    @SubscribeEvent
    public static void registerGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(
                ResourceLocation.fromNamespaceAndPath(PigmeeTech.MODID, "connected_texture"),
                new ConnectedTextureLoader());
    }
}

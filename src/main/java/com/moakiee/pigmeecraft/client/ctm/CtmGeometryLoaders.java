package com.moakiee.pigmeecraft.client.ctm;

import com.moakiee.pigmeecraft.PigmeeCraft;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;

/** Registers the {@code pigmeecraft:connected_texture} blockstate model codec. */
@EventBusSubscriber(modid = PigmeeCraft.MODID, value = Dist.CLIENT)
public final class CtmGeometryLoaders {
    private CtmGeometryLoaders() {}

    @SubscribeEvent
    public static void registerModels(RegisterBlockStateModels event) {
        event.registerModel(
                Identifier.fromNamespaceAndPath(PigmeeCraft.MODID, "connected_texture"),
                ConnectedTextureGeometry.CODEC);
    }
}

package com.moakiee.pigmeecraft.client.ctm;

import com.moakiee.pigmeecraft.PigmeeCraft;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;

/** Registers the {@code pigmeecraft:connected_texture} geometry loader. */
@EventBusSubscriber(modid = PigmeeCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CtmGeometryLoaders {

    private CtmGeometryLoaders() {
    }

    @SubscribeEvent
    public static void registerGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(PigmeeCraft.MODID + ":connected_texture", new ConnectedTextureLoader());
    }
}

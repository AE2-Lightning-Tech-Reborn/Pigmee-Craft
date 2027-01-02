package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import net.minecraft.world.item.DyeColor;
import net.minecraft.util.FastColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;

/** Registers vanilla DyeColor tinting for colored Pigmee building panels, slabs, and dimension blocks. */
@EventBusSubscriber(modid = PigmeeCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PigmeeBuildingColors {
    private PigmeeBuildingColors() {
    }

    private static int dyeColor(DyeColor color) {
        float[] rgb = color.getTextureDiffuseColors();
        return FastColor.ARGB32.color(255, Math.round(rgb[0] * 255), Math.round(rgb[1] * 255), Math.round(rgb[2] * 255));
    }

    @SubscribeEvent
    public static void blockColors(RegisterColorHandlersEvent.Block event) {
        for (DyeColor color : DyeColor.values()) {
            int argb = dyeColor(color);
            event.register(
                    (state, level, pos, index) -> index == 0 ? argb : -1,
                    PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(color).get(),
                    PigmeeBlocks.PIGMEE_FRAMED_BUILDING_PANELS.get(color).get(),
                    PigmeeBlocks.PIGMEE_BUILDING_SLABS.get(color).get(),
                    PigmeeBlocks.PIGMEE_FRAMED_BUILDING_SLABS.get(color).get());
        }
    }

    @SubscribeEvent
    public static void itemColors(RegisterColorHandlersEvent.Item event) {
        for (DyeColor color : DyeColor.values()) {
            int argb = dyeColor(color);
            event.register(
                    (stack, index) -> index == 0 ? argb : -1,
                    PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(color).get(),
                    PigmeeBlocks.PIGMEE_FRAMED_BUILDING_PANELS.get(color).get(),
                    PigmeeBlocks.PIGMEE_BUILDING_SLABS.get(color).get(),
                    PigmeeBlocks.PIGMEE_FRAMED_BUILDING_SLABS.get(color).get());
        }
    }
}

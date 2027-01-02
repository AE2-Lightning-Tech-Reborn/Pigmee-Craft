package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import net.minecraft.world.item.DyeColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Registers vanilla DyeColor tinting for colored Pigmee building panels and slabs. */
@EventBusSubscriber(modid = PigmeeCraft.MODID, value = Dist.CLIENT)
public final class PigmeeBuildingColors {
    private PigmeeBuildingColors() {
    }

    private static int dyeColor(DyeColor color) {
        return color.getTextureDiffuseColor();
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

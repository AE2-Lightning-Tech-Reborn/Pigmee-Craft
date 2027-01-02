package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import java.util.List;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.world.item.DyeColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(modid = PigmeeCraft.MODID, value = Dist.CLIENT)
public final class PigmeeBuildingColors {
    private PigmeeBuildingColors() {}
    @SubscribeEvent
    public static void blockColors(RegisterColorHandlersEvent.BlockTintSources event) {
        for (DyeColor color : DyeColor.values()) event.register(List.of(BlockTintSources.constant(color.getTextureDiffuseColor())),
                PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(color).get(), PigmeeBlocks.PIGMEE_FRAMED_BUILDING_PANELS.get(color).get(),
                PigmeeBlocks.PIGMEE_BUILDING_SLABS.get(color).get(), PigmeeBlocks.PIGMEE_FRAMED_BUILDING_SLABS.get(color).get());
    }
}

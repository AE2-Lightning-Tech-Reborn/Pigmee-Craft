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
        event.register(List.of(BlockTintSources.constant(DyeColor.CYAN.getTextureDiffuseColor()), BlockTintSources.constant(DyeColor.WHITE.getTextureDiffuseColor()), BlockTintSources.constant(DyeColor.PINK.getTextureDiffuseColor())),
                PigmeeBlocks.PIGMEE_ODD_DIMENSION.get(), PigmeeBlocks.PIGMEE_EVEN_DIMENSION.get(), PigmeeBlocks.PIGMEE_DIMENSION_RETURN.get());
        event.register(List.of(BlockTintSources.constant(DyeColor.PURPLE.getTextureDiffuseColor()), BlockTintSources.constant(DyeColor.WHITE.getTextureDiffuseColor()), BlockTintSources.constant(DyeColor.PINK.getTextureDiffuseColor()),
                BlockTintSources.constant(DyeColor.LIGHT_BLUE.getTextureDiffuseColor()), BlockTintSources.constant(DyeColor.YELLOW.getTextureDiffuseColor()), BlockTintSources.constant(DyeColor.LIME.getTextureDiffuseColor())), PigmeeBlocks.PIGMEE_CUSTOM_DIMENSION.get());
    }
}

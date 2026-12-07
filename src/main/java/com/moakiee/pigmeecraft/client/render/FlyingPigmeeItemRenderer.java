package com.moakiee.pigmeecraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Custom item renderer for Flying Pigmee so wings flap smoothly in hand, dropped, and while worn on head. */
final class FlyingPigmeeItemRenderer extends BlockEntityWithoutLevelRenderer {
    FlyingPigmeeItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet entityModels) {
        super(dispatcher, entityModels);
    }

    @Override
    public void renderByItem(
            ItemStack stack,
            ItemDisplayContext displayContext,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            int packedOverlay) {
        FlyingPigmeeRendererHelper.renderItem(displayContext, poseStack, buffers, packedLight, packedOverlay);
    }
}

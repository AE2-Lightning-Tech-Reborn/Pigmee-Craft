package com.moakiee.pigmeecraft.mixin.lt;

import net.minecraft.client.renderer.entity.LightningBoltRenderer;
import net.minecraft.client.renderer.entity.state.LightningBoltRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(LightningBoltRenderer.class)
public abstract class LightningBoltRendererMixin {
    @ModifyArgs(method = "lambda$submit$0", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/LightningBoltRenderer;quad(Lorg/joml/Matrix4fc;Lcom/mojang/blaze3d/vertex/VertexConsumer;FFIFFFFFFFZZZZ)V"), require = 4)
    private static void pigmeecraft$tintNaturalLightning(Args args, LightningBoltRenderState state,
            float[] xOffsets, float xOffset, float[] zOffsets, float zOffset,
            com.mojang.blaze3d.vertex.PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer vertices) {
        if (Boolean.TRUE.equals(state.getRenderData(com.moakiee.pigmeecraft.integration.lt.LightningTechClientIntegration.LIGHTNING_TINT))) {
            args.set(7, 1.0F);
            args.set(8, 186 / 255.0F);
            args.set(9, 211 / 255.0F);
        }
    }
}

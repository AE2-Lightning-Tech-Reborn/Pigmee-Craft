package com.moakiee.pigmeecraft.mixin.lt;

import com.llamalad7.mixinextras.sugar.Local;
import com.moakiee.pigmeecraft.integration.lt.LightningTechClientIntegration;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.entity.LightningBoltRenderer;
import net.minecraft.client.renderer.entity.state.LightningBoltRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LightningBoltRenderer.class)
public abstract class LightningBoltRendererMixin {
    @ModifyVariable(method = "lambda$submit$0", at = @At("HEAD"), argsOnly = true)
    private static VertexConsumer pigmeecraft$tintNaturalLightning(
            VertexConsumer vertices,
            @Local(argsOnly = true) LightningBoltRenderState state
    ) {
        if (Boolean.TRUE.equals(state.getRenderData(LightningTechClientIntegration.LIGHTNING_TINT))) {
            return LightningTechClientIntegration.pinkLightning(vertices);
        }
        return vertices;
    }
}

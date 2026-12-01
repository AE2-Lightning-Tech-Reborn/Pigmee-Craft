package com.moakiee.pigmeecraft.mixin.lt;


import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LightningBoltRenderer;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.joml.Matrix4f;

@Mixin(LightningBoltRenderer.class)
public abstract class LightningBoltRendererMixin {
    @Unique
    private boolean pigmeecraft$tintedLightning;

    @Inject(method = "render(Lnet/minecraft/world/entity/LightningBolt;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"))
    private void pigmeecraft$checkPigmee(LightningBolt bolt, float yaw, float partialTick, PoseStack poseStack,
                                  MultiBufferSource buffers, int light, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        // Check equipment once per bolt render, not once per vertex or segment.
        pigmeecraft$tintedLightning = player != null
                && com.moakiee.pigmeecraft.integration.lt.LightningTechPigmeeFeatures.shouldTintLightning(player, bolt);
    }

    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LightningBolt;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LightningBoltRenderer;quad(Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/vertex/VertexConsumer;FFIFFFFFFFZZZZ)V"),
            require = 4)
    private void pigmeecraft$tintNaturalLightning(Matrix4f pose, VertexConsumer vertices, float startX, float startZ,
            int section, float endX, float endZ, float red, float green, float blue, float startWidth, float endWidth,
            boolean flipStartX, boolean flipStartZ, boolean flipEndX, boolean flipEndZ, Operation<Void> original) {
        if (pigmeecraft$tintedLightning) {
            red = 1.0F;
            green = 186 / 255.0F;
            blue = 211 / 255.0F;
        }
        original.call(pose, vertices, startX, startZ, section, endX, endZ, red, green, blue, startWidth, endWidth,
                flipStartX, flipStartZ, flipEndX, flipEndZ);
    }
}

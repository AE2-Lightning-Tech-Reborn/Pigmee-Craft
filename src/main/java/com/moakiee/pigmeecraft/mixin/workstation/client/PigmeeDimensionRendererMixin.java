package com.moakiee.pigmeecraft.mixin.workstation.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
abstract class PigmeeDimensionRendererMixin {
    @WrapMethod(method = "renderLevel")
    private void pigmeecraft$renderDimension(DeltaTracker delta, Operation<Void> original) {
        PigmeeControlScreen.renderDimension(() -> original.call(delta));
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;doEntityOutline()V"))
    private void pigmeecraft$dimensionOutline(LevelRenderer renderer, Operation<Void> original) {
        original.call(PigmeeControlScreen.viewRenderer(renderer));
    }

    @WrapOperation(method = "resize", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;resize(II)V"))
    private void pigmeecraft$resizeDimension(LevelRenderer renderer, int width, int height, Operation<Void> original) {
        original.call(renderer, width, height);
        var view = PigmeeControlScreen.viewRenderer(renderer);
        if (view != renderer) original.call(view, width, height);
    }
}

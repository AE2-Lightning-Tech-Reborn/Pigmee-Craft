package com.moakiee.pigmeecraft.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public abstract class PigmeeViewEffectsMixin {
    @WrapOperation(method = {"tickFov", "bobHurt", "bobView", "renderItemInHand"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getCameraEntity()Lnet/minecraft/world/entity/Entity;"))
    private Entity pigmeecraft$viewSubject(Minecraft mc, Operation<Entity> original) { return PigmeeControlScreen.renderView(original.call(mc)); }
}

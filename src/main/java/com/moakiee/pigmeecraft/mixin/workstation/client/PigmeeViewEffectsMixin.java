package com.moakiee.pigmeecraft.mixin.workstation.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public abstract class PigmeeViewEffectsMixin {
    @WrapOperation(method = {"bobHurt", "bobView", "renderItemInHand", "pick"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getCameraEntity()Lnet/minecraft/world/entity/Entity;"))
    private Entity pigmeecraft$viewSubject(Minecraft mc, Operation<Entity> original) {
        return PigmeeControlScreen.renderView(original.call(mc));
    }

    @WrapOperation(method = "pick",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;player:Lnet/minecraft/client/player/LocalPlayer;"))
    private LocalPlayer pigmeecraft$pickRanges(Minecraft mc, Operation<LocalPlayer> original) {
        return PigmeeControlScreen.renderPlayer(original.call(mc));
    }

    @WrapOperation(method = "tickFov",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getCameraEntity()Lnet/minecraft/world/entity/Entity;"))
    private Entity pigmeecraft$fovSubject(Minecraft mc, Operation<Entity> original) {
        var entity = original.call(mc);
        return entity == mc.player ? PigmeeControlScreen.renderPlayer(mc.player) : entity;
    }
}

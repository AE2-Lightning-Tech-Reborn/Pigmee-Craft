package com.moakiee.pigmeecraft.mixin.core.flight.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moakiee.pigmeecraft.item.PigmeeFlightSpeed;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
public abstract class PigmeeVerticalFlightSpeedMixin {
    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Abilities;getFlyingSpeed()F"))
    private float pigmeecraft$quarterVerticalSpeed(float speed) {
        return PigmeeFlightSpeed.scale((LocalPlayer) (Object) this, speed);
    }
}

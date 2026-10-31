package com.moakiee.pigmeetech.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moakiee.pigmeetech.item.PigmeeFlightSpeed;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
public abstract class PigmeeVerticalFlightSpeedMixin {
    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Abilities;getFlyingSpeed()F"))
    private float pigmeetech$quarterVerticalSpeed(float speed) {
        return PigmeeFlightSpeed.scale((LocalPlayer) (Object) this, speed);
    }
}

package com.moakiee.pigmeecraft.mixin.core.flight;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.moakiee.pigmeecraft.item.PigmeeFlightSpeed;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public abstract class PigmeeFlightSpeedMixin {
    @ModifyReturnValue(method = "getFlyingSpeed", at = @At("RETURN"))
    private float pigmeecraft$quarterHorizontalSpeed(float speed) {
        return PigmeeFlightSpeed.scale((Player) (Object) this, speed);
    }
}

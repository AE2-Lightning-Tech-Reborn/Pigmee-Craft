package com.moakiee.pigmeecraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensions;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
public abstract class PigmeeDimensionDaytimeMixin {
    @ModifyReturnValue(method = "isBrightOutside", at = @At("RETURN"))
    private boolean pigmeecraft$treatPigmeeAsDaytime(boolean original) {
        return original || PigmeeDimensions.isPigmee((Level) (Object) this);
    }

    @ModifyReturnValue(method = "canHaveWeather", at = @At("RETURN"))
    private boolean pigmeecraft$keepPigmeeClear(boolean original) {
        return original && !PigmeeDimensions.isPigmee((Level) (Object) this);
    }

    @ModifyReturnValue(method = "getDefaultClockTime", at = @At("RETURN"))
    private long pigmeecraft$fixPigmeeClockTime(long original) {
        return PigmeeDimensions.isPigmee((Level) (Object) this) ? PigmeeDimensions.FIXED_TIME : original;
    }
}

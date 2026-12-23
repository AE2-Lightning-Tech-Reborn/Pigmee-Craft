package com.moakiee.pigmeecraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensions;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
public abstract class PigmeeDimensionDaytimeMixin {
    @ModifyReturnValue(method = "isDay", at = @At("RETURN"))
    private boolean pigmeecraft$treatPigmeeAsDaytime(boolean original) {
        return original || PigmeeDimensions.isPigmee((Level) (Object) this);
    }
}

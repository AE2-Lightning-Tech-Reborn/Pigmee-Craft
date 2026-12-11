package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forge 1.20.1 lacks EntityTickEvent for non-living entities; tick marked homing arrows here. */
@Mixin(AbstractArrow.class)
public abstract class CursedHomingArrowMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void pigmeecraft$tickCursedHoming(CallbackInfo ci) {
        CataclysmRuntime.tickCursedHomingArrow((AbstractArrow) (Object) this);
    }
}

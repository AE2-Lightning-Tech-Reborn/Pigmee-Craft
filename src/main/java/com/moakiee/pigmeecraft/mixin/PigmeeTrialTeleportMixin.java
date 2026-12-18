package com.moakiee.pigmeecraft.mixin;

import com.moakiee.pigmeecraft.event.PigmeeWingActivation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class PigmeeTrialTeleportMixin {
    @Inject(method = "snapTo(DDDFF)V", at = @At("HEAD"))
    private void pigmeecraft$interruptWingTrial(CallbackInfo ci) {
        PigmeeWingActivation.onRelocated((Entity) (Object) this);
    }
}

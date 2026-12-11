package com.moakiee.pigmeecraft.mixin.core.flight;

import com.moakiee.pigmeecraft.event.PigmeeWingActivation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class PigmeeTrialTeleportMixin {
    // Vanilla commands, relative teleports and dimension changes all relocate through moveTo.
    // absMoveTo is also exposed for explicit absolute relocations by mods.
    @Inject(method = {"moveTo(DDDFF)V", "absMoveTo(DDD)V"}, at = @At("HEAD"))
    private void pigmeecraft$interruptWingTrial(CallbackInfo ci) {
        PigmeeWingActivation.onRelocated((Entity) (Object) this);
    }
}

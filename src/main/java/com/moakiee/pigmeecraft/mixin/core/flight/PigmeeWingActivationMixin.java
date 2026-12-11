package com.moakiee.pigmeecraft.mixin.core.flight;

import com.moakiee.pigmeecraft.event.PigmeeWingActivation;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class PigmeeWingActivationMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void pigmeecraft$beforeTick(CallbackInfo callback) {
        PigmeeWingActivation.beforeItemTick((ItemEntity) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void pigmeecraft$afterTick(CallbackInfo callback) {
        PigmeeWingActivation.onItemTick((ItemEntity) (Object) this);
    }
}

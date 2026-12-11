package com.moakiee.pigmeecraft.mixin.core.anvilcraft;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemEntity.class)
abstract class PigmeeItemEntityMixin {
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$protectTranscendentPigmee(DamageSource source, float amount,
            CallbackInfoReturnable<Boolean> callback) {
        ItemEntity item = (ItemEntity) (Object) this;
        if (PigmeeStackData.is(item.getItem(), Variant.TRANSCENDENT)
                && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_FIRE)
                        || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.FELL_OUT_OF_WORLD)
                        || source.is(DamageTypes.LIGHTNING_BOLT))) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void pigmeecraft$riseFromVoid(CallbackInfo callback) {
        ItemEntity item = (ItemEntity) (Object) this;
        double safeY = item.level().getMinBuildHeight() + 4;
        if (item.getY() < safeY && PigmeeStackData.is(item.getItem(), Variant.TRANSCENDENT)) {
            var motion = item.getDeltaMovement();
            item.setDeltaMovement(motion.x, Math.max(motion.y, 0.1 + (safeY - item.getY()) * 0.03), motion.z);
        }
    }
}

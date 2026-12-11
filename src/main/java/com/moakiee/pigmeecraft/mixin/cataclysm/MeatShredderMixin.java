package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.items.Meat_Shredder;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Meat_Shredder.class)
public abstract class MeatShredderMixin {
    @WrapOperation(
            method = "onUseTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean pigmeecraft$boostShredderSkillDamage(
            LivingEntity target, DamageSource source, float amount, Operation<Boolean> original,
            Level level, LivingEntity living) {
        if (CataclysmRuntime.wears(living, Variant.HARBINGER)) {
            amount *= CataclysmRuntime.MEAT_SHREDDER_SKILL_MULTIPLIER;
        }
        return original.call(target, source, amount);
    }
}

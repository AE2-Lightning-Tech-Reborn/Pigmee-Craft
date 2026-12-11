package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.Maledictus.Maledictus_Entity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Maledictus_Entity.class)
public abstract class MaledictusMixin {
    @WrapOperation(
            method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getMaxHealth()F"))
    private float pigmeecraft$fixedPercentHealthAiStep(LivingEntity target, Operation<Float> original) {
        return CataclysmRuntime.effectiveMaxHealthForBossPercentDamage(target, (Entity) (Object) this, Variant.MALEDICTUS, original.call(target));
    }

    @WrapOperation(
            method = {"ComboAreaAttack", "Grab", "ShieldSmashDamage", "Rushattack", "uppercut", "AreaAttack"},
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;getMaxHealth()F",
                    remap = true),
            remap = false)
    private float pigmeecraft$fixedPercentHealthSkills(LivingEntity target, Operation<Float> original) {
        return CataclysmRuntime.effectiveMaxHealthForBossPercentDamage(target, (Entity) (Object) this, Variant.MALEDICTUS, original.call(target));
    }
}

package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.Scylla.Scylla_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Scylla_Entity.class)
public abstract class ScyllaMixin {
    @Redirect(
            method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getMaxHealth()F"))
    private float pigmeecraft$fixedPercentHealthAiStep(LivingEntity target) {
        return CataclysmRuntime.effectiveMaxHealthForBossPercentDamage(target, (Entity) (Object) this, Variant.SCYLLA);
    }

    @Redirect(
            method = {"Whip", "SpinDamage", "AreaAttack"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getMaxHealth()F"),
            remap = false)
    private float pigmeecraft$fixedPercentHealthSkills(LivingEntity target) {
        return CataclysmRuntime.effectiveMaxHealthForBossPercentDamage(target, (Entity) (Object) this, Variant.SCYLLA);
    }
}

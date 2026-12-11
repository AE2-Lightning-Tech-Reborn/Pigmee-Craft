package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.Maledictus.Maledictus_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Maledictus_Entity.class)
public abstract class MaledictusMixin {
    @Redirect(
            method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getMaxHealth()F"))
    private float pigmeecraft$fixedPercentHealthAiStep(LivingEntity target) {
        return CataclysmRuntime.effectiveMaxHealthForBossPercentDamage(target, (Entity) (Object) this, Variant.MALEDICTUS);
    }

    @Redirect(
            method = {"ComboAreaAttack", "Grab", "ShieldSmashDamage", "Rushattack", "uppercut", "AreaAttack"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getMaxHealth()F"),
            remap = false)
    private float pigmeecraft$fixedPercentHealthSkills(LivingEntity target) {
        return CataclysmRuntime.effectiveMaxHealthForBossPercentDamage(target, (Entity) (Object) this, Variant.MALEDICTUS);
    }
}

package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.NewNetherite_Monstrosity.Netherite_Monstrosity_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Netherite_Monstrosity_Entity.class)
public abstract class NetheriteMonstrosityMixin {
    @Redirect(
            method = "EarthQuake",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getMaxHealth()F"),
            remap = false)
    private float pigmeecraft$fixedPercentHealth(LivingEntity target) {
        return CataclysmRuntime.effectiveMaxHealthForBossPercentDamage(target, (Entity) (Object) this, Variant.MONSTROSITY);
    }
}

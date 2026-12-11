package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.Scylla.Scylla_Entity;
import com.github.L_Ender.cataclysm.entity.effect.Lightning_Storm_Entity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import javax.annotation.Nullable;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Lightning_Storm_Entity.class)
public abstract class LightningStormMixin {
    @Shadow(remap = false)
    @Nullable
    public abstract LivingEntity getCaster();

    @WrapOperation(
            method = "damage",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;getMaxHealth()F",
                    remap = true),
            remap = false)
    private float pigmeecraft$fixedPercentHealth(LivingEntity target, Operation<Float> original) {
        LivingEntity caster = this.getCaster();
        if (caster instanceof Scylla_Entity) {
            return CataclysmRuntime.effectiveMaxHealthForBossPercentDamage(target, caster, Variant.SCYLLA, original.call(target));
        }
        return original.call(target);
    }
}

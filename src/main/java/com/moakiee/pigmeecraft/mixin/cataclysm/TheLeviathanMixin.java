package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.The_Leviathan_Entity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(The_Leviathan_Entity.class)
public abstract class TheLeviathanMixin {
    @WrapOperation(
            method = "hurt",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/L_Ender/cataclysm/entity/AnimationMonster/BossMonsters/The_Leviathan/The_Leviathan_Entity;canInFluidType(Lnet/neoforged/neoforge/fluids/FluidType;)Z",
                    remap = false))
    private boolean pigmeecraft$breakOutOfWaterImmunity(
            The_Leviathan_Entity instance, FluidType type, Operation<Boolean> original, DamageSource source) {
        return original.call(instance, type) || CataclysmRuntime.bypassesLeviathanWaterImmunity(instance, source);
    }
}

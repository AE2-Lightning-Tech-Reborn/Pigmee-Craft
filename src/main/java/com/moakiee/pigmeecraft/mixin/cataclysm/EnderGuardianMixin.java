package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.Ender_Guardian_Entity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Ender_Guardian_Entity.class)
public abstract class EnderGuardianMixin {
    @WrapOperation(
            method = "GravityPull",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V",
                    remap = true),
            remap = false)
    private void pigmeecraft$weakenBossPull(LivingEntity target, Vec3 newMovement, Operation<Void> original) {
        original.call(target, CataclysmRuntime.scaleSuctionMovement(target, newMovement));
    }
}

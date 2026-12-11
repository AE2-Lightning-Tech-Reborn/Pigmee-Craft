package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.Ender_Guardian_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Ender_Guardian_Entity.class)
public abstract class EnderGuardianMixin {
    @Redirect(
            method = "GravityPull",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"),
            remap = false)
    private void pigmeecraft$weakenBossPull(LivingEntity target, Vec3 newMovement) {
        if (CataclysmRuntime.wears(target, Variant.GUARDIAN)) {
            Vec3 oldMovement = target.getDeltaMovement();
            Vec3 pull = newMovement.subtract(oldMovement);
            target.setDeltaMovement(oldMovement.add(pull.scale(CataclysmRuntime.SUCTION_SCALE)));
            return;
        }
        target.setDeltaMovement(newMovement);
    }
}

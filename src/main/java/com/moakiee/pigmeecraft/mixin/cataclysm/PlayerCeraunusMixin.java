package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.projectile.Player_Ceraunus_Entity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player_Ceraunus_Entity.class)
public abstract class PlayerCeraunusMixin {
    @Unique
    private int pigmeecraft$pulledEntityId = -1;

    @Shadow(remap = false)
    public abstract boolean getReturn();

    @WrapOperation(
            method = "onHitEntity",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/L_Ender/cataclysm/entity/projectile/Player_Ceraunus_Entity;doKnockback(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)V",
                    remap = false))
    private void pigmeecraft$pullInsteadOfKnockback(
            Player_Ceraunus_Entity instance, LivingEntity target, DamageSource source, Operation<Void> original) {
        Entity ownerEntity = instance.getOwner();
        if (ownerEntity instanceof LivingEntity owner
                && CataclysmRuntime.wears(owner, Variant.SCYLLA)
                && CataclysmRuntime.canPullTarget(owner, target)) {
            if (!instance.level().isClientSide) {
                boolean finished = CataclysmRuntime.pullTargetStep(target, owner, instance, false);
                this.pigmeecraft$pulledEntityId = finished ? -1 : target.getId();
            }
            return;
        }
        original.call(instance, target, source);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void pigmeecraft$pullTrackedEntity(CallbackInfo ci) {
        Player_Ceraunus_Entity self = (Player_Ceraunus_Entity) (Object) this;
        if (self.level().isClientSide || !this.getReturn() || this.pigmeecraft$pulledEntityId == -1) {
            return;
        }
        Entity ownerEntity = self.getOwner();
        Entity pulled = self.level().getEntity(this.pigmeecraft$pulledEntityId);
        if (!(ownerEntity instanceof LivingEntity owner)
                || !(pulled instanceof LivingEntity target)
                || !CataclysmRuntime.canPullTarget(owner, target)) {
            this.pigmeecraft$pulledEntityId = -1;
            return;
        }
        boolean arriving = self.distanceTo(owner) < 3.5F;
        if (CataclysmRuntime.pullTargetStep(target, owner, self, arriving)) {
            this.pigmeecraft$pulledEntityId = -1;
        }
    }
}

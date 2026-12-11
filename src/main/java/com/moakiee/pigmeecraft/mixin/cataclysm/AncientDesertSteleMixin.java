package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.projectile.Ancient_Desert_Stele_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Ancient_Desert_Stele_Entity.class)
public abstract class AncientDesertSteleMixin {
    @Shadow(remap = false)
    @Final
    private Set<Integer> alreadyHit;

    @Shadow(remap = false)
    private int warmup;

    @Unique
    private boolean pigmeecraft$deflected;

    @Inject(method = "tick", at = @At("HEAD"))
    private void pigmeecraft$deflectNearWearer(CallbackInfo ci) {
        Ancient_Desert_Stele_Entity self = (Ancient_Desert_Stele_Entity) (Object) this;
        if (self.level().isClientSide || this.pigmeecraft$deflected) {
            return;
        }
        if (this.warmup > 4) {
            return;
        }
        LivingEntity deflector = CataclysmRuntime.findSteleDeflector(self);
        if (deflector != null) {
            this.pigmeecraft$deflected = true;
            this.alreadyHit.add(deflector.getId());
            CataclysmRuntime.deflectStele(self, deflector);
        }
    }

    @Inject(method = "canPierce", at = @At("RETURN"), cancellable = true, remap = false)
    private void pigmeecraft$skipWearerPierce(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
        Ancient_Desert_Stele_Entity self = (Ancient_Desert_Stele_Entity) (Object) this;
        if (CataclysmRuntime.shouldBlockSteleDamage(self, target)) {
            this.alreadyHit.add(target.getId());
            if (!this.pigmeecraft$deflected && target instanceof LivingEntity living) {
                this.pigmeecraft$deflected = true;
                CataclysmRuntime.deflectStele(self, living);
            }
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "hurtTarget", at = @At("HEAD"), cancellable = true, remap = false)
    private void pigmeecraft$blockWearerDamage(
            ServerLevel serverLevel, @Nullable LivingEntity shooter, Entity target, float amount, CallbackInfo ci) {
        Ancient_Desert_Stele_Entity self = (Ancient_Desert_Stele_Entity) (Object) this;
        if (CataclysmRuntime.shouldBlockSteleDamage(self, target)) {
            this.alreadyHit.add(target.getId());
            if (!this.pigmeecraft$deflected && target instanceof LivingEntity living) {
                this.pigmeecraft$deflected = true;
                CataclysmRuntime.deflectStele(self, living);
            }
            ci.cancel();
        }
    }
}

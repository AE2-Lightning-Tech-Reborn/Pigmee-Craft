package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.projectile.Ancient_Desert_Stele_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Ancient_Desert_Stele_Entity.class)
public abstract class AncientDesertSteleMixin {
    @Unique
    private boolean pigmeecraft$deflected;

    @Inject(method = "tick", at = @At("HEAD"))
    private void pigmeecraft$deflectNearWearer(CallbackInfo ci) {
        Ancient_Desert_Stele_Entity self = (Ancient_Desert_Stele_Entity) (Object) this;
        if (self.level().isClientSide || this.pigmeecraft$deflected) {
            return;
        }
        if (self.getWarmUp() > 4) {
            return;
        }
        LivingEntity deflector = CataclysmRuntime.findSteleDeflector(self);
        if (deflector != null) {
            this.pigmeecraft$deflected = true;
            CataclysmRuntime.deflectStele(self, deflector);
        }
    }

    @Inject(method = "onHitEntity", at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$blockWearerDamage(EntityHitResult result, CallbackInfo ci) {
        Ancient_Desert_Stele_Entity self = (Ancient_Desert_Stele_Entity) (Object) this;
        Entity target = result.getEntity();
        if (CataclysmRuntime.shouldBlockSteleDamage(self, target)) {
            if (!this.pigmeecraft$deflected && target instanceof LivingEntity living) {
                this.pigmeecraft$deflected = true;
                CataclysmRuntime.deflectStele(self, living);
            }
            ci.cancel();
        }
    }
}

package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.projectile.Sandstorm_Projectile;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPetSkills;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Sandstorm_Projectile.class)
public abstract class SandstormProjectileMixin {
    @Inject(method = "onHitEntity", at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$skipPetAllies(EntityHitResult result, CallbackInfo ci) {
        Sandstorm_Projectile self = (Sandstorm_Projectile) (Object) this;
        if (CataclysmPetSkills.isAllyOfPet(self.getOwner(), result.getEntity())) {
            ci.cancel();
        }
    }
}

package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.projectile.Phantom_Arrow_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Phantom_Arrow_Entity.class)
public abstract class PhantomArrowMixin {
    @Shadow(remap = false)
    @Nullable
    private Entity finalTarget;

    @Shadow(remap = false)
    @Nullable
    private UUID targetId;

    @Shadow(remap = false)
    private boolean stopSeeking;

    @Inject(
            method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V",
            at = @At("TAIL"),
            remap = false)
    private void pigmeecraft$preventBossLockOnSpawn(Level worldIn, LivingEntity shooter, LivingEntity target, CallbackInfo ci) {
        Phantom_Arrow_Entity self = (Phantom_Arrow_Entity) (Object) this;
        if (CataclysmRuntime.isBossHomingArrowBlocked(self, this.finalTarget)) {
            this.finalTarget = null;
            this.targetId = null;
            this.stopSeeking = true;
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void pigmeecraft$preventBossLockOnTick(CallbackInfo ci) {
        Phantom_Arrow_Entity self = (Phantom_Arrow_Entity) (Object) this;
        if (this.finalTarget != null && CataclysmRuntime.isBossHomingArrowBlocked(self, this.finalTarget)) {
            this.finalTarget = null;
            this.targetId = null;
            this.stopSeeking = true;
        }
    }
}

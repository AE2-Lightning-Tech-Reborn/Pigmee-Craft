package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.projectile.Lava_Bomb_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPetSkills;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Lava_Bomb_Entity.class)
public abstract class LavaBombMixin extends ThrowableProjectile {
    protected LavaBombMixin(EntityType<? extends ThrowableProjectile> type, Level level) {
        super(type, level);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (this.getPersistentData().getBoolean(CataclysmRuntime.TAG_PET_SKILL)
                && CataclysmPetSkills.isAllyOfPet(this.getOwner(), entity)) {
            return false;
        }
        return super.canHitEntity(entity);
    }

    @Inject(method = "doTerrainEffects", at = @At("HEAD"), cancellable = true, remap = false)
    private void pigmeecraft$preventPetLavaPlacement(CallbackInfo ci) {
        if (this.getPersistentData().getBoolean(CataclysmRuntime.TAG_PET_SKILL)) {
            this.discard();
            ci.cancel();
        }
    }
}

package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.Abyss_Orb_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPetSkills;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Abyss_Orb_Entity.class)
public abstract class AbyssOrbMixin {
    @Inject(method = "canHitEntity", at = @At("RETURN"), cancellable = true)
    private void pigmeecraft$skipPetAllies(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
        Abyss_Orb_Entity self = (Abyss_Orb_Entity) (Object) this;
        if (self.getPersistentData().getBoolean(CataclysmRuntime.TAG_PET_SKILL)
                && CataclysmPetSkills.isAllyOfPet(self.getOwner(), entity)) {
            cir.setReturnValue(false);
        }
    }
}

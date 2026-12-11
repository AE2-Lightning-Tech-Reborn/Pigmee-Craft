package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.Portal_Abyss_Blast_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPetSkills;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Portal_Abyss_Blast_Entity.class)
public abstract class PortalAbyssBlastMixin {
    @Shadow(remap = false)
    public LivingEntity caster;

    @Redirect(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean pigmeecraft$preventPetBeamBlockBreak(Level level, BlockPos pos, boolean dropBlock) {
        if (this.caster != null && CataclysmPetSkills.requiredVariantForPet(this.caster) != null) {
            return false;
        }
        return level.destroyBlock(pos, dropBlock);
    }
}

package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.The_Leviathan_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(The_Leviathan_Entity.class)
public abstract class TheLeviathanMixin {
    @Shadow(remap = false)
    private boolean canInFluidType(FluidType type) {
        throw new AssertionError();
    }

    @Redirect(
            method = "hurt",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/L_Ender/cataclysm/entity/AnimationMonster/BossMonsters/The_Leviathan/The_Leviathan_Entity;canInFluidType(Lnet/neoforged/neoforge/fluids/FluidType;)Z",
                    remap = false))
    private boolean pigmeecraft$breakOutOfWaterImmunity(
            The_Leviathan_Entity instance, FluidType type, DamageSource source, float damage) {
        if (CataclysmRuntime.bypassesLeviathanWaterImmunity(instance, source)) {
            return true;
        }
        return this.canInFluidType(type);
    }
}

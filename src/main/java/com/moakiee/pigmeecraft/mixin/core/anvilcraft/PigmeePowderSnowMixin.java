package com.moakiee.pigmeecraft.mixin.core.anvilcraft;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.PowderSnowBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PowderSnowBlock.class)
abstract class PigmeePowderSnowMixin {
    @ModifyReturnValue(method = "canEntityWalkOnPowderSnow", at = @At("RETURN"))
    private static boolean pigmeecraft$frostWalk(boolean original, Entity entity) {
        return original || entity instanceof LivingEntity living && AnvilPigmeeEffects.wearsFrost(living);
    }
}

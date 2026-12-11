package com.moakiee.pigmeecraft.mixin.core.anvilcraft;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeEffects;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
abstract class PigmeePlayerMixin {
    @ModifyExpressionValue(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D", ordinal = 0))
    private double pigmeecraft$unarmedDamage(double damage) {
        return damage + AnvilPigmeeEffects.unarmedAttackBonus((Player) (Object) this);
    }

    @ModifyVariable(method = "startAutoSpinAttack", at = @At("HEAD"), argsOnly = true)
    private float pigmeecraft$royalRiptide(float damage) {
        return AnvilPigmeeEffects.wearsRoyal((Player) (Object) this) ? damage + 4.0F : damage;
    }
}

package com.moakiee.pigmeecraft.mixin.core.anvilcraft;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeEffects;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PigmeePlayerMixin {
    @ModifyExpressionValue(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/world/entity/ai/attributes/Attribute;)D",
            ordinal = 0))
    private double pigmeecraft$pigmeeAttackDamage(double damage) {
        Player player = (Player) (Object) this;
        if (player.isAutoSpinAttack() && AnvilPigmeeEffects.wearsRoyal(player)) return damage + 4.0;
        return damage + AnvilPigmeeEffects.unarmedAttackBonus(player);
    }
}

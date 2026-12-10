package com.moakiee.pigmeecraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.moakiee.pigmeecraft.workstation.PigmeeServerPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
public abstract class PigmeeDropActionGuardMixin {
    @ModifyExpressionValue(method = "drop(Z)Z", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;onDroppedByPlayer(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean pigmeecraft$guardDrop(boolean allowed, @Local(ordinal = 0) ItemStack selected) {
        return allowed && (!((Object) this instanceof PigmeeServerPlayer actor)
                || actor.nativeActionCurrent() && actor.getInventory().getSelected() == selected);
    }
}

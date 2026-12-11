package com.moakiee.pigmeecraft.mixin.workstation;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moakiee.pigmeecraft.workstation.PigmeeServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public abstract class PigmeeEntityActionGuardMixin {
    @ModifyExpressionValue(method = "interactOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/common/ForgeHooks;onInteractEntity(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            remap = false))
    private InteractionResult pigmeecraft$guardEntityUse(InteractionResult result) {
        if ((Object) this instanceof PigmeeServerPlayer actor) {
            if (result != null) actor.denyEntityUse();
            if (!actor.nativeActionCurrent()) return InteractionResult.FAIL;
        }
        return result;
    }

    @ModifyExpressionValue(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/common/ForgeHooks;onPlayerAttackTarget(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)Z",
            remap = false))
    private boolean pigmeecraft$guardAttack(boolean allowed) {
        return allowed && (!((Object) this instanceof PigmeeServerPlayer actor) || actor.nativeActionCurrent());
    }
}

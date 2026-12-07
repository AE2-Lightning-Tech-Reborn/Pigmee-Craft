package com.moakiee.pigmeecraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moakiee.pigmeecraft.workstation.PigmeeServerPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;

/** Recheck a proxy action after all native protection listeners have returned. */
@Mixin(ServerPlayerGameMode.class)
public abstract class PigmeeNativeActionGuardMixin {
    @Shadow @Final protected ServerPlayer player;

    @ModifyExpressionValue(method = "useItemOn", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/common/CommonHooks;onRightClickBlock(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/neoforged/neoforge/event/entity/player/PlayerInteractEvent$RightClickBlock;"))
    private PlayerInteractEvent.RightClickBlock pigmeecraft$guardUse(PlayerInteractEvent.RightClickBlock event) {
        if (player instanceof PigmeeServerPlayer actor) {
            if (!actor.nativeActionCurrent()) { event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL); }
            if (event.isCanceled() || event.getUseItem() == TriState.FALSE) actor.denyBlockUse();
        }
        return event;
    }
}

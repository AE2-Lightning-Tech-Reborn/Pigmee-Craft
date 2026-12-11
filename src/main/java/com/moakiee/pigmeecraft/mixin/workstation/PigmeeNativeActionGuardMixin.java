package com.moakiee.pigmeecraft.mixin.workstation;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moakiee.pigmeecraft.workstation.PigmeeServerPlayer;
import com.moakiee.pigmeecraft.workstation.PigmeeMiningAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;

/** Recheck a proxy action after all native protection listeners have returned. */
@Mixin(ServerPlayerGameMode.class)
public abstract class PigmeeNativeActionGuardMixin implements PigmeeMiningAccess {
    @Shadow @Final protected ServerPlayer player;
    @Shadow protected ServerLevel level;
    @Shadow private boolean isDestroyingBlock;
    @Shadow private boolean hasDelayedDestroy;
    @Shadow private BlockPos destroyPos;
    @Shadow private BlockPos delayedDestroyPos;

    @Override public void pigmeecraft$cancelBreaking() {
        if (isDestroyingBlock) level.destroyBlockProgress(player.getId(), destroyPos, -1);
        if (hasDelayedDestroy) level.destroyBlockProgress(player.getId(), delayedDestroyPos, -1);
        isDestroyingBlock = false; hasDelayedDestroy = false;
    }

    @ModifyExpressionValue(method = "useItemOn", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/common/CommonHooks;onRightClickBlock(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/neoforged/neoforge/event/entity/player/PlayerInteractEvent$RightClickBlock;"))
    private PlayerInteractEvent.RightClickBlock pigmeecraft$guardUse(PlayerInteractEvent.RightClickBlock event) {
        if (player instanceof PigmeeServerPlayer actor) {
            if (!actor.nativeActionCurrent()) { event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL); }
            if (event.isCanceled() || event.getUseItem() == TriState.FALSE) actor.denyBlockUse();
        }
        return event;
    }

    @ModifyExpressionValue(method = "useItem", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/common/CommonHooks;onItemRightClick(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult pigmeecraft$guardItemUse(InteractionResult result) {
        return player instanceof PigmeeServerPlayer actor && !actor.nativeActionCurrent() ? InteractionResult.FAIL : result;
    }

    @ModifyExpressionValue(method = "handleBlockBreakAction", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/common/CommonHooks;onLeftClickBlock(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/network/protocol/game/ServerboundPlayerActionPacket$Action;)Lnet/neoforged/neoforge/event/entity/player/PlayerInteractEvent$LeftClickBlock;"))
    private PlayerInteractEvent.LeftClickBlock pigmeecraft$guardBreakStart(PlayerInteractEvent.LeftClickBlock event) {
        if (player instanceof PigmeeServerPlayer actor) {
            if (!actor.nativeActionCurrent() || event.getUseItem() == TriState.FALSE) event.setCanceled(true);
            if (event.isCanceled()) actor.denyBlockBreak();
        }
        return event;
    }

    @ModifyExpressionValue(method = "destroyBlock", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/common/CommonHooks;fireBlockBreak(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/GameType;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/neoforged/neoforge/event/level/BlockEvent$BreakEvent;"))
    private BlockEvent.BreakEvent pigmeecraft$guardBreakFinish(BlockEvent.BreakEvent event) {
        if (player instanceof PigmeeServerPlayer actor && !actor.nativeActionCurrent()) event.setCanceled(true);
        return event;
    }
}

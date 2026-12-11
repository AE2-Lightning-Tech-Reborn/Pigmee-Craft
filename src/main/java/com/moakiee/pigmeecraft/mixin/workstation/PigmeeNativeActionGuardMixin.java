package com.moakiee.pigmeecraft.mixin.workstation;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moakiee.pigmeecraft.workstation.PigmeeMiningAccess;
import com.moakiee.pigmeecraft.workstation.PigmeeServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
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
            target = "Lnet/minecraftforge/common/ForgeHooks;onRightClickBlock(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraftforge/event/entity/player/PlayerInteractEvent$RightClickBlock;",
            remap = false))
    private PlayerInteractEvent.RightClickBlock pigmeecraft$guardUse(PlayerInteractEvent.RightClickBlock event) {
        if (player instanceof PigmeeServerPlayer actor) {
            if (!actor.nativeActionCurrent()) { event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL); }
            if (event.isCanceled() || event.getUseItem() == Event.Result.DENY) actor.denyBlockUse();
        }
        return event;
    }

    @ModifyExpressionValue(method = "useItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/common/ForgeHooks;onItemRightClick(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            remap = false))
    private InteractionResult pigmeecraft$guardItemUse(InteractionResult result) {
        return player instanceof PigmeeServerPlayer actor && !actor.nativeActionCurrent() ? InteractionResult.FAIL : result;
    }

    @ModifyExpressionValue(method = "handleBlockBreakAction", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/common/ForgeHooks;onLeftClickBlock(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/network/protocol/game/ServerboundPlayerActionPacket$Action;)Lnet/minecraftforge/event/entity/player/PlayerInteractEvent$LeftClickBlock;",
            remap = false))
    private PlayerInteractEvent.LeftClickBlock pigmeecraft$guardBreakStart(PlayerInteractEvent.LeftClickBlock event) {
        if (player instanceof PigmeeServerPlayer actor) {
            if (!actor.nativeActionCurrent() || event.getUseItem() == Event.Result.DENY) event.setCanceled(true);
            if (event.isCanceled()) actor.denyBlockBreak();
        }
        return event;
    }

    @ModifyExpressionValue(method = "destroyBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/common/ForgeHooks;onBlockBreakEvent(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/GameType;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/BlockPos;)I",
            remap = false))
    private int pigmeecraft$guardBreakFinish(int exp) {
        if (player instanceof PigmeeServerPlayer actor && !actor.nativeActionCurrent()) return -1;
        return exp;
    }
}

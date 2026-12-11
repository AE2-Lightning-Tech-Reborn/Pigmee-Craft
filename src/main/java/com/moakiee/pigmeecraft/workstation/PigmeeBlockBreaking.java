package com.moakiee.pigmeecraft.workstation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Server-resolved mining target; completion and drops use the native game mode. */
final class PigmeeBlockBreaking {
    private final PigmeeServerPlayer actor;
    private BlockPos target;
    private Direction face;
    private BlockState state;
    private ItemStack tool;
    private int started;
    PigmeeBlockBreaking(PigmeeServerPlayer actor) { this.actor = actor; }
    boolean active() { return target != null; }

    String start(BlockHitResult hit) {
        var pos = hit.getBlockPos();
        if (pos.equals(target)) return "breaking";
        cancel();
        var level = actor.serverLevel();
        state = level.getBlockState(pos);
        if (state.isAir() || (!actor.isCreative() && state.getDestroySpeed(level, pos) < 0) || !level.mayInteract(actor, pos)
                || actor.blockActionRestricted(level, pos, actor.gameMode.getGameModeForPlayer())
                || !level.getWorldBorder().isWithinBounds(pos) || !actor.canInteractWithBlock(pos, 0)) return "blocked";
        tool = actor.getMainHandItem().copy();
        actor.gameMode.handleBlockBreakAction(pos, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                hit.getDirection(), level.getMaxBuildHeight(), 0);
        if (!actor.nativeActionCurrent() || actor.blockBreakDenied()) { cancel(); return "blocked"; }
        if (level.getBlockState(pos).isAir()) return "broken";
        target = pos.immutable(); face = hit.getDirection(); started = actor.server.getTickCount();
        actor.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        return "breaking";
    }

    String tick() {
        if (target == null) return null;
        var level = actor.serverLevel();
        var hit = PigmeeNativeActions.blockHit(actor, Math.min(6, actor.blockInteractionRange()));
        if (!actor.nativeActionCurrent() || hit == null || !target.equals(hit.getBlockPos())
                || !level.getBlockState(target).equals(state) || !ItemStack.matches(actor.getMainHandItem(), tool)
                || !actor.canInteractWithBlock(target, 0) || !level.mayInteract(actor, target)
                || !level.getWorldBorder().isWithinBounds(target)) { cancel(); return "blocked"; }
        int elapsed = actor.server.getTickCount() - started + 1;
        float progress = state.getDestroyProgress(actor, level, target) * elapsed;
        if (!Float.isFinite(progress) || progress < 0) { cancel(); return "blocked"; }
        if (progress < 1) return "breaking";
        var pos = target;
        actor.gameMode.handleBlockBreakAction(pos, ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,
                face, level.getMaxBuildHeight(), 0);
        cancel(); // No delayed native completion may survive release or a cancelled event.
        return level.getBlockState(pos).isAir() ? "broken" : "blocked";
    }

    void cancel() {
        target = null;
        ((PigmeeMiningAccess) actor.gameMode).pigmeecraft$cancelBreaking();
    }
}

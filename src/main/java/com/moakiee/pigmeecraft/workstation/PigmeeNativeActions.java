package com.moakiee.pigmeecraft.workstation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForgeMod;

/** Small native action surface. Targets and item stacks are resolved exclusively on the server. */
final class PigmeeNativeActions {
    static final int SELECT_SLOT = 0, USE_MAIN = 1, USE_OFF = 2, RELEASE_USE = 3, ATTACK = 4, START_BREAK = 5, STOP_BREAK = 6, OPEN_INVENTORY = 7, CLOSE_MENU = 8;
    static final int SWAP_HANDS = 9, DROP_ONE = 10, DROP_STACK = 11, OPEN_CREATIVE = 12, CATALOG_PREVIOUS = 13, CATALOG_NEXT = 14;
    private PigmeeNativeActions() {}

    static String perform(PigmeeServerPlayer actor, int action, int slot, java.util.function.BooleanSupplier current) {
        if (action == SELECT_SLOT) {
            actor.breaking.cancel();
            if (actor.getInventory().selected != slot && actor.getUsedItemHand() == InteractionHand.MAIN_HAND) actor.stopUsingItem();
            actor.getInventory().selected = slot;
            return "selected";
        }
        if (action == STOP_BREAK) { actor.breaking.cancel(); return "released"; }
        if (action == RELEASE_USE) { actor.releaseUsingItem(); return "released"; }
        if (action == PigmeeControlActionPacket.TOGGLE_FLIGHT) {
            if (PigmeePhaseFlight.available(actor)) return PigmeePhaseFlight.toggle(actor);
            boolean granted = actor.hasCreativeAuthority() || actor.getAttributeValue(NeoForgeMod.CREATIVE_FLIGHT) > 0;
            if (!granted || !actor.mayFly() || actor.isPassenger()) return "flight_unavailable";
            var abilities = actor.getAbilities();
            abilities.flying = !abilities.flying;
            if (abilities.flying && actor.isFallFlying()) actor.stopFallFlying();
            actor.onUpdateAbilities();
            return abilities.flying ? "flight_started" : "flight_stopped";
        }
        if (action == SWAP_HANDS) {
            actor.breaking.cancel();
            var event = net.neoforged.neoforge.common.CommonHooks.onLivingSwapHandItems(actor);
            if (event.isCanceled() || !current.getAsBoolean()) return "blocked";
            actor.setItemInHand(InteractionHand.OFF_HAND, event.getItemSwappedToOffHand());
            actor.setItemInHand(InteractionHand.MAIN_HAND, event.getItemSwappedToMainHand());
            actor.stopUsingItem();
            return "swapped";
        }
        if (action == DROP_ONE || action == DROP_STACK) {
            actor.breaking.cancel();
            return actor.drop(action == DROP_STACK) ? "dropped" : "blocked";
        }
        if (actor.isUsingItem()) return "busy";
        if (action != START_BREAK) actor.breaking.cancel();
        var level = actor.serverLevel();
        double reach = Math.min(6, action == ATTACK ? actor.entityInteractionRange()
                : Math.max(actor.entityInteractionRange(), actor.blockInteractionRange()));
        if (!Double.isFinite(reach) || reach <= 0) return "out_of_reach";
        var hit = blockHit(actor, reach);
        if (hit == null) return "unloaded";
        var from = actor.getEyePosition();
        var to = from.add(actor.getLookAngle().scale(reach));
        var target = ProjectileUtil.getEntityHitResult(actor, from, to,
                actor.getBoundingBox().expandTowards(to.subtract(from)).inflate(1),
                entity -> entity != actor && entity.isAlive() && !entity.isSpectator() && entity.isPickable(),
                Math.min(from.distanceToSqr(hit.getLocation()), Math.pow(Math.min(6, actor.entityInteractionRange()), 2)));
        if (action == ATTACK || action == START_BREAK) {
            if (target == null && action == START_BREAK && hit.getType() == HitResult.Type.BLOCK) return actor.breaking.start(hit);
            if (target == null || !(target.getEntity() instanceof LivingEntity) || !actor.canInteractWithEntity(target.getEntity().getBoundingBox(), 0)
                    || !level.getWorldBorder().isWithinBounds(target.getEntity().blockPosition())) return "no_target";
            actor.breaking.cancel();
            if (!actor.getMainHandItem().isItemEnabled(level.enabledFeatures())) return "blocked";
            if (actor.getAttackStrengthScale(0) < 1) return "cooldown";
            actor.attack(target.getEntity());
            actor.swing(InteractionHand.MAIN_HAND, true);
            return "attacked";
        }
        var hand = action == USE_OFF ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        var stack = actor.getItemInHand(hand);
        if (!stack.isItemEnabled(level.enabledFeatures())) return "blocked";
        InteractionResult result = InteractionResult.PASS;
        if (target != null) {
            if (!actor.canInteractWithEntity(target.getEntity().getBoundingBox(), 0)
                    || !level.getWorldBorder().isWithinBounds(target.getEntity().blockPosition())) return "blocked";
            return useEntity(actor, target.getEntity(), target.getLocation(), hand, current);
        }
        if (hit.getType() == HitResult.Type.BLOCK) {
            var pos = hit.getBlockPos();
            var adjacent = pos.relative(hit.getDirection());
            if (!actor.canInteractWithBlock(pos, 0) || !level.mayInteract(actor, pos)
                    || !level.mayInteract(actor, adjacent) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.getWorldBorder().isWithinBounds(adjacent) || level.isOutsideBuildHeight(pos)) return "blocked";
            result = actor.gameMode.useItemOn(actor, level, stack, hand, hit);
        }
        if (result == InteractionResult.PASS && !actor.blockUseDenied() && current.getAsBoolean()) {
            result = useItem(actor, hand);
        }
        return finish(actor, hand, result);
    }

    static String useEntity(PigmeeServerPlayer actor, net.minecraft.world.entity.Entity target,
            net.minecraft.world.phys.Vec3 hit, InteractionHand hand, java.util.function.BooleanSupplier current) {
        var relative = hit.subtract(target.position());
        var cancelled = net.neoforged.neoforge.common.CommonHooks.onInteractEntityAt(actor, target, relative, hand);
        if (!current.getAsBoolean() || target.isRemoved() || !target.isAlive()) return "blocked";
        if (cancelled != null) return finish(actor, hand, cancelled);
        var result = target.interactAt(actor, relative, hand);
        if (result == InteractionResult.PASS && current.getAsBoolean() && !target.isRemoved() && target.isAlive()) result = actor.interactOn(target, hand);
        if (result == InteractionResult.PASS && !actor.entityUseDenied() && current.getAsBoolean() && !target.isRemoved() && target.isAlive()) result = useItem(actor, hand);
        return finish(actor, hand, result);
    }

    static InteractionResult useItem(PigmeeServerPlayer actor, InteractionHand hand) {
        var stack = actor.getItemInHand(hand); var level = actor.serverLevel();
        return !stack.isEmpty() && stack.isItemEnabled(level.enabledFeatures())
                ? actor.gameMode.useItem(actor, level, stack, hand) : InteractionResult.PASS;
    }

    static net.minecraft.world.phys.BlockHitResult blockHit(PigmeeServerPlayer actor, double reach) {
        return blockHit(actor, actor.getLookAngle(), reach);
    }
    static net.minecraft.world.phys.BlockHitResult blockHit(PigmeeServerPlayer actor, net.minecraft.world.phys.Vec3 direction, double reach) {
        if (!Double.isFinite(reach) || reach <= 0) return null;
        var level = actor.serverLevel();
        var from = actor.getEyePosition(); var to = from.add(direction.scale(reach));
        // Clip/vanilla item code may ask for block states. Check the entire small footprint first.
        int minX = BlockPos.containing(Math.min(from.x, to.x) - 1, from.y, Math.min(from.z, to.z) - 1).getX() >> 4;
        int maxX = BlockPos.containing(Math.max(from.x, to.x) + 1, from.y, Math.max(from.z, to.z) + 1).getX() >> 4;
        int minZ = BlockPos.containing(from.x, from.y, Math.min(from.z, to.z) - 1).getZ() >> 4;
        int maxZ = BlockPos.containing(from.x, from.y, Math.max(from.z, to.z) + 1).getZ() >> 4;
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++)
            if (level.getChunkSource().getChunkNow(x, z) == null) return null;
        return level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, actor));
    }
    static String finish(PigmeeServerPlayer actor, InteractionHand hand, InteractionResult result) {
        if (result.shouldSwing()) actor.swing(hand, true);
        if (actor.containerMenu != actor.inventoryMenu) return "menu_opened";
        return result.consumesAction() ? "used" : "blocked";
    }
}

package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Explicit targets resolve to the same native actor, ray and protection callbacks as manual input. */
final class PigmeeTargetActions {
    record Outcome(String state, String nativeResult, JsonObject details) {}
    private PigmeeTargetActions() {}

    static Outcome execute(PigmeeServerPlayer actor, String operation, JsonObject request) {
        if (operation.equals("pigmee.use_item")) {
            var hand = hand(request);
            String mode = request.has("mode") ? PigmeeCommandDispatcher.text(request, "mode") : "start";
            if (mode.equals("release")) {
                actor.releaseUsingItem(); return outcome(actor.nativeActionCurrent() ? "COMPLETED" : "STALE_SESSION", "released");
            }
            if (!mode.equals("start")) return outcome("INVALID_REQUEST", "invalid_mode");
            if (actor.isUsingItem()) return outcome("BUSY", "busy");
            actor.breaking.cancel(); var before = actor.getItemInHand(hand).copy();
            String result = PigmeeNativeActions.finish(actor, hand, PigmeeNativeActions.useItem(actor, hand));
            var details = changes(before, actor.getItemInHand(hand));
            return new Outcome(!actor.nativeActionCurrent() ? "STALE_SESSION" : actor.isUsingItem() ? "RUNNING" : result.equals("used") ? "COMPLETED" : "BLOCKED", result, details);
        }
        if (!actor.level().dimension().location().toString().equals(PigmeeCommandDispatcher.text(request, "dimension"))) return outcome("WRONG_DIMENSION", "wrong_dimension");
        if (actor.isUsingItem()) return outcome("BUSY", "busy");
        if (operation.equals("pigmee.interact")) {
            String kind = PigmeeCommandDispatcher.text(request, "kind");
            if (kind.equals("entity")) return entity(actor, request);
            if (!kind.equals("block") && !kind.equals("ae2_part")) return outcome("UNSUPPORTED_TARGET", "unsupported_target");
        }
        return operation.equals("pigmee.interact_entity") ? entity(actor, request) : block(actor, operation, request);
    }

    private static Outcome block(PigmeeServerPlayer actor, String operation, JsonObject request) {
        var pos = new BlockPos(PigmeeCommandDispatcher.integer(request, "x", -30_000_000, 30_000_000),
                PigmeeCommandDispatcher.integer(request, "y", -20_000_000, 20_000_000), PigmeeCommandDispatcher.integer(request, "z", -30_000_000, 30_000_000));
        var face = Direction.byName(PigmeeCommandDispatcher.text(request, "face"));
        if (face == null) return outcome("INVALID_REQUEST", "invalid_face");
        var level = actor.serverLevel(); var adjacent = pos.relative(face);
        if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.getWorldBorder().isWithinBounds(adjacent)
                || !actor.canInteractWithBlock(pos, 0)) return outcome("OUT_OF_REACH", "out_of_reach");
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null
                || level.getChunkSource().getChunkNow(adjacent.getX() >> 4, adjacent.getZ() >> 4) == null) return outcome("UNLOADED_TARGET", "unloaded");
        var state = level.getBlockState(pos);
        if (request.has("expected_state") && !state.toString().equals(PigmeeCommandDispatcher.text(request, "expected_state"))) return outcome("STALE_STATE", "state_changed");
        double hitX = coordinate(request, "hit_x", .5 + face.getStepX() * .5);
        double hitY = coordinate(request, "hit_y", .5 + face.getStepY() * .5);
        double hitZ = coordinate(request, "hit_z", .5 + face.getStepZ() * .5);
        var point = new Vec3(pos.getX() + hitX, pos.getY() + hitY, pos.getZ() + hitZ);
        var direction = point.subtract(actor.getEyePosition()).normalize();
        var hit = PigmeeNativeActions.blockHit(actor, direction, Math.min(6, actor.blockInteractionRange()));
        if (hit == null) return outcome("UNLOADED_TARGET", "unloaded");
        if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos) || hit.getDirection() != face) return outcome("TARGET_OCCLUDED", "occluded");
        String kind = request.has("kind") ? PigmeeCommandDispatcher.text(request, "kind") : "block";
        if (kind.equals("ae2_part")) {
            if (!com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()) return outcome("AE2_UNAVAILABLE", "ae2_unavailable");
            if (operation.equals("pigmee.break")) return outcome("UNSUPPORTED_OPERATION", "use_native_part_tool");
            String validity = PigmeeAe2Operations.validatePartHit(actor, pos, PigmeeCommandDispatcher.text(request, "part_face"), hit.getLocation());
            if (!validity.equals("COMPLETED")) return outcome(validity, "part_target_mismatch");
        } else if (!kind.equals("block")) return outcome("UNSUPPORTED_TARGET", "unsupported_target");
        if (!level.mayInteract(actor, pos) || !level.mayInteract(actor, adjacent)) return outcome("BLOCKED", "protected");
        aim(actor, direction);
        if (operation.equals("pigmee.break")) {
            if (request.has("mode") && !PigmeeCommandDispatcher.text(request, "mode").equals("start")) return outcome("INVALID_REQUEST", "invalid_mode");
            String result = actor.breaking.start(hit);
            var details = new JsonObject(); details.addProperty("x", pos.getX()); details.addProperty("y", pos.getY()); details.addProperty("z", pos.getZ()); details.addProperty("state_before", state.toString());
            return new Outcome(result.equals("breaking") ? "RUNNING" : result.equals("broken") ? "COMPLETED" : "BLOCKED", result, details);
        }
        var hand = hand(request); var stack = actor.getItemInHand(hand);
        if (operation.equals("pigmee.place") && !(stack.getItem() instanceof BlockItem)
                && !(com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2() && PigmeeAe2Operations.isPartItem(stack))) {
            return outcome("INSUFFICIENT_ITEMS", "block_item_required");
        }
        if (!stack.isItemEnabled(level.enabledFeatures())) return outcome("BLOCKED", "item_disabled");
        var before = stack.copy(); var beforeAdjacent = level.getBlockState(adjacent);
        boolean sneaking = bool(request, "sneaking", false); actor.setShiftKeyDown(sneaking);
        String result;
        try {
            var nativeResult = actor.gameMode.useItemOn(actor, level, stack, hand, new BlockHitResult(hit.getLocation(), face, pos, hit.isInside()));
            if (operation.equals("pigmee.interact") && nativeResult == net.minecraft.world.InteractionResult.PASS && !actor.blockUseDenied() && actor.nativeActionCurrent()) nativeResult = PigmeeNativeActions.useItem(actor, hand);
            result = PigmeeNativeActions.finish(actor, hand, nativeResult);
        }
        finally { actor.setShiftKeyDown(false); }
        var details = changes(before, actor.getItemInHand(hand));
        details.addProperty("target_state", level.getBlockState(pos).toString()); details.addProperty("adjacent_state", level.getBlockState(adjacent).toString());
        boolean changed = !state.equals(level.getBlockState(pos)) || !beforeAdjacent.equals(level.getBlockState(adjacent));
        return new Outcome(!actor.nativeActionCurrent() ? "STALE_SESSION" : actor.isUsingItem() ? "RUNNING" : result.equals("used") || result.equals("menu_opened") || changed ? "COMPLETED" : "BLOCKED", result, details);
    }

    private static Outcome entity(PigmeeServerPlayer actor, JsonObject request) {
        var target = actor.serverLevel().getEntity(UUID.fromString(PigmeeCommandDispatcher.text(request, "entity_id")));
        if (target == null || target.isRemoved() || !target.isAlive() || target == actor || !target.isPickable()) return outcome("TARGET_CHANGED", "no_target");
        if (!actor.canInteractWithEntity(target.getBoundingBox(), 0) || !actor.level().getWorldBorder().isWithinBounds(target.blockPosition())) return outcome("OUT_OF_REACH", "out_of_reach");
        String mode = request.has("mode") ? PigmeeCommandDispatcher.text(request, "mode") : "use";
        if (!mode.equals("use") && !mode.equals("attack")) return outcome("INVALID_REQUEST", "invalid_mode");
        var bounds = target.getBoundingBox();
        var center = new Vec3(bounds.minX + coordinate(request, "hit_x", .5) * bounds.getXsize(), bounds.minY + coordinate(request, "hit_y", .5) * bounds.getYsize(), bounds.minZ + coordinate(request, "hit_z", .5) * bounds.getZsize());
        var from = actor.getEyePosition(); var direction = center.subtract(from).normalize();
        double reach = Math.min(6, actor.entityInteractionRange()); var block = PigmeeNativeActions.blockHit(actor, direction, reach);
        if (block == null) return outcome("UNLOADED_TARGET", "unloaded");
        var to = from.add(direction.scale(reach));
        var hit = ProjectileUtil.getEntityHitResult(actor, from, to, actor.getBoundingBox().expandTowards(to.subtract(from)).inflate(1),
                candidate -> candidate != actor && candidate.isAlive() && !candidate.isSpectator() && candidate.isPickable(), Math.min(from.distanceToSqr(block.getLocation()), reach * reach));
        if (hit == null || hit.getEntity() != target) return outcome("TARGET_OCCLUDED", "occluded");
        aim(actor, direction); actor.breaking.cancel(); var hand = hand(request); var before = actor.getItemInHand(hand).copy();
        String result;
        if (mode.equals("attack")) {
            if (!(target instanceof LivingEntity) || hand != InteractionHand.MAIN_HAND || !actor.getMainHandItem().isItemEnabled(actor.level().enabledFeatures())) return outcome("BLOCKED", "attack_unavailable");
            if (actor.getAttackStrengthScale(0) < 1) return outcome("BUSY", "cooldown");
            float health = ((LivingEntity) target).getHealth(); actor.attack(target);
            result = !actor.nativeActionCurrent() ? "blocked" : ((LivingEntity) target).getHealth() < health ? "attacked" : "blocked";
        } else {
            actor.setShiftKeyDown(bool(request, "sneaking", false));
            try { result = PigmeeNativeActions.useEntity(actor, target, hit.getLocation(), hand, actor::nativeActionCurrent); }
            finally { actor.setShiftKeyDown(false); }
        }
        var details = changes(before, actor.getItemInHand(hand)); details.addProperty("entity_id", target.getUUID().toString());
        return new Outcome(!actor.nativeActionCurrent() ? "STALE_SESSION" : actor.isUsingItem() ? "RUNNING" : result.equals("used") || result.equals("menu_opened") || result.equals("attacked") ? "COMPLETED" : "BLOCKED", result, details);
    }

    private static InteractionHand hand(JsonObject request) {
        String hand = request.has("hand") ? PigmeeCommandDispatcher.text(request, "hand") : "main";
        if (!hand.equals("main") && !hand.equals("off")) throw new IllegalArgumentException("hand");
        return hand.equals("main") ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }
    static boolean bool(JsonObject request, String key, boolean fallback) {
        if (!request.has(key)) return fallback;
        if (!request.get(key).isJsonPrimitive() || !request.get(key).getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException(key);
        return request.get(key).getAsBoolean();
    }
    private static double coordinate(JsonObject request, String key, double fallback) { return request.has(key) ? PigmeeCommandDispatcher.number(request, key, 0, 1) : fallback; }
    private static void aim(PigmeeServerPlayer actor, Vec3 direction) {
        actor.setYRot((float) Math.toDegrees(Math.atan2(-direction.x, direction.z))); actor.setYHeadRot(actor.getYRot());
        actor.setXRot((float) Math.toDegrees(-Math.asin(Math.max(-1, Math.min(1, direction.y)))));
    }
    private static JsonObject changes(ItemStack before, ItemStack after) {
        var result = new JsonObject(); result.add("hand_before", PigmeeCommandDispatcher.item(before)); result.add("hand_after", PigmeeCommandDispatcher.item(after)); return result;
    }
    private static Outcome outcome(String state, String result) { return new Outcome(state, result, new JsonObject()); }
}

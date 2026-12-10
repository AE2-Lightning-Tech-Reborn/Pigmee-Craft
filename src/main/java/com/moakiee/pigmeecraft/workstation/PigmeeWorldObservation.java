package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** Bounded snapshots of loaded, nearby world targets. Never acquires a chunk. */
final class PigmeeWorldObservation {
    private PigmeeWorldObservation() {}

    static JsonObject observe(PigmeeServerPlayer actor, JsonObject request) {
        int radius = request.has("radius") ? PigmeeCommandDispatcher.integer(request, "radius", 1, 8) : 3;
        int width = radius * 2 + 1, total = width * width * width;
        int offset = request.has("offset") ? PigmeeCommandDispatcher.integer(request, "offset", 0, total - 1) : 0;
        int entityOffset = request.has("entity_offset") ? PigmeeCommandDispatcher.integer(request, "entity_offset", 0, 4096) : 0;
        var response = PigmeeCommandDispatcher.result("COMPLETED");
        response.addProperty("dimension", actor.level().dimension().location().toString());
        response.addProperty("radius", radius);
        var inventory = new JsonArray();
        for (int i = 0; i < actor.getInventory().getContainerSize(); i++) inventory.add(PigmeeCommandDispatcher.item(actor.getInventory().getItem(i)));
        response.add("inventory", inventory);
        var blocks = new JsonArray();
        var center = actor.blockPosition();
        int index = 0;
        for (var mutable : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            if (index++ < offset) continue;
            if (blocks.size() == 32) { response.addProperty("next_offset", index - 1); break; }
            var block = position(actor, mutable, "block");
            if (!loaded(actor, mutable)) block.addProperty("status", "UNLOADED_TARGET");
            else {
                var state = actor.level().getBlockState(mutable);
                block.addProperty("state", state.toString());
                block.addProperty("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
                block.addProperty("signal_source", state.isSignalSource());
                block.addProperty("fluid", BuiltInRegistries.FLUID.getKey(state.getFluidState().getType()).toString());
            }
            blocks.add(block);
        }
        response.add("blocks", blocks);
        var entities = actor.serverLevel().getEntities(actor, new AABB(center).inflate(radius), entity -> !entity.isRemoved())
                .stream().sorted(Comparator.comparing(entity -> entity.getUUID().toString())).toList();
        var page = new JsonArray();
        for (int i = entityOffset; i < Math.min(entities.size(), entityOffset + 16); i++) page.add(entity(actor, entities.get(i)));
        response.add("entities", page);
        if (entityOffset + 16 < entities.size()) response.addProperty("next_entity_offset", entityOffset + 16);
        response.add("environment", environment(actor));
        response.add("supported_operations", PigmeeOperationDescriptions.worldOperations());
        return response;
    }

    static JsonObject inspect(PigmeeServerPlayer actor, JsonObject request) {
        if (!actor.level().dimension().location().toString().equals(PigmeeCommandDispatcher.text(request, "dimension"))) return PigmeeCommandDispatcher.result("WRONG_DIMENSION");
        String kind = PigmeeCommandDispatcher.text(request, "kind");
        if (kind.equals("entity")) {
            var target = actor.serverLevel().getEntity(UUID.fromString(PigmeeCommandDispatcher.text(request, "entity_id")));
            if (target == null || target.isRemoved()) return PigmeeCommandDispatcher.result("TARGET_CHANGED");
            if (actor.distanceToSqr(target) > 16 * 16 || !loaded(actor, target.blockPosition())) return PigmeeCommandDispatcher.result("OUT_OF_REACH");
            var response = PigmeeCommandDispatcher.result("COMPLETED"); response.add("target", entity(actor, target));
            response.add("supported_operations", PigmeeOperationDescriptions.entityOperations());
            // Player inventories require their own authorized menu rather than an entity NBT read.
            if (target instanceof Player && target != actor) response.addProperty("nbt_status", "PLAYER_MENU_REQUIRED");
            else { var data = new CompoundTag(); target.saveWithoutId(data); addNbt(response, data); }
            return response;
        }
        if (!kind.equals("block") && !kind.equals("ae2_part")) return PigmeeCommandDispatcher.result("UNSUPPORTED_TARGET");
        var pos = new BlockPos(PigmeeCommandDispatcher.integer(request, "x", -30_000_000, 30_000_000),
                PigmeeCommandDispatcher.integer(request, "y", -20_000_000, 20_000_000), PigmeeCommandDispatcher.integer(request, "z", -30_000_000, 30_000_000));
        if (!actor.level().getWorldBorder().isWithinBounds(pos) || actor.level().isOutsideBuildHeight(pos) || actor.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) > 16 * 16) return PigmeeCommandDispatcher.result("OUT_OF_REACH");
        if (!loaded(actor, pos)) return PigmeeCommandDispatcher.result("UNLOADED_TARGET");
        if (!actor.level().mayInteract(actor, pos)) return PigmeeCommandDispatcher.result("NO_CONTROL");
        if (kind.equals("ae2_part")) return com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()
                ? PigmeeAe2Operations.inspectPart(actor, pos, request) : PigmeeCommandDispatcher.result("AE2_UNAVAILABLE");
        // Native redstone reads touch the six neighboring blocks as well as the target.
        for (var side : Direction.values()) if (!loaded(actor, pos.relative(side))) return PigmeeCommandDispatcher.result("UNLOADED_TARGET");
        var response = PigmeeCommandDispatcher.result("COMPLETED");
        var state = actor.level().getBlockState(pos);
        var target = position(actor, pos, kind);
        target.addProperty("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        target.addProperty("state", state.toString());
        target.addProperty("destroy_speed", state.getDestroySpeed(actor.level(), pos));
        target.addProperty("powered", actor.level().hasNeighborSignal(pos));
        var signals = new JsonObject();
        for (var side : Direction.values()) signals.addProperty(side.getSerializedName(), actor.level().getSignal(pos, side));
        target.add("signals", signals);
        var fluid = state.getFluidState();
        target.addProperty("fluid", BuiltInRegistries.FLUID.getKey(fluid.getType()).toString());
        target.addProperty("fluid_amount", fluid.getAmount());
        var blockEntity = actor.level().getBlockEntity(pos);
        if (blockEntity != null) {
            target.addProperty("block_entity", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType()).toString());
            addNbt(response, blockEntity.saveWithFullMetadata(actor.registryAccess()));
        }
        target.add("supported_operations", PigmeeOperationDescriptions.worldOperations());
        response.add("target", target); return response;
    }

    private static boolean loaded(PigmeeServerPlayer actor, BlockPos pos) {
        return actor.serverLevel().getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    private static JsonObject position(PigmeeServerPlayer actor, BlockPos pos, String kind) {
        var result = new JsonObject(); result.addProperty("kind", kind);
        result.addProperty("dimension", actor.level().dimension().location().toString());
        result.addProperty("x", pos.getX()); result.addProperty("y", pos.getY()); result.addProperty("z", pos.getZ()); return result;
    }

    private static JsonObject entity(PigmeeServerPlayer actor, Entity entity) {
        var result = position(actor, entity.blockPosition(), "entity");
        result.addProperty("entity_id", entity.getUUID().toString());
        result.addProperty("type", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        result.addProperty("name", entity.getName().getString().substring(0, Math.min(entity.getName().getString().length(), 128)));
        result.addProperty("x", entity.getX()); result.addProperty("y", entity.getY()); result.addProperty("z", entity.getZ());
        result.addProperty("alive", entity.isAlive()); result.addProperty("distance", actor.distanceTo(entity));
        if (entity instanceof LivingEntity living) result.addProperty("health", living.getHealth());
        if (entity instanceof ItemEntity item) result.add("item", PigmeeCommandDispatcher.item(item.getItem()));
        var operations = new JsonArray(); operations.add("pigmee.inspect"); operations.add("pigmee.interact_entity"); operations.add("pigmee.use_item");
        result.add("supported_operations", operations); return result;
    }

    private static JsonObject environment(PigmeeServerPlayer actor) {
        var result = new JsonObject(); var level = actor.serverLevel(); var pos = actor.blockPosition();
        result.addProperty("game_time", level.getGameTime()); result.addProperty("day_time", level.getDayTime());
        result.addProperty("raining", level.isRaining()); result.addProperty("thundering", level.isThundering());
        result.addProperty("biome", level.getBiome(pos).unwrapKey().map(key -> key.location().toString()).orElse("unregistered"));
        result.addProperty("block_light", level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos));
        result.addProperty("sky_light", level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos));
        return result;
    }

    static void addNbt(JsonObject response, CompoundTag data) {
        var budget = new NbtBudget(); response.add("nbt", budget.read(data, 0)); response.addProperty("nbt_truncated", budget.truncated);
    }

    private static final class NbtBudget {
        int remaining = 4096, nodes = 256; boolean truncated;
        JsonElement read(Tag tag, int depth) {
            if (--nodes < 0 || remaining < 32 || depth > 8) { truncated = true; return new JsonPrimitive("<truncated>"); }
            remaining -= 16;
            if (tag instanceof CompoundTag compound) {
                var object = new JsonObject(); int count = 0;
                for (String key : compound.getAllKeys().stream().sorted().toList()) {
                    if (++count > 32 || remaining < 32 || nodes < 0) { truncated = true; break; }
                    remaining -= key.length() * 6;
                    if (key.length() > 128) { truncated = true; continue; }
                    object.add(key, read(compound.get(key), depth + 1));
                }
                return object;
            }
            if (tag instanceof ListTag list) {
                var array = new JsonArray(); for (int i = 0; i < Math.min(list.size(), 16); i++) array.add(read(list.get(i), depth + 1));
                truncated |= list.size() > 16; return array;
            }
            if (tag instanceof net.minecraft.nbt.NumericTag numeric) {
                if (!Double.isFinite(numeric.getAsDouble())) { truncated = true; return new JsonPrimitive("<non-finite>"); }
                return new JsonPrimitive(numeric.getAsNumber());
            }
            if (tag instanceof net.minecraft.nbt.ByteArrayTag array) return array(array.getAsByteArray());
            if (tag instanceof net.minecraft.nbt.IntArrayTag array) return array(array.getAsIntArray());
            if (tag instanceof net.minecraft.nbt.LongArrayTag array) return array(array.getAsLongArray());
            String value = tag.getAsString(); int length = Math.min(256, Math.min(value.length(), Math.max(0, remaining / 6)));
            truncated |= value.length() > length; remaining -= length * 6; return new JsonPrimitive(value.substring(0, length));
        }
        JsonArray array(Object values) {
            var result = new JsonArray(); int length = java.lang.reflect.Array.getLength(values);
            for (int i = 0; i < Math.min(length, 16); i++) { remaining -= 24; result.add((Number) java.lang.reflect.Array.get(values, i)); }
            truncated |= length > 16; return result;
        }
    }
}

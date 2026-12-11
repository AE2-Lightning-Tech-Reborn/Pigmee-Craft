package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.UUID;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;

/** Read the live body or its saved state without activating a parked identity. */
final class PigmeeStatusQueries {
    static JsonObject describe(PigmeeActorManager manager, UUID id) {
        var record = manager.store.records.get(id); var actor = manager.active(id); var result = new JsonObject();
        result.addProperty("actor_id", id.toString()); result.addProperty("owner_id", record.owner.toString());
        result.addProperty("variant", record.variant.name()); result.addProperty("state", record.state.name()); result.addProperty("diagnostic", record.diagnostic);
        var data = record.playerData;
        Component name = actor == null ? Component.literal("[Pigmee_" + id.toString().substring(0, 6) + "]") : actor.getCustomName() == null ? actor.getDisplayName() : actor.getCustomName();
        if (actor == null && data.contains("CustomName", Tag.TAG_STRING)) {
            var saved = Component.Serializer.fromJson(data.getString("CustomName"), manager.server().registryAccess()); if (saved != null) name = saved;
        }
        result.addProperty("name", name.getString());
        result.addProperty("game_mode", actor != null ? actor.gameMode.getGameModeForPlayer().getName()
                : data.contains("playerGameType", Tag.TAG_ANY_NUMERIC) ? GameType.byId(data.getInt("playerGameType")).getName() : "unknown");
        result.addProperty("state_source", actor == null ? "saved_body" : "live_body");
        var loading = new JsonObject(); loading.addProperty("active", actor != null); loading.addProperty("body_ticks", actor == null ? 0 : actor.bodyTicks());
        loading.addProperty("current_chunk_loaded", actor != null && actor.serverLevel().hasChunkAt(actor.blockPosition())); result.add("loading", loading);
        if (actor != null) {
            result.addProperty("health", actor.getHealth()); result.addProperty("dimension", actor.level().dimension().location().toString()); position(result, actor.getX(), actor.getY(), actor.getZ());
            result.addProperty("eye_height", actor.getEyeHeight()); result.addProperty("yaw", actor.getYRot()); result.addProperty("pitch", actor.getXRot());
            result.addProperty("block_reach", Math.min(6, actor.blockInteractionRange())); result.addProperty("entity_reach", Math.min(6, actor.entityInteractionRange()));
            result.addProperty("flying", actor.getAbilities().flying); result.addProperty("phase_flight", actor.hasIntrinsicPhaseFlight());
        } else {
            result.addProperty("health", data.getFloat("Health")); result.addProperty("dimension", data.getString("Dimension"));
            var pos = data.getList("Pos", Tag.TAG_DOUBLE); if (pos.size() == 3) position(result, pos.getDouble(0), pos.getDouble(1), pos.getDouble(2));
        }
        var abilities = new JsonObject(); var savedAbilities = data.getCompound("abilities");
        abilities.addProperty("invulnerable", actor == null ? savedAbilities.getBoolean("invulnerable") : actor.getAbilities().invulnerable);
        abilities.addProperty("may_fly", actor == null ? savedAbilities.getBoolean("mayfly") : actor.getAbilities().mayfly);
        abilities.addProperty("flying", actor == null ? savedAbilities.getBoolean("flying") : actor.getAbilities().flying);
        abilities.addProperty("instant_build", actor == null ? savedAbilities.getBoolean("instabuild") : actor.getAbilities().instabuild);
        abilities.addProperty("may_build", actor == null ? savedAbilities.getBoolean("mayBuild") : actor.getAbilities().mayBuild); result.add("abilities", abilities);
        if (record.death != null) {
            var death = record.death;
            result.add("death", deathJson(death));
            result.addProperty("death_message", death.message().getString());
        }
        return result;
    }

    static JsonObject deathJson(PigmeeDeathRecord death) {
        var event = new JsonObject();
        event.addProperty("event_id", death.eventId().toString());
        event.addProperty("actor_id", death.actorId().toString());
        event.addProperty("owner_id", death.ownerId().toString());
        event.addProperty("variant", death.variant().name());
        event.addProperty("name", death.name().getString());
        event.addProperty("owner_name", death.ownerName());
        event.addProperty("dimension", death.dimension().toString());
        position(event, death.exactPosition().x, death.exactPosition().y, death.exactPosition().z);
        event.addProperty("reason", death.reason().getString());
        event.addProperty("game_time", death.gameTime());
        return event;
    }
    private static void position(JsonObject result, double x, double y, double z) {
        result.addProperty("x", x); result.addProperty("y", y); result.addProperty("z", z);
        var block = net.minecraft.core.BlockPos.containing(x, y, z); var position = new JsonObject(); position.addProperty("x", block.getX()); position.addProperty("y", block.getY()); position.addProperty("z", block.getZ()); result.add("block_position", position);
    }
}

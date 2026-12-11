package com.moakiee.pigmeecraft.migration;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.resources.ResourceLocation;

/** Migrates loaded advancement JSON before vanilla discards unrecognized advancement IDs. */
public final class LegacyProgressMigration {
    private LegacyProgressMigration() {}

    public static JsonElement migrate(JsonElement input) {
        if (!input.isJsonObject()) return input;
        JsonObject loaded = input.getAsJsonObject();
        JsonObject result = null;
        for (String oldKey : loaded.keySet()) {
            ResourceLocation id = ResourceLocation.tryParse(oldKey);
            if (id == null) continue;
            String newKey = LegacyPigmeeIds.advancementId(id).toString();
            if (oldKey.equals(newKey)) continue;
            if (result == null) result = loaded.deepCopy();
            JsonElement oldProgress = result.remove(oldKey);
            if (!result.has(newKey)) {
                result.add(newKey, oldProgress);
            } else if (oldProgress.isJsonObject() && result.get(newKey).isJsonObject()) {
                merge(result.getAsJsonObject(newKey), oldProgress.getAsJsonObject());
            }
        }
        return result == null ? input : result;
    }

    private static void merge(JsonObject target, JsonObject source) {
        for (var entry : source.entrySet()) {
            if (!target.has(entry.getKey())) {
                target.add(entry.getKey(), entry.getValue().deepCopy());
            } else if (entry.getValue().isJsonObject()
                    && target.get(entry.getKey()).isJsonObject()) {
                merge(target.getAsJsonObject(entry.getKey()), entry.getValue().getAsJsonObject());
            } else if (entry.getKey().equals("done")
                    && entry.getValue().isJsonPrimitive()
                    && entry.getValue().getAsJsonPrimitive().isBoolean()
                    && entry.getValue().getAsBoolean()) {
                target.addProperty("done", true);
            }
        }
    }
}

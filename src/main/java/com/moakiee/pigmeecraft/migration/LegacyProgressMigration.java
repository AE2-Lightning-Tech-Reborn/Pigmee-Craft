package com.moakiee.pigmeecraft.migration;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Map;
import java.util.stream.Collectors;

/** Migrates loaded advancement JSON before vanilla discards unrecognized advancement IDs. */
public final class LegacyProgressMigration {
    private static final Map<String, String> ADVANCEMENT_IDS = LegacyPigmeeIds.advancementPaths().stream()
            .collect(Collectors.toUnmodifiableMap(path -> "ae2lt:" + path, path -> "pigmeecraft:" + path));

    private LegacyProgressMigration() {}

    public static JsonElement migrate(JsonElement input) {
        if (!input.isJsonObject()) return input;
        JsonObject original = input.getAsJsonObject();
        JsonObject result = original;
        for (var mapping : ADVANCEMENT_IDS.entrySet()) {
            if (!original.has(mapping.getKey())) continue;
            if (result == original) result = original.deepCopy();
            String newKey = mapping.getValue();
            JsonElement oldProgress = result.remove(mapping.getKey());
            if (!result.has(newKey)) {
                result.add(newKey, oldProgress);
            } else if (oldProgress.isJsonObject() && result.get(newKey).isJsonObject()) {
                merge(result.getAsJsonObject(newKey), oldProgress.getAsJsonObject());
            }
        }
        return result;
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

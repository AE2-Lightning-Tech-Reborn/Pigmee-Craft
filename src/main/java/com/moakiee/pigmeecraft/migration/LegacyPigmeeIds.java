package com.moakiee.pigmeecraft.migration;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.registry.*;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Exact aliases for the extracted LT content, defined by the migration manifest. */
public final class LegacyPigmeeIds {
    private static final Map<String, Set<String>> PATHS = loadPaths();

    private LegacyPigmeeIds() {}

    private static Map<String, Set<String>> loadPaths() {
        try (var stream = LegacyPigmeeIds.class.getResourceAsStream("/pigmeecraft-migration.json")) {
            if (stream == null) throw new IllegalStateException("Missing Pigmee migration manifest");
            var manifest = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            var paths = new HashMap<String, Set<String>>();
            for (String key : List.of("registry_paths", "advancement_paths", "recipe_paths")) {
                var entries = new HashSet<String>();
                for (var entry : manifest.getAsJsonArray(key)) {
                    if (!entries.add(entry.getAsString())) {
                        throw new IllegalStateException("Duplicate Pigmee migration path in " + key + ": " + entry);
                    }
                }
                paths.put(key, Set.copyOf(entries));
            }
            return Map.copyOf(paths);
        } catch (IOException error) {
            throw new IllegalStateException("Could not read Pigmee migration manifest", error);
        }
    }

    public static void registerAliases() {
        // The template now belongs to the dimension. All entrances retain the same block entity and item data.
        for (String path : List.of("pigmee_odd_dimension", "pigmee_even_dimension", "pigmee_custom_dimension")) {
            var oldId = ResourceLocation.fromNamespaceAndPath(PigmeeCraft.MODID, path);
            PigmeeBlocks.BLOCKS.addAlias(oldId, PigmeeBlocks.PIGMEE_DIMENSION.getId());
            PigmeeItems.ITEMS.addAlias(oldId, PigmeeBlocks.PIGMEE_DIMENSION.getId());
        }
        alias(PigmeeBlocks.BLOCKS);
        alias(PigmeeItems.ITEMS);
        alias(PigmeeBlockEntities.BLOCK_ENTITY_TYPES);
        alias(PigmeeEntities.ENTITY_TYPES);
        alias(PigmeeMenuTypes.MENU_TYPES);
        alias(PigmeeRecipeTypes.RECIPE_SERIALIZERS);
        alias(PigmeeCraft.CREATIVE_MODE_TABS);
    }

    private static void alias(DeferredRegister<?> register) {
        for (var entry : register.getEntries()) {
            // Addons can introduce new entries; only extracted content had an old LT identity.
            if (!PATHS.get("registry_paths").contains(entry.getId().getPath())
                    && !entry.getId().getPath().equals("pigmee")) continue;
            register.addAlias(
                    ResourceLocation.fromNamespaceAndPath("ae2lt", entry.getId().getPath()),
                    entry.getId());
        }
    }

    public static ResourceLocation registryId(ResourceLocation id) {
        return remap(id, PATHS.get("registry_paths"));
    }

    public static ResourceLocation advancementId(ResourceLocation id) {
        return remap(id, PATHS.get("advancement_paths"));
    }

    public static ResourceLocation recipeId(ResourceLocation id) {
        return remap(id, PATHS.get("recipe_paths"));
    }

    private static ResourceLocation remap(ResourceLocation id, Set<String> paths) {
        return id.getNamespace().equals("ae2lt") && paths.contains(id.getPath())
                ? ResourceLocation.fromNamespaceAndPath("pigmeecraft", id.getPath())
                : id;
    }
}

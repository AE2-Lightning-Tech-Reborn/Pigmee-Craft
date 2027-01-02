package com.moakiee.pigmeecraft.migration;

import com.moakiee.pigmeecraft.PigmeeCraft;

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
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.registries.MissingMappingsEvent;
import net.minecraftforge.common.MinecraftForge;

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

    public static void registerMissingMappingHandler() {
        MinecraftForge.EVENT_BUS.addListener(LegacyPigmeeIds::remapMissingMappings);
    }

    public static void registerDimensionAliases(net.minecraftforge.registries.RegisterEvent event) {
        if (!event.getRegistryKey().equals(net.minecraft.core.registries.Registries.BLOCK)
                && !event.getRegistryKey().equals(net.minecraft.core.registries.Registries.ITEM)) return;
        if (event.getForgeRegistry() instanceof net.minecraftforge.registries.ForgeRegistry<?> registry) {
            var target = new ResourceLocation(PigmeeCraft.MODID, "pigmee_dimension");
            for (String name : List.of("pigmee_odd_dimension", "pigmee_even_dimension", "pigmee_custom_dimension")) {
                registry.addAlias(new ResourceLocation(PigmeeCraft.MODID, name), target);
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void remapMissingMappings(MissingMappingsEvent event) {
        ResourceKey registryKey = event.getRegistry().getRegistryKey();
        for (Object value : event.getAllMappings(registryKey)) {
            MissingMappingsEvent.Mapping<?> mapping = (MissingMappingsEvent.Mapping<?>) value;
            ResourceLocation oldId = mapping.getKey();
            if ((oldId.getNamespace().equals(PigmeeCraft.MODID) || oldId.getNamespace().equals("ae2lt"))
                    && List.of("pigmee_odd_dimension", "pigmee_even_dimension", "pigmee_custom_dimension").contains(oldId.getPath())) {
                var dimensionId = new ResourceLocation(PigmeeCraft.MODID, "pigmee_dimension");
                if (event.getRegistry().containsKey(dimensionId)) remap(mapping, event.getRegistry().getValue(dimensionId));
                continue;
            }
            if (!oldId.getNamespace().equals("ae2lt")
                    || !PATHS.get("registry_paths").contains(oldId.getPath())) continue;
            var newId = new ResourceLocation(PigmeeCraft.MODID, oldId.getPath());
            if (event.getRegistry().containsKey(newId)) {
                remap(mapping, event.getRegistry().getValue(newId));
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void remap(MissingMappingsEvent.Mapping mapping, Object replacement) {
        mapping.remap(replacement);
    }

    public static ResourceLocation registryId(ResourceLocation id) {
        if ((id.getNamespace().equals(PigmeeCraft.MODID) || id.getNamespace().equals("ae2lt"))
                && List.of("pigmee_odd_dimension", "pigmee_even_dimension", "pigmee_custom_dimension").contains(id.getPath())) {
            return new ResourceLocation(PigmeeCraft.MODID, "pigmee_dimension");
        }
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
                ? new ResourceLocation("pigmeecraft", id.getPath())
                : id;
    }
}

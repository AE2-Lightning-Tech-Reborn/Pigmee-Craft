package com.moakiee.pigmeecraft.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.function.UnaryOperator;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class LegacyPigmeeIdsTest {
    @Test
    void preservesEveryHistoricalMapping() throws Exception {
        verify("registry_paths", 88, "cbf180e78f4cbd02b63bd670c0a7eea325073ae6ae757b045ac9644b89af7b9c",
                LegacyPigmeeIds::registryId);
        verify("advancement_paths", 91, "0f2c2e97bec828705647e8f2019151088d5045f140afe06f91a477e20af3350c",
                LegacyPigmeeIds::advancementId);
        verify("recipe_paths", 164, "8c63c2f28f28231a5546403c2541bdcd7029b2c71c5f7d3d9b12ac4f89c3c879",
                LegacyPigmeeIds::recipeId);
    }

    private static void verify(String key, int count, String fingerprint,
            UnaryOperator<ResourceLocation> remap) throws Exception {
        try (var stream = LegacyPigmeeIdsTest.class.getResourceAsStream("/pigmeecraft-migration.json")) {
            assertNotNull(stream);
            var manifest = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            var paths = new ArrayList<String>();
            for (var entry : manifest.getAsJsonArray(key)) {
                String path = entry.getAsString();
                paths.add(path);
                assertEquals(ResourceLocation.fromNamespaceAndPath("pigmeecraft", path),
                        remap.apply(ResourceLocation.fromNamespaceAndPath("ae2lt", path)), path);
                for (String namespace : new String[] {"pigmeecraft", "minecraft", "another_mod"}) {
                    var id = ResourceLocation.fromNamespaceAndPath(namespace, path);
                    assertEquals(id, remap.apply(id));
                }
            }
            assertEquals(count, paths.size(), key);
            paths.sort(String::compareTo);
            assertEquals(fingerprint, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(String.join("\n", paths).getBytes(StandardCharsets.UTF_8))), key);
        }
        for (String path : new String[] {"unrelated_content", "pigmee_running_wheel", "advanced_pigmee_storage_cell",
                "main/thunderstorm_generator", "main/observable_black_hole", "main/multidimensional_expansion"}) {
            var id = ResourceLocation.fromNamespaceAndPath("ae2lt", path);
            assertEquals(id, remap.apply(id));
        }
    }
}

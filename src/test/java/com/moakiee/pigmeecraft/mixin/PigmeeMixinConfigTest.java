package com.moakiee.pigmeecraft.mixin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class PigmeeMixinConfigTest {
    @Test
    void optionalConfigsRequireTheirTargetMods() throws Exception {
        var metadata = Path.of("src/main/templates/META-INF/neoforge.mods.toml");
        try (var reader = Files.newBufferedReader(metadata)) {
            List<Config> entries = new TomlParser().parse(reader).get("mixins");
            var requiredMods = new HashMap<String, List<String>>();
            for (var entry : entries) {
                requiredMods.put(entry.get("config"), entry.getOrElse("requiredMods", List.of()));
            }

            assertEquals(Map.of(
                    "pigmeecraft.mixins.json", List.of(),
                    "pigmeecraft.ae2.mixins.json", List.of("ae2"),
                    "pigmeecraft.anvilcraft.mixins.json", List.of("anvilcraft"),
                    "pigmeecraft.cataclysm.mixins.json", List.of("cataclysm"),
                    "pigmeecraft.ipn.mixins.json", List.of("ae2", "inventoryprofilesnext"),
                    "pigmeecraft.lt.mixins.json", List.of("ae2", "ae2lt")), requiredMods);
        }
    }

    @Test
    void rendererOnlyIntegrationsHaveNoCommonMixins() throws Exception {
        for (String name : List.of("ipn", "lt")) {
            var path = Path.of("src/main/resources/pigmeecraft." + name + ".mixins.json");
            try (var reader = Files.newBufferedReader(path)) {
                var config = JsonParser.parseReader(reader).getAsJsonObject();
                assertFalse(config.has("mixins"), path.toString());
                assertFalse(config.getAsJsonArray("client").isEmpty(), path.toString());
            }
        }
    }
}

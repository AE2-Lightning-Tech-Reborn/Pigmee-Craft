package com.moakiee.pigmeecraft.mixin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
                    "pigmeecraft.workstation.mixins.json", List.of(),
                    "pigmeecraft.workstation.corpse.mixins.json", List.of("corpse"),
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

    @Test
    void workstationMixinsAreIsolatedFromCoreAndEveryDeclaredClassExists() throws Exception {
        var corePath = Path.of("src/main/resources/pigmeecraft.mixins.json");
        try (var reader = Files.newBufferedReader(corePath)) {
            var core = JsonParser.parseReader(reader).getAsJsonObject();
            assertFalse(core.has("plugin"), "core mixins do not need a plugin once workstation is isolated");
            for (String section : List.of("mixins", "client")) {
                for (var element : core.getAsJsonArray(section)) {
                    assertFalse(element.getAsString().contains("workstation"), element.getAsString());
                }
            }
        }
        for (String workstationConfig : List.of(
                "pigmeecraft.workstation.mixins.json",
                "pigmeecraft.workstation.corpse.mixins.json")) {
            var path = Path.of("src/main/resources/" + workstationConfig);
            try (var reader = Files.newBufferedReader(path)) {
                var json = JsonParser.parseReader(reader).getAsJsonObject();
                assertEquals(
                        "com.moakiee.pigmeecraft.mixin.workstation.PigmeeWorkstationMixinPlugin",
                        json.get("plugin").getAsString(),
                        workstationConfig);
            }
        }
        var configs = List.of(
                "pigmeecraft.mixins.json",
                "pigmeecraft.workstation.mixins.json",
                "pigmeecraft.workstation.corpse.mixins.json",
                "pigmeecraft.ae2.mixins.json",
                "pigmeecraft.anvilcraft.mixins.json",
                "pigmeecraft.cataclysm.mixins.json",
                "pigmeecraft.ipn.mixins.json",
                "pigmeecraft.lt.mixins.json");
        for (String file : configs) {
            var path = Path.of("src/main/resources/" + file);
            try (var reader = Files.newBufferedReader(path)) {
                var json = JsonParser.parseReader(reader).getAsJsonObject();
                String pkg = json.get("package").getAsString().replace('.', '/');
                for (String section : List.of("mixins", "client")) {
                    if (!json.has(section)) continue;
                    for (var element : json.getAsJsonArray(section)) {
                        String rel = element.getAsString().replace('.', '/');
                        Path source = Path.of("src/main/java/" + pkg + "/" + rel + ".java");
                        assertTrue(Files.isRegularFile(source), "Missing mixin source: " + source);
                    }
                }
            }
        }
    }
}

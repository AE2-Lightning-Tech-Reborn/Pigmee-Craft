package com.moakiee.pigmeecraft.mixin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

final class PigmeeMixinConfigTest {
    private static final List<String> ALL_CONFIGS = List.of(
            "pigmeecraft.mixins.json",
            "pigmeecraft.workstation.mixins.json",
            "pigmeecraft.workstation.corpse.mixins.json",
            "pigmeecraft.ae2.mixins.json",
            "pigmeecraft.anvilcraft.mixins.json",
            "pigmeecraft.cataclysm.mixins.json",
            "pigmeecraft.ipn.mixins.json",
            "pigmeecraft.lt.mixins.json");

    @Test
    void modsTomlListsAllMixinConfigs() throws Exception {
        var metadata = Path.of("src/main/resources/META-INF/mods.toml");
        String content = Files.readString(metadata)
                .replace("${mod_id}", "pigmeecraft")
                .replace("${mod_version}", "1.0.0");
        List<Config> entries = new TomlParser().parse(content).get("mixins");
        var declared = new ArrayList<String>();
        for (var entry : entries) {
            declared.add(entry.get("config"));
        }
        assertEquals(ALL_CONFIGS, declared);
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
    void coreMixinsAreIsolatedAndEveryDeclaredClassExists() throws Exception {
        var corePath = Path.of("src/main/resources/pigmeecraft.mixins.json");
        try (var reader = Files.newBufferedReader(corePath)) {
            var core = JsonParser.parseReader(reader).getAsJsonObject();
            assertFalse(core.has("plugin"), "core mixins do not need a plugin once optional integrations are split");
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
        for (String optionalConfig : List.of(
                "pigmeecraft.ae2.mixins.json",
                "pigmeecraft.anvilcraft.mixins.json",
                "pigmeecraft.cataclysm.mixins.json",
                "pigmeecraft.ipn.mixins.json",
                "pigmeecraft.lt.mixins.json")) {
            var path = Path.of("src/main/resources/" + optionalConfig);
            try (var reader = Files.newBufferedReader(path)) {
                var json = JsonParser.parseReader(reader).getAsJsonObject();
                assertEquals(
                        "com.moakiee.pigmeecraft.mixin.PigmeeOptionalMixinPlugin",
                        json.get("plugin").getAsString(),
                        optionalConfig);
            }
        }
        for (String file : ALL_CONFIGS) {
            var path = Path.of("src/main/resources/" + file);
            try (var reader = Files.newBufferedReader(path)) {
                var json = JsonParser.parseReader(reader).getAsJsonObject();
                assertEquals("JAVA_17", json.get("compatibilityLevel").getAsString(), file);
                assertEquals("pigmeecraft.refmap.json", json.get("refmap").getAsString(), file);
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

package com.moakiee.pigmeecraft.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.moakiee.pigmeecraft.mixin.workstation.PigmeeWorkstationMixinPlugin;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class PigmeeWorkstationStartupTest {
    @Test
    void missingSettingsEnableWorkstationAndRemoteView(@TempDir Path dir) throws Exception {
        Path config = dir.resolve("pigmeecraft-common.toml");
        var first = PigmeeWorkstationStartup.resolve(config, null);
        assertTrue(first.enabled());
        assertTrue(first.remoteViewDefault());
        assertFalse(PigmeeWorkstationStartup.resolve(config, "true").remoteViewDefault());

        Files.writeString(config, "[general]\nother = true\n");
        var upgraded = PigmeeWorkstationStartup.resolve(config, null);
        assertTrue(upgraded.enabled());
        assertTrue(upgraded.remoteViewDefault());

        Files.writeString(config, "[workstation]\nremoteView = false\n");
        var local = PigmeeWorkstationStartup.resolve(config, null);
        assertTrue(local.enabled());
        assertFalse(local.remoteViewDefault());
    }

    @Test
    void explicitOptOutDisablesWorkstationAndRemoteView(@TempDir Path dir) throws Exception {
        Path config = dir.resolve("pigmeecraft-common.toml");
        Files.writeString(config, "[workstation]\nenabled = false\nremoteView = true\n");
        var decision = PigmeeWorkstationStartup.resolve(config, null);
        assertFalse(decision.enabled());
        assertFalse(PigmeeWorkstationStartup.resolveRemoteView(decision, null));
        assertFalse(PigmeeWorkstationStartup.resolveRemoteView(decision, "true"));
    }

    @Test
    void configEnableActivatesWorkstationAndDefaultsRemoteViewOn(@TempDir Path dir) throws Exception {
        Path config = dir.resolve("pigmeecraft-common.toml");
        Files.writeString(config, "[workstation]\nenabled = true\n");

        var decision = PigmeeWorkstationStartup.resolve(config, null);
        assertTrue(decision.enabled());
        assertTrue(PigmeeWorkstationStartup.resolveRemoteView(decision, null));
        assertFalse(PigmeeWorkstationStartup.resolveRemoteView(decision, "false"));
    }

    @Test
    void configCanDisableRemoteViewWhileKeepingWorkstationOn(@TempDir Path dir) throws Exception {
        Path config = dir.resolve("pigmeecraft-common.toml");
        Files.writeString(config, "[workstation]\nenabled = true\nremoteView = false\n");

        var decision = PigmeeWorkstationStartup.resolve(config, null);
        assertTrue(decision.enabled());
        assertFalse(PigmeeWorkstationStartup.resolveRemoteView(decision, null));
        assertTrue(PigmeeWorkstationStartup.resolveRemoteView(decision, "true"));
    }

    @Test
    void legacyPropertyOverridePreservesOptInRemoteViewSemantics(@TempDir Path dir) throws Exception {
        Path config = dir.resolve("pigmeecraft-common.toml");
        Files.writeString(config, "[workstation]\nenabled = false\nremoteView = true\n");

        var enabledViaProp = PigmeeWorkstationStartup.resolve(config, "true");
        assertTrue(enabledViaProp.enabled());
        assertFalse(PigmeeWorkstationStartup.resolveRemoteView(enabledViaProp, null));
        assertTrue(PigmeeWorkstationStartup.resolveRemoteView(enabledViaProp, "true"));

        Files.writeString(config, "[workstation]\nenabled = true\nremoteView = true\n");
        var disabledViaProp = PigmeeWorkstationStartup.resolve(config, "false");
        assertFalse(disabledViaProp.enabled());
        assertFalse(PigmeeWorkstationStartup.resolveRemoteView(disabledViaProp, "true"));
    }

    @Test
    void malformedConfigFallsBackToDisabled(@TempDir Path dir) throws Exception {
        Path config = dir.resolve("pigmeecraft-common.toml");
        Files.writeString(config, "[workstation\nenabled = true");

        var decision = PigmeeWorkstationStartup.resolve(config, null);
        assertFalse(decision.enabled());
        Files.writeString(config, "[workstation]\nenabled = \"false\"\n");
        assertFalse(PigmeeWorkstationStartup.resolve(config, null).enabled());
    }

    @Test
    void mixinPluginAllowsWorkstationMixinsByDefault() {
        assertTrue(PigmeeWorkstationStartup.enabled());
        var plugin = new PigmeeWorkstationMixinPlugin();
        assertTrue(plugin.shouldApplyMixin(
                "net.minecraft.server.level.ServerPlayer",
                "com.moakiee.pigmeecraft.mixin.workstation.PigmeeDeathMessageMixin"));
        assertTrue(plugin.shouldApplyMixin(
                "net.minecraft.client.renderer.LevelRenderer",
                "com.moakiee.pigmeecraft.mixin.workstation.client.PigmeeRenderOriginMixin"));
        // Forge 1.20.1 gates optional Corpse mixin inside the plugin when Corpse is not loaded.
        assertFalse(plugin.shouldApplyMixin(
                "de.maxhenkel.corpse.entities.CorpseEntity",
                "com.moakiee.pigmeecraft.mixin.workstation.corpse.PigmeeCorpseAccessMixin"));
    }

    @Test
    void workstationItemModelsTexturesAndGuidePackExist() throws Exception {
        for (String name : java.util.List.of(
                "pigmee_remote_control",
                "pigmee_remote_control_bound",
                "pigmee_carrier",
                "pigmee_carrier_filled")) {
            assertTrue(Files.isRegularFile(Path.of("src/main/resources/assets/pigmeecraft/textures/item/" + name + ".png")),
                    "missing texture " + name);
            assertTrue(Files.isRegularFile(Path.of("src/main/resources/assets/pigmeecraft/models/item/" + name + ".json")),
                    "missing model " + name);
        }
        Path packRoot = Path.of("src/main/resources/resourcepacks/guide_workstation");
        assertTrue(Files.isRegularFile(packRoot.resolve("pack.mcmeta")));
        for (String localePrefix : java.util.List.of("", "_zh_cn/")) {
            for (String page : java.util.List.of(
                    "index.md",
                    "activation-and-control.md",
                    "variants-and-gear.md",
                    "carrier-and-recovery.md",
                    "ai-and-mcp.md")) {
                Path file = packRoot.resolve("assets/pigmeecraft/guides/pigmeecraft/guide/"
                        + localePrefix + "workstation/" + page);
                assertTrue(Files.isRegularFile(file), "missing guide page " + file);
            }
        }
        String controlZh = Files.readString(packRoot.resolve(
                "assets/pigmeecraft/guides/pigmeecraft/guide/_zh_cn/workstation/activation-and-control.md"));
        assertTrue(controlZh.contains("<RecipeFor id=\"pigmeecraft:pigmee_remote_control\" />"));
        String carrierZh = Files.readString(packRoot.resolve(
                "assets/pigmeecraft/guides/pigmeecraft/guide/_zh_cn/workstation/carrier-and-recovery.md"));
        assertTrue(carrierZh.contains("<RecipeFor id=\"pigmeecraft:pigmee_carrier\" />"));
    }
}

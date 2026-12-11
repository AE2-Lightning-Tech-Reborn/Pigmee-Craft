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
    void disabledByDefaultWithoutConfigOrProperty(@TempDir Path dir) {
        var decision = PigmeeWorkstationStartup.resolve(dir.resolve("pigmeecraft-common.toml"), null);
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
    }

    @Test
    void mixinPluginBlocksAllWorkstationMixinsWhenDefaultDisabled() {
        assertFalse(PigmeeWorkstationStartup.enabled());
        var plugin = new PigmeeWorkstationMixinPlugin();
        assertFalse(plugin.shouldApplyMixin(
                "net.minecraft.server.level.ServerPlayer",
                "com.moakiee.pigmeecraft.mixin.workstation.PigmeeDeathMessageMixin"));
        assertFalse(plugin.shouldApplyMixin(
                "net.minecraft.client.renderer.LevelRenderer",
                "com.moakiee.pigmeecraft.mixin.workstation.client.PigmeeRenderOriginMixin"));
        assertFalse(plugin.shouldApplyMixin(
                "de.maxhenkel.corpse.entities.CorpseEntity",
                "com.moakiee.pigmeecraft.mixin.workstation.corpse.PigmeeCorpseAccessMixin"));
    }
}

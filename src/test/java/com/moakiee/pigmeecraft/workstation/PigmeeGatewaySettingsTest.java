package com.moakiee.pigmeecraft.workstation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class PigmeeGatewaySettingsTest {
    private static final String VALID_TOKEN = "0123456789abcdef0123456789abcdef";

    @Test
    void serverSettingsResolveConfigAndOverrides(@TempDir Path configDir) {
        var disabled = PigmeeGatewaySettings.resolveServer(
                null, null, null, false, 8765, "pigmeecraft-workstation-credentials.json", configDir);
        assertFalse(disabled.enabled());
        assertEquals(8765, disabled.port());
        assertEquals(configDir.resolve("pigmeecraft-workstation-credentials.json"), disabled.credentialsPath());

        var fromConfig = PigmeeGatewaySettings.resolveServer(
                null, null, null, true, 8888, "custom-creds.json", configDir);
        assertTrue(fromConfig.enabled());
        assertEquals(8888, fromConfig.port());
        assertEquals(configDir.resolve("custom-creds.json"), fromConfig.credentialsPath());

        Path envFile = configDir.resolve("override.json").toAbsolutePath();
        var overridden = PigmeeGatewaySettings.resolveServer(
                "true", "0", envFile.toString(), false, 8765, "ignored.json", configDir);
        assertTrue(overridden.enabled());
        assertEquals(0, overridden.port());
        assertEquals(envFile, overridden.credentialsPath());
    }

    @Test
    void clientTokenReadsFileIgnoresCommentsAndPrefersEnv(@TempDir Path configDir) throws Exception {
        var missing = PigmeeGatewaySettings.resolveClient(
                null, null, null, true, 8766, "client-token.txt", configDir);
        assertTrue(missing.enabled());
        assertNull(PigmeeGatewaySettings.loadClientToken(missing));

        Path tokenFile = configDir.resolve("client-token.txt");
        Files.writeString(tokenFile, "# local secret token\n\n  " + VALID_TOKEN + "  \n");
        assertEquals(VALID_TOKEN, PigmeeGatewaySettings.loadClientToken(missing));

        String envSecret = "fedcba9876543210fedcba9876543210";
        var withEnv = PigmeeGatewaySettings.resolveClient(
                null, "9000", envSecret, false, 8766, "client-token.txt", configDir);
        assertFalse(withEnv.enabled());
        assertEquals(9000, withEnv.port());
        assertEquals(envSecret, PigmeeGatewaySettings.loadClientToken(withEnv));
    }

    @Test
    void invalidTokensAreRejected(@TempDir Path configDir) throws Exception {
        assertThrows(IllegalArgumentException.class, () -> PigmeeGatewaySettings.validateToken("too-short"));
        assertThrows(IllegalArgumentException.class,
                () -> PigmeeGatewaySettings.validateToken("0123456789abcdef 0123456789abcdef"));

        assertThrows(IllegalArgumentException.class, () -> PigmeeGatewaySettings.validateToken("x".repeat(257)));
        assertThrows(IllegalArgumentException.class, () -> PigmeeGatewaySettings.validateToken(VALID_TOKEN + "密"));
        assertEquals("x".repeat(256), PigmeeGatewaySettings.validateToken("x".repeat(256)));

        Path emptyFile = configDir.resolve("empty.txt");
        Files.writeString(emptyFile, "# comment only\n   \n");
        var cfg = PigmeeGatewaySettings.resolveClient(null, null, null, true, 8766, "empty.txt", configDir);
        assertThrows(IllegalArgumentException.class, () -> PigmeeGatewaySettings.loadClientToken(cfg));
    }
}

package com.moakiee.pigmeecraft.config;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Early startup gate for the Pigmee Remote Workstation module.
 *
 * <p>Evaluated before Mixin application and mod registration, so it must not reference
 * Minecraft gameplay classes or ForgeConfigSpec.
 */
public final class PigmeeWorkstationStartup {
    static final boolean DEFAULT_ENABLED = true;
    public static final String CONFIG_FILE_NAME = "pigmeecraft-common.toml";
    public static final String LEGACY_ENABLE_PROPERTY = "pigmeecraft.pigmeeP0";
    public static final String LEGACY_REMOTE_VIEW_PROPERTY = "pigmeecraft.pigmeeRemoteView";

    private static volatile Decision latched;

    private PigmeeWorkstationStartup() {}

    public record Decision(boolean enabled, boolean remoteViewDefault) {}

    public static boolean enabled() {
        return startup().enabled();
    }

    public static boolean remoteViewEnabled() {
        return resolveRemoteView(startup(), System.getProperty(LEGACY_REMOTE_VIEW_PROPERTY));
    }

    private static Decision startup() {
        Decision current = latched;
        if (current != null) {
            return current;
        }
        Decision resolved = resolve(defaultConfigPath(), System.getProperty(LEGACY_ENABLE_PROPERTY));
        latched = resolved;
        return resolved;
    }

    static Decision resolve(Path configFile, String enableProperty) {
        Boolean configEnabled = null;
        Boolean configRemoteView = null;
        if (configFile != null && !Files.notExists(configFile)) {
            try (var reader = Files.newBufferedReader(configFile)) {
                Config parsed = new TomlParser().parse(reader);
                configEnabled = readBoolean(parsed, "workstation.enabled");
                configRemoteView = readBoolean(parsed, "workstation.remoteView");
            } catch (Exception error) {
                configEnabled = false;
                LogUtils.getLogger().warn(
                        "Failed to read {} during workstation startup gate; keeping workstation disabled",
                        configFile,
                        error);
            }
        }
        boolean enabledByConfig = configEnabled == null ? DEFAULT_ENABLED : configEnabled;
        boolean enabled = enableProperty != null ? Boolean.parseBoolean(enableProperty) : enabledByConfig;
        if (!enabled) {
            return new Decision(false, false);
        }
        // Legacy probes that force the module on without an explicit TOML opt-in start in local mode.
        boolean legacyOnly = enableProperty != null && !Boolean.TRUE.equals(configEnabled);
        boolean remoteViewDefault = !legacyOnly && !Boolean.FALSE.equals(configRemoteView);
        return new Decision(true, remoteViewDefault);
    }

    static boolean resolveRemoteView(Decision decision, String remoteViewProperty) {
        if (!decision.enabled()) {
            return false;
        }
        return remoteViewProperty != null
                ? Boolean.parseBoolean(remoteViewProperty)
                : decision.remoteViewDefault();
    }

    private static Boolean readBoolean(Config config, String path) {
        Object value = config.get(path);
        return value == null ? null : Boolean.TRUE.equals(value);
    }

    private static Path defaultConfigPath() {
        try {
            Path configDir = FMLPaths.CONFIGDIR.get();
            return configDir == null ? null : configDir.resolve(CONFIG_FILE_NAME);
        } catch (Throwable ignored) {
            return null;
        }
    }
}

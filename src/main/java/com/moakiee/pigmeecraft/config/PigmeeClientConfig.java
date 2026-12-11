package com.moakiee.pigmeecraft.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client-side preferences for Pigmee Craft. */
public final class PigmeeClientConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.BooleanValue HEAD_PIGMEE_SPIN;
    private static final ForgeConfigSpec.BooleanValue CLIENT_HTTP_ENABLED;
    private static final ForgeConfigSpec.IntValue CLIENT_HTTP_PORT;
    private static final ForgeConfigSpec.ConfigValue<String> CLIENT_HTTP_TOKEN_FILE;
    private static boolean fallbackHeadSpin = false;

    static {
        var builder = new ForgeConfigSpec.Builder();
        HEAD_PIGMEE_SPIN = builder
                .comment("Whether Pigmee plushies spin while worn on the head. Default: false.")
                .define("headPigmeeSpin", false);
        builder.push("workstation");
        builder.push("api");
        CLIENT_HTTP_ENABLED = builder.comment(
                        "Enable the loopback-only (127.0.0.1) client HTTP/SSE/MCP assistive gateway.",
                        "Disabled by default. Requires workstation.enabled = true and a 32+ character local token.")
                .define("clientHttpEnabled", false);
        CLIENT_HTTP_PORT = builder.comment("Loopback TCP port for the client workstation HTTP/SSE/MCP gateway.")
                .defineInRange("clientHttpPort", 8766, 1024, 65535);
        CLIENT_HTTP_TOKEN_FILE = builder.comment(
                        "Path to the local client token file (relative paths resolve inside config/).",
                        "Keep the secret token in this separate file or PIGMEE_CLIENT_HTTP_TOKEN rather than inside this TOML.")
                .define("tokenFile", "pigmeecraft-workstation-client-token.txt");
        builder.pop();
        builder.pop();
        SPEC = builder.build();
    }

    private PigmeeClientConfig() {
    }

    public static boolean headPigmeeSpin() {
        return SPEC.isLoaded() ? HEAD_PIGMEE_SPIN.get() : fallbackHeadSpin;
    }

    public static boolean toggleHeadPigmeeSpin() {
        boolean next = !headPigmeeSpin();
        fallbackHeadSpin = next;
        if (SPEC.isLoaded()) {
            HEAD_PIGMEE_SPIN.set(next);
            SPEC.save();
        }
        return next;
    }

    public static boolean clientHttpEnabled() {
        return SPEC.isLoaded() && CLIENT_HTTP_ENABLED.get();
    }

    public static int clientHttpPort() {
        return SPEC.isLoaded() ? CLIENT_HTTP_PORT.get() : 8766;
    }

    public static String clientHttpTokenFile() {
        return SPEC.isLoaded() ? CLIENT_HTTP_TOKEN_FILE.get() : "pigmeecraft-workstation-client-token.txt";
    }
}

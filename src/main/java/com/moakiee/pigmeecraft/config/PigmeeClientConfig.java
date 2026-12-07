package com.moakiee.pigmeecraft.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client-side preferences for Pigmee Craft. */
public final class PigmeeClientConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue HEAD_PIGMEE_SPIN;
    private static boolean fallbackHeadSpin = false;

    static {
        var builder = new ModConfigSpec.Builder();
        HEAD_PIGMEE_SPIN = builder
                .comment("Whether Pigmee plushies spin while worn on the head. Default: false.")
                .define("headPigmeeSpin", false);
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
}

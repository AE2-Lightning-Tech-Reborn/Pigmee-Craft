package com.moakiee.pigmeecraft.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client-side preferences for Pigmee Craft. */
public final class PigmeeClientConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.BooleanValue HEAD_PIGMEE_SPIN;
    private static boolean fallbackHeadSpin = false;

    static {
        var builder = new ForgeConfigSpec.Builder();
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

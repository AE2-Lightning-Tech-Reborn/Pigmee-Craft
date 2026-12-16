package com.moakiee.pigmeecraft.integration;

import net.minecraftforge.fml.ModList;

/** Optional integrations are entered only after the corresponding mod is present. */
public final class PigmeeCompat {
    private PigmeeCompat() {}

    public static boolean hasCreate() {
        return ModList.get().isLoaded("create");
    }

    public static boolean hasAe2() {
        return ModList.get().isLoaded("ae2");
    }

    /** Older LT releases support the ordinary CPU only. Do not expose a nonfunctional upgrade. */
    public static boolean hasExactCpu() {
        return hasLightningTech() && ExactCpuSupport.PRESENT;
    }

    private static final class ExactCpuSupport {
        static final boolean PRESENT = detect();

        private static boolean detect() {
            try {
                com.moakiee.ae2lt.crafting.timewheel.TimeWheelCraftingCpuPoolHost.class
                        .getMethod("standaloneExactProfile");
                return true;
            } catch (NoSuchMethodException absent) {
                return false;
            }
        }
    }

    public static boolean hasLightningTech() {
        return hasAe2() && ModList.get().isLoaded("ae2lt");
    }
}

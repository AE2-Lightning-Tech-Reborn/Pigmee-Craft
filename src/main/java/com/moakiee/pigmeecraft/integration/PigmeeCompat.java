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
        return hasLightningTech() && CpuSupport.EXACT;
    }

    public static boolean hasCreativePigmeeCrafting() {
        return hasLightningTech() && CpuSupport.CREATIVE;
    }

    private static final class CpuSupport {
        static final boolean EXACT = supports("standaloneExactProfile");
        static final boolean CREATIVE = supports("temporaryCpuProfile") && supports("isInstantCraftingEnabled");

        private static boolean supports(String method) {
            try {
                com.moakiee.ae2lt.crafting.timewheel.TimeWheelCraftingCpuPoolHost.class
                        .getMethod(method);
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

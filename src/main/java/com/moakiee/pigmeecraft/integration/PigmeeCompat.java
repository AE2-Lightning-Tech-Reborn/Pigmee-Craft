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

    public static boolean hasLightningTech() {
        return hasAe2() && ModList.get().isLoaded("ae2lt");
    }
}

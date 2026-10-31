package com.moakiee.pigmeecraft.integration;

import com.moakiee.pigmeecraft.integration.lt.LightningTechIntegration;
import net.minecraft.world.entity.LightningBolt;
import net.neoforged.fml.ModList;

/** Optional integrations are entered only after the corresponding mod is present. */
public final class PigmeeCompat {
    private PigmeeCompat() {}

    public static boolean hasCreate() {
        return ModList.get().isLoaded("create");
    }

    public static boolean hasLightningTech() {
        return ModList.get().isLoaded("ae2lt");
    }

    public static boolean isNaturalLightning(LightningBolt bolt) {
        return hasLightningTech() && LightningTechIntegration.isNaturalLightning(bolt);
    }
}

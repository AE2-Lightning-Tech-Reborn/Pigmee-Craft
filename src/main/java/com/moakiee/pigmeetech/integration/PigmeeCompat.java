package com.moakiee.pigmeetech.integration;

import com.moakiee.pigmeetech.integration.lt.LightningTechIntegration;
import net.minecraft.world.entity.LightningBolt;
import net.neoforged.fml.ModList;

/** Optional integrations are entered only after the corresponding mod is present. */
public final class PigmeeCompat {
    private PigmeeCompat() {}

    public static boolean hasLightningTech() {
        return ModList.get().isLoaded("ae2lt");
    }

    public static boolean isNaturalLightning(LightningBolt bolt) {
        return hasLightningTech() && LightningTechIntegration.isNaturalLightning(bolt);
    }
}

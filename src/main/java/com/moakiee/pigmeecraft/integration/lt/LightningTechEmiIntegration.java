package com.moakiee.pigmeecraft.integration.lt;

import com.moakiee.ae2lt.integration.emi.AE2LTEmiCategories;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.EmiStack;

/** Loaded only when both EMI and Lightning Tech are present. */
public final class LightningTechEmiIntegration {
    private LightningTechEmiIntegration() {}

    public static void workstations(EmiRegistry registry) {
        registry.addWorkstation(AE2LTEmiCategories.CRYSTAL_CATALYZER,
                EmiStack.of(Ae2Blocks.PIGMEE_CRYSTAL_CATALYZER));
    }
}

package com.moakiee.pigmeecraft.integration.emi;

import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;


import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.EmiStack;

@EmiEntrypoint
public final class PigmeeEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
            com.moakiee.pigmeecraft.integration.ae2.Ae2EmiIntegration.transferHandlers(registry);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()) registry.addWorkstation(
                com.moakiee.ae2lt.integration.emi.AE2LTEmiCategories.CRYSTAL_CATALYZER,
                EmiStack.of(com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks.PIGMEE_CRYSTAL_CATALYZER));
    }
}

package com.moakiee.pigmeecraft.integration.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;

@EmiEntrypoint
public final class PigmeeEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
            com.moakiee.pigmeecraft.integration.ae2.Ae2EmiIntegration.transferHandlers(registry);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech())
            com.moakiee.pigmeecraft.integration.lt.LightningTechEmiIntegration.workstations(registry);
    }
}

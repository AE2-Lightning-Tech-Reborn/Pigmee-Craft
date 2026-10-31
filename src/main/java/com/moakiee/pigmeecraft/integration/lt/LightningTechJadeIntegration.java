package com.moakiee.pigmeecraft.integration.lt;

import com.moakiee.pigmeecraft.block.PigmeeCrystalCatalyzerBlock;
import com.moakiee.pigmeecraft.integration.jade.PigmeeCrystalCatalyzerJadeProvider;
import snownee.jade.api.IWailaClientRegistration;

/** Loaded only when both Jade and Lightning Tech are present. */
public final class LightningTechJadeIntegration {
    private LightningTechJadeIntegration() {}

    public static void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new PigmeeCrystalCatalyzerJadeProvider(), PigmeeCrystalCatalyzerBlock.class);
    }
}

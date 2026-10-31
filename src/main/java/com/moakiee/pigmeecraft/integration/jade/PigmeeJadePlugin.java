package com.moakiee.pigmeecraft.integration.jade;

import com.moakiee.pigmeecraft.block.PigmeeCrystalCatalyzerBlock;

@snownee.jade.api.WailaPlugin
public final class PigmeeJadePlugin implements snownee.jade.api.IWailaPlugin {
    @Override
    public void registerClient(snownee.jade.api.IWailaClientRegistration registration) {
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()) registration.registerBlockComponent(
                new PigmeeCrystalCatalyzerJadeProvider(), PigmeeCrystalCatalyzerBlock.class);
    }
}

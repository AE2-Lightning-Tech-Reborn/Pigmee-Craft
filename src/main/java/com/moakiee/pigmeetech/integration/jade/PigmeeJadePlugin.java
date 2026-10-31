package com.moakiee.pigmeetech.integration.jade;

import com.moakiee.pigmeetech.block.PigmeeCrystalCatalyzerBlock;

@snownee.jade.api.WailaPlugin
public final class PigmeeJadePlugin implements snownee.jade.api.IWailaPlugin {
    @Override
    public void registerClient(snownee.jade.api.IWailaClientRegistration registration) {
        registration.registerBlockComponent(
                new PigmeeCrystalCatalyzerJadeProvider(), PigmeeCrystalCatalyzerBlock.class);
    }
}

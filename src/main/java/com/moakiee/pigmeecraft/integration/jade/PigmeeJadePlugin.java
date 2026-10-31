package com.moakiee.pigmeecraft.integration.jade;

@snownee.jade.api.WailaPlugin
public final class PigmeeJadePlugin implements snownee.jade.api.IWailaPlugin {
    @Override
    public void registerClient(snownee.jade.api.IWailaClientRegistration registration) {
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech())
            com.moakiee.pigmeecraft.integration.lt.LightningTechJadeIntegration.registerClient(registration);
    }
}

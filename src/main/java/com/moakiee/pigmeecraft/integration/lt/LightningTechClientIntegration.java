package com.moakiee.pigmeecraft.integration.lt;

import com.moakiee.ae2lt.client.render.CrystalCatalyzerRenderer;
import com.moakiee.pigmeecraft.integration.ae2.Ae2BlockEntities;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class LightningTechClientIntegration {
    private LightningTechClientIntegration() {
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Ae2BlockEntities.PIGMEE_CRYSTAL_CATALYZER.get(), CrystalCatalyzerRenderer::new);
    }
}

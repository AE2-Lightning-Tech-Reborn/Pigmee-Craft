package com.moakiee.pigmeecraft.integration.lt;

import com.moakiee.pigmeecraft.integration.ae2.Ae2BlockEntities;
import com.moakiee.ae2lt.blockentity.CrystalCatalyzerBlockEntity;
import com.moakiee.ae2lt.client.render.CrystalCatalyzerRenderer;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only LT types, reached only after the optional dependency check. */
public final class LightningTechClientIntegration {
    private LightningTechClientIntegration() {}
    @SuppressWarnings("unchecked")
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        var type = (BlockEntityType<CrystalCatalyzerBlockEntity>) (BlockEntityType<?>) Ae2BlockEntities.PIGMEE_CRYSTAL_CATALYZER.get();
        event.registerBlockEntityRenderer(type, CrystalCatalyzerRenderer::new);
    }
}

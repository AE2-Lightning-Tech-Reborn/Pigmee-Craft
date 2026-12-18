package com.moakiee.pigmeecraft.integration.productivebees.client;

import com.moakiee.pigmeecraft.PigmeeCraft;
import cy.jdkdigital.productivebees.client.render.entity.ProductiveBeeRenderer;
import cy.jdkdigital.productivebees.init.ModEntities;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** PB uses a native renderer without GeckoLib, and its own data-driven Gecko renderer with it. */
public final class PigBeeClient {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(PigmeeCraft.id("pig_bee"), "main");

    private PigBeeClient() {}

    public static void registerModifiers(net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(ProductiveBeeRenderer.class, (bee, state) -> state.setRenderData(
                PigBeeRenderLayer.TYPE, bee instanceof cy.jdkdigital.productivebees.common.entity.bee.ConfigurableBee configurable
                        ? configurable.getBeeType() : null));
    }

    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, PigBeeGeometry::createBodyLayer);
    }

    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        if (ModList.get().isLoaded("geckolib")) return;
        ProductiveBeeRenderer renderer = event.getRenderer(ModEntities.CONFIGURABLE_BEE.get());
        if (renderer != null) {
            renderer.addLayer(new PigBeeRenderLayer(renderer, event.getEntityModels().bakeLayer(LAYER)));
        }
    }
}

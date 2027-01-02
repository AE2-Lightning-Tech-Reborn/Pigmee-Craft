package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.lt.LightningTechClientIntegration;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import com.moakiee.pigmeecraft.registry.PigmeeEntities;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeRenderers {
    private static final List<String> ITEMS = List.of("pigmee_fumo", "hakimi_fumo", "world_pigmee_fumo", "flying_pigmee_fumo", "winged_pigmee_fumo",
            "rainbow_pigmee_fumo", "creative_pigmee_fumo", "hyperdimensional_pigmee_fumo",
            "royal_pigmee_fumo", "ember_pigmee_fumo", "frost_pigmee_fumo", "transcendent_pigmee_fumo");

    @SubscribeEvent
    public static void registerModifiers(net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent event) {
        com.moakiee.pigmeecraft.client.workstation.PigmeeClientIdentity.registerModifiers(event);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech())
            com.moakiee.pigmeecraft.integration.lt.LightningTechClientIntegration.registerModifiers(event);
        if (net.neoforged.fml.ModList.get().isLoaded("productivebees"))
            com.moakiee.pigmeecraft.integration.productivebees.client.PigBeeClient.registerModifiers(event);
    }

    @SubscribeEvent
    public static void registerEntityLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        if (net.neoforged.fml.ModList.get().isLoaded("productivebees")) com.moakiee.pigmeecraft.integration.productivebees.client.PigBeeClient.registerLayerDefinitions(event);
    }

    @SubscribeEvent
    public static void addEntityLayers(EntityRenderersEvent.AddLayers event) {
        if (net.neoforged.fml.ModList.get().isLoaded("productivebees")) com.moakiee.pigmeecraft.integration.productivebees.client.PigBeeClient.addLayers(event);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(PigmeeBlockEntities.FUMO.get(), FumoBlockRenderer::new);
        event.registerBlockEntityRenderer(PigmeeBlockEntities.PIGMEE_TANK.get(), PigmeeTankBlockEntityRenderer::new);
        if (PigmeeCompat.hasLightningTech()) {
            event.registerEntityRenderer(PigmeeEntities.RITUAL_HYPERDIMENSIONAL_PIGMEE.get(), RitualHyperdimensionalPigmeeRenderer::new);
            LightningTechClientIntegration.registerRenderers(event);
        }
        if (PigmeeCompat.hasAe2()) com.moakiee.pigmeecraft.integration.ae2.Ae2ClientIntegration.renderers(event);
    }

    @SubscribeEvent
    public static void wrapModels(ModelEvent.ModifyBakingResult event) {
        for (var id : ITEMS) event.getBakingResult().itemStackModels().computeIfPresent(
                Identifier.fromNamespaceAndPath("pigmeecraft", id), (ignored, original) -> new PigmeeItemModel(id));
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterStandalone event) {
        for (var id : ITEMS) PigmeeModels.key("item/" + id);
        for (var part : List.of("body", "wing_left", "wing_right", "wing_left_emissive", "wing_right_emissive")) PigmeeModels.key("block/flying_pigmee/" + part);
        PigmeeModels.key("block/hyperdimensional_pigmee_fumo_overlay");
        PigmeeModels.key("block/pigmee_tank_floatie");
        for (int i = 0; i < 4; i++) PigmeeModels.key("block/pigmee_tank/floatie_leg_" + i);
        if (PigmeeCompat.hasAe2()) PigmeeModels.key("block/pigmee_molecular_assembler_lights");
        PigmeeModels.register(event);
    }
}

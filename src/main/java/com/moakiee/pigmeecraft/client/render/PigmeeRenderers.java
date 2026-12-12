package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees;
import com.moakiee.pigmeecraft.integration.cataclysm.client.CataclysmPetPigmeeLayer;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import com.moakiee.pigmeecraft.registry.PigmeeEntities;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;

@EventBusSubscriber(
        modid = com.moakiee.pigmeecraft.PigmeeCraft.MODID,
        bus = EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class PigmeeRenderers {
    @SubscribeEvent
    public static void registerEntityLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        if (net.minecraftforge.fml.ModList.get().isLoaded("productivebees")) {
            com.moakiee.pigmeecraft.integration.productivebees.client.PigBeeClient.registerLayerDefinitions(event);
        }
    }

    @SubscribeEvent
    public static void addEntityLayers(EntityRenderersEvent.AddLayers event) {
        if (CataclysmPigmees.loaded()) {
            CataclysmPetPigmeeLayer.addLayers(event);
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("productivebees")) {
            com.moakiee.pigmeecraft.integration.productivebees.client.PigBeeClient.addLayers(event);
        }
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()) {
            com.moakiee.pigmeecraft.integration.lt.LightningTechClientIntegration.registerRenderers(event);
        }
        event.registerBlockEntityRenderer(PigmeeBlockEntities.FUMO.get(), FumoBlockRenderer::new);
        event.registerBlockEntityRenderer(PigmeeBlockEntities.PIGMEE_TANK.get(), PigmeeTankBlockEntityRenderer::new);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasCreate())
            event.registerBlockEntityRenderer(com.moakiee.pigmeecraft.integration.create.CreateIntegration.RUNNING_WHEEL_ENTITY.get(),
                    com.moakiee.pigmeecraft.integration.create.client.RunningWheelRenderer::new);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()) event.registerEntityRenderer(
                PigmeeEntities.RITUAL_HYPERDIMENSIONAL_PIGMEE.get(),
                RitualHyperdimensionalPigmeeRenderer::new);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
            com.moakiee.pigmeecraft.integration.ae2.Ae2ClientIntegration.renderers(event);
    }

    @SubscribeEvent
    public static void wrapModels(ModelEvent.ModifyBakingResult event) {
        for (var variant : AnvilPigmees.Variant.values()) {
            var block = AnvilPigmees.block(variant);
            wrapFumoBlockModels(event, block);
            wrapFumoItemModel(event, BuiltInRegistries.BLOCK.getKey(block).getPath());
        }
        for (var variant : CataclysmPigmees.Variant.values()) {
            var block = CataclysmPigmees.block(variant);
            wrapFumoBlockModels(event, block);
            wrapFumoItemModel(event, BuiltInRegistries.BLOCK.getKey(block).getPath());
        }
        wrapFumoItemModel(event, "pigmee_fumo");
        wrapFumoItemModel(event, "hakimi_fumo");
        wrapFumoItemModel(event, "flying_pigmee_fumo");
        wrapFumoItemModel(event, "winged_pigmee_fumo");
        wrapFumoItemModel(event, "rainbow_pigmee_fumo");
        wrapFumoItemModel(event, "creative_pigmee_fumo");
        wrapFumoItemModel(event, "hyperdimensional_pigmee_fumo");
        wrapFumoBlockModels(event, PigmeeFumos.PIGMEE_FUMO.get());
        wrapFumoBlockModels(event, PigmeeFumos.HAKIMI_FUMO.get());
        wrapFumoBlockModels(event, PigmeeFumos.WINGED_PIGMEE_FUMO.get());
        wrapFumoBlockModels(event, PigmeeFumos.CREATIVE_PIGMEE_FUMO.get());
    }

    private static void wrapFumoBlockModels(ModelEvent.ModifyBakingResult event, Block block) {
        for (var state : block.getStateDefinition().getPossibleStates()) {
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                    (ignored, model) -> new FumoBlockBakedModel(model));
        }
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasCreate())
            com.moakiee.pigmeecraft.integration.create.client.RunningWheelRenderer.registerModels(event);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
            com.moakiee.pigmeecraft.integration.ae2.Ae2ClientIntegration.models(event);
        event.register(HyperdimensionalPigmeeTextureLayer.MODEL);
        PigmeeTankBlockEntityRenderer.registerModels(event);
        FlyingPigmeeRendererHelper.registerModels(event);
        CataclysmPigmeeRenderer.registerModels(event);
    }

    private static void wrapFumoItemModel(ModelEvent.ModifyBakingResult event, String itemId) {
        ResourceLocation id =
                new ResourceLocation(
                        com.moakiee.pigmeecraft.PigmeeCraft.MODID, itemId);
        ModelResourceLocation modelId = new ModelResourceLocation(id, "inventory");
        event.getModels()
                .computeIfPresent(
                        modelId,
                        (ignored, model) -> switch (itemId) {
                            case "hyperdimensional_pigmee_fumo", "rainbow_pigmee_fumo" ->
                                    new HyperdimensionalPigmeeBakedModel(model);
                            case "flying_pigmee_fumo" -> new FlyingPigmeeBakedModel(model);
                            default -> new SpinningFumoBakedModel(model);
                        });
    }
}

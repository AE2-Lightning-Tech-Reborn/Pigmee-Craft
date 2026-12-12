package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.integration.lt.LightningTechClientIntegration;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees;
import com.moakiee.pigmeecraft.integration.cataclysm.client.CataclysmPetPigmeeLayer;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import com.moakiee.pigmeecraft.registry.PigmeeEntities;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(
        modid = com.moakiee.pigmeecraft.PigmeeCraft.MODID,
        bus = EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class PigmeeRenderers {
    @SubscribeEvent
    public static void registerEntityLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        if (net.neoforged.fml.ModList.get().isLoaded("productivebees")) {
            com.moakiee.pigmeecraft.integration.productivebees.client.PigBeeClient.registerLayerDefinitions(event);
        }
    }

    @SubscribeEvent
    public static void addEntityLayers(EntityRenderersEvent.AddLayers event) {
        if (CataclysmPigmees.loaded()) {
            CataclysmPetPigmeeLayer.addLayers(event);
        }
        if (net.neoforged.fml.ModList.get().isLoaded("productivebees")) {
            com.moakiee.pigmeecraft.integration.productivebees.client.PigBeeClient.addLayers(event);
        }
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(PigmeeBlockEntities.FUMO.get(), FumoBlockRenderer::new);
        event.registerBlockEntityRenderer(PigmeeBlockEntities.PIGMEE_TANK.get(), PigmeeTankBlockEntityRenderer::new);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasCreate())
            event.registerBlockEntityRenderer(com.moakiee.pigmeecraft.integration.create.CreateIntegration.RUNNING_WHEEL_ENTITY.get(),
                    com.moakiee.pigmeecraft.integration.create.client.RunningWheelRenderer::new);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()) event.registerEntityRenderer(
                PigmeeEntities.RITUAL_HYPERDIMENSIONAL_PIGMEE.get(),
                RitualHyperdimensionalPigmeeRenderer::new);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()) LightningTechClientIntegration.registerRenderers(event);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
            com.moakiee.pigmeecraft.integration.ae2.Ae2ClientIntegration.renderers(event);
    }

    @SubscribeEvent
    public static void wrapModels(ModelEvent.ModifyBakingResult event) {
        wrapFumoItemModel(event, "pigmee_fumo");
        wrapFumoItemModel(event, "hakimi_fumo");
        wrapFumoItemModel(event, "flying_pigmee_fumo");
        wrapFumoItemModel(event, "winged_pigmee_fumo");
        wrapFumoItemModel(event, "rainbow_pigmee_fumo");
        wrapFumoItemModel(event, "creative_pigmee_fumo");
        wrapFumoItemModel(event, "hyperdimensional_pigmee_fumo");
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

    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        var extensions = new IClientItemExtensions() {
                    private BlockEntityWithoutLevelRenderer renderer;

                    @Override
                    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                        if (renderer == null) {
                            Minecraft minecraft = Minecraft.getInstance();
                            renderer =
                                    new HyperdimensionalPigmeeItemRenderer(
                                            minecraft.getBlockEntityRenderDispatcher(),
                                            minecraft.getEntityModels());
                        }
                        return renderer;
                    }
                };
        event.registerItem(extensions, PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM);
        event.registerItem(extensions, PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM);

        var flyingExtensions = new IClientItemExtensions() {
                    private BlockEntityWithoutLevelRenderer renderer;

                    @Override
                    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                        if (renderer == null) {
                            Minecraft minecraft = Minecraft.getInstance();
                            renderer =
                                    new FlyingPigmeeItemRenderer(
                                            minecraft.getBlockEntityRenderDispatcher(),
                                            minecraft.getEntityModels());
                        }
                        return renderer;
                    }
                };
        event.registerItem(flyingExtensions, PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM);
    }

    private static void wrapFumoItemModel(ModelEvent.ModifyBakingResult event, String itemId) {
        ResourceLocation id =
                ResourceLocation.fromNamespaceAndPath(
                        com.moakiee.pigmeecraft.PigmeeCraft.MODID, itemId);
        ModelResourceLocation modelId = ModelResourceLocation.inventory(id);
        event.getModels()
                .computeIfPresent(
                        modelId,
                        (ignored, model) -> {
                            if (itemId.equals("hyperdimensional_pigmee_fumo")
                                    || itemId.equals("rainbow_pigmee_fumo")) {
                                return new HyperdimensionalPigmeeBakedModel(model);
                            }
                            if (itemId.equals("flying_pigmee_fumo")) {
                                return new FlyingPigmeeBakedModel(model);
                            }
                            return new SpinningFumoBakedModel(model);
                        });
    }
}

package com.moakiee.pigmeecraft.client.equipment;

import com.moakiee.pigmeecraft.client.render.FlyingPigmeeRendererHelper;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;


/**
 * Client-only Curios bridge for Pigmee head rendering.
 *
 * <p>The caller must check that Curios is loaded before touching this class. Keeping all Curios
 * types behind that boundary lets AE2LT continue to run when the optional dependency is absent.</p>
 */
public final class PigmeeCuriosClientBridge {
    private PigmeeCuriosClientBridge() {
    }

    public static void registerRenderers() {
        for (AnvilPigmees.Variant variant : AnvilPigmees.Variant.values()) {
            CuriosRendererRegistry.register(AnvilPigmees.item(variant), PigmeeHeadRenderer::new);
        }
        for (CataclysmPigmees.Variant variant : CataclysmPigmees.Variant.values()) {
            CuriosRendererRegistry.register(CataclysmPigmees.item(variant), PigmeeHeadRenderer::new);
        }
        CuriosRendererRegistry.register(PigmeeFumos.HAKIMI_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
        CuriosRendererRegistry.register(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
        CuriosRendererRegistry.register(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
        CuriosRendererRegistry.register(PigmeeFumos.PIGMEE_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
        CuriosRendererRegistry.register(PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
        CuriosRendererRegistry.register(
                PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
        CuriosRendererRegistry.register(
                PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
    }

    private static final class PigmeeHeadRenderer implements ICurioRenderer {
        @Override
        public <T extends LivingEntity, M extends EntityModel<T>> void render(
                ItemStack stack,
                SlotContext slotContext,
                PoseStack poseStack,
                RenderLayerParent<T, M> renderLayerParent,
                MultiBufferSource bufferSource,
                int packedLight,
                float limbSwing,
                float limbSwingAmount,
                float partialTick,
                float ageInTicks,
                float netHeadYaw,
                float headPitch) {
            if (!(renderLayerParent.getModel() instanceof HeadedModel headedModel)) {
                return;
            }

            LivingEntity wearer = slotContext.entity();
            poseStack.pushPose();
            if (wearer.isBaby() && !(wearer instanceof Villager)) {
                poseStack.translate(0.0F, 0.03125F, 0.0F);
                poseStack.scale(0.7F, 0.7F, 0.7F);
                poseStack.translate(0.0F, 1.0F, 0.0F);
            }

            headedModel.getHead().translateAndRotate(poseStack);
            boolean villagerHead = wearer instanceof Villager || wearer instanceof ZombieVillager;
            CustomHeadLayer.translateToHead(poseStack, villagerHead);
            FlyingPigmeeRendererHelper.setWearerFlying(wearer);
            try {
                Minecraft.getInstance()
                        .getEntityRenderDispatcher()
                        .getItemInHandRenderer()
                        .renderItem(
                                wearer,
                                stack,
                                ItemDisplayContext.HEAD,
                                false,
                                poseStack,
                                bufferSource,
                                packedLight);
            } finally {
                FlyingPigmeeRendererHelper.clearWearerFlying();
            }
            poseStack.popPose();
        }
    }
}

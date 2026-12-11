package com.moakiee.pigmeecraft.integration.cataclysm.client;

import com.github.L_Ender.cataclysm.client.model.entity.Modern_Remnant_Model;
import com.github.L_Ender.cataclysm.client.model.entity.Netherite_Ministrosity_Model;
import com.github.L_Ender.cataclysm.client.model.entity.The_Baby_Leviathan_Model;
import com.github.L_Ender.cataclysm.init.ModEntities;
import com.github.L_Ender.lionfishapi.client.util.LFRenderUtils;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmeeItem;
import com.moakiee.pigmeecraft.mixin.cataclysm.client.BabyLeviathanModelAccessor;
import com.moakiee.pigmeecraft.mixin.cataclysm.client.ModernRemnantModelAccessor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.EntityRenderersEvent;

/** Renders a Cataclysm Pigmee placed on a supported Cataclysm pet's head. */
public final class CataclysmPetPigmeeLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private CataclysmPetPigmeeLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var pet : List.of(ModEntities.NETHERITE_MINISTROSITY.get(), ModEntities.MODERN_REMNANT.get(),
                ModEntities.THE_BABY_LEVIATHAN.get())) {
            LivingEntityRenderer<?, ?> renderer = event.getRenderer(pet);
            if (renderer != null) {
                addLayer(renderer);
            }
        }
    }

    private static <T extends LivingEntity, M extends EntityModel<T>> void addLayer(LivingEntityRenderer<T, M> renderer) {
        renderer.addLayer(new CataclysmPetPigmeeLayer<>(renderer));
    }

    @Override
    public void render(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTick,
            float ageInTicks,
            float netHeadYaw,
            float headPitch) {
        ItemStack headStack = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (!(headStack.getItem() instanceof CataclysmPigmeeItem)) {
            return;
        }

        M model = this.getParentModel();
        poseStack.pushPose();
        if (model instanceof Netherite_Ministrosity_Model ministrosityModel) {
            applyPartChain(poseStack, ministrosityModel, "roots", "mid_root", "legs", "body", "jaw");
            renderHeadPigmee(poseStack, bufferSource, packedLight, entity, headStack, 0.0F, -6.0F / 16.0F, -3.5F / 16.0F, 0.45F);
        } else if (model instanceof Modern_Remnant_Model remnantModel) {
            LFRenderUtils.matrixStackFromModel(poseStack, ((ModernRemnantModelAccessor) remnantModel).pigmeecraft$helmet());
            renderHeadPigmee(poseStack, bufferSource, packedLight, entity, headStack, 0.0F, -1.4F / 16.0F, 0.0F, 0.38F);
        } else if (model instanceof The_Baby_Leviathan_Model babyModel) {
            LFRenderUtils.matrixStackFromModel(poseStack, ((BabyLeviathanModelAccessor) babyModel).pigmeecraft$skul());
            renderHeadPigmee(poseStack, bufferSource, packedLight, entity, headStack, 0.0F, -1.0F / 16.0F, -1.5F / 16.0F, 0.36F);
        }
        poseStack.popPose();
    }

    private static void applyPartChain(PoseStack poseStack, Netherite_Ministrosity_Model model, String... names) {
        for (String name : names) {
            model.getAnyDescendantWithName(name).ifPresent(part -> ((ModelPart) part).translateAndRotate(poseStack));
        }
    }

    private static void renderHeadPigmee(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            LivingEntity wearer,
            ItemStack headStack,
            float px,
            float py,
            float pz,
            float scale) {
        poseStack.translate(px, py + 0.375F * scale, pz);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.scale(scale, -scale, -scale);
        Minecraft.getInstance()
                .getEntityRenderDispatcher()
                .getItemInHandRenderer()
                .renderItem(wearer, headStack, ItemDisplayContext.HEAD, false, poseStack, bufferSource, packedLight);
    }
}

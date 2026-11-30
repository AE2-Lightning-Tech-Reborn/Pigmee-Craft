package com.moakiee.pigmeecraft.integration.productivebees.client;

import com.moakiee.pigmeecraft.integration.productivebees.PigBeeIntegration;
import com.mojang.blaze3d.vertex.PoseStack;
import cy.jdkdigital.productivebees.client.render.entity.model.ProductiveBeeModel;
import cy.jdkdigital.productivebees.common.entity.bee.ConfigurableBee;
import cy.jdkdigital.productivebees.common.entity.bee.ProductiveBee;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

public final class PigBeeRenderLayer extends RenderLayer<ProductiveBee, ProductiveBeeModel<ProductiveBee>> {
    private final PigBeeModel model;

    public PigBeeRenderLayer(RenderLayerParent<ProductiveBee, ProductiveBeeModel<ProductiveBee>> parent, ModelPart root) {
        super(parent);
        model = new PigBeeModel(root);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, ProductiveBee entity,
            float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (!(entity instanceof ConfigurableBee bee)
                || !PigBeeIntegration.BEE_TYPE.equals(bee.getBeeType())
                || !PigBeeIntegration.RENDERER.equals(bee.getRenderer())
                || entity.isInvisible()) return;

        getParentModel().copyPropertiesTo(model);
        model.prepareMobModel(entity, limbSwing, limbSwingAmount, partialTick);
        model.setupAnim(entity, limbSwing, limbSwingAmount, age, headYaw, headPitch);
        renderColoredCutoutModel(model, getTextureLocation(entity), pose, buffers, light, entity,
                1.0F, 1.0F, 1.0F);
    }
}

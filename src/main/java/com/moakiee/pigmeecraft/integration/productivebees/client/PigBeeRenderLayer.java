package com.moakiee.pigmeecraft.integration.productivebees.client;

import com.moakiee.pigmeecraft.integration.productivebees.PigBeeIntegration;
import com.mojang.blaze3d.vertex.PoseStack;
import cy.jdkdigital.productivebees.client.render.entity.model.ProductiveBeeModel;
import cy.jdkdigital.productivebees.client.render.entity.state.ProductiveBeeRenderState;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;

public final class PigBeeRenderLayer extends RenderLayer<ProductiveBeeRenderState, ProductiveBeeModel<ProductiveBeeRenderState>> {
    static final ContextKey<Identifier> TYPE = new ContextKey<>(Identifier.fromNamespaceAndPath("pigmeecraft", "bee_type"));
    private final PigBeeModel model;
    public PigBeeRenderLayer(RenderLayerParent<ProductiveBeeRenderState, ProductiveBeeModel<ProductiveBeeRenderState>> parent, ModelPart root) { super(parent); model = new PigBeeModel(root); }
    @Override public void submit(PoseStack poses, SubmitNodeCollector collector, int light, ProductiveBeeRenderState state, float yaw, float pitch) {
        if (!PigBeeIntegration.BEE_TYPE.equals(state.getRenderData(TYPE)) || !PigBeeIntegration.RENDERER.equals(state.renderType) || state.isInvisible) return;
        poses.pushPose();
        float size = state.sizeModifier * (state.isBaby ? .5F : 1);
        poses.translate(0, 1.5F * (1-size), 0); poses.scale(size, size, size);
        Identifier texture = state.textureLocation != null ? state.textureLocation : Identifier.fromNamespaceAndPath("pigmeecraft", "textures/entity/pig_bee/bee.png");
        renderColoredCutoutModel(model, texture, poses, collector, light, state, -1, 0);
        poses.popPose();
    }
}

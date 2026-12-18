package com.moakiee.pigmeecraft.integration.productivebees.client;

import cy.jdkdigital.productivebees.client.render.entity.state.ProductiveBeeRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

public final class PigBeeModel extends EntityModel<ProductiveBeeRenderState> {
    private final ModelPart body, leftWing, rightWing, stinger;
    public PigBeeModel(ModelPart root) {
        super(root);
        body = root.getChild("body"); leftWing = body.getChild("leftWing"); rightWing = body.getChild("rightWing"); stinger = body.getChild("stinger");
    }
    @Override public void setupAnim(ProductiveBeeRenderState state) {
        super.setupAnim(state);
        boolean resting = state.isOnGround && state.deltaMovementSqr < 1.0e-7;
        float wing = resting ? 0 : Mth.cos(state.ageInTicks * 120.32113F * Mth.DEG_TO_RAD) * Mth.PI * .15F;
        leftWing.yRot = resting ? .2618F : 0; rightWing.yRot = resting ? -.2618F : 0;
        leftWing.zRot = -wing; rightWing.zRot = wing;
        if (!resting) {
            float bob = Mth.cos(state.ageInTicks * .18F);
            body.y -= .9F * bob; body.xRot = .1F + bob * Mth.PI * .025F;
        }
        stinger.visible = state.hasStinger;
    }
}

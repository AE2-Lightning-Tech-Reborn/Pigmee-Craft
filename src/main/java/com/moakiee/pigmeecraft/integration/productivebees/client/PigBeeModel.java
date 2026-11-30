package com.moakiee.pigmeecraft.integration.productivebees.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import cy.jdkdigital.productivebees.common.entity.bee.ProductiveBee;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Cropped Pigmee geometry with vanilla bee parts and wing motion. */
public final class PigBeeModel extends EntityModel<ProductiveBee> {
    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart leftWing;
    private final ModelPart rightWing;
    private final ModelPart stinger;
    private float size = 1.0f;

    public PigBeeModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        leftWing = body.getChild("leftWing");
        rightWing = body.getChild("rightWing");
        stinger = body.getChild("stinger");
    }

    @Override
    public void setupAnim(ProductiveBee bee, float limbSwing, float limbSwingAmount,
            float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        boolean resting = bee.onGround() && bee.getDeltaMovement().lengthSqr() < 1.0e-7;
        float wing = resting ? 0 : Mth.cos(age * 120.32113f * Mth.DEG_TO_RAD) * Mth.PI * 0.15f;
        leftWing.yRot = resting ? 0.2618f : 0;
        rightWing.yRot = resting ? -0.2618f : 0;
        leftWing.zRot = -wing;
        rightWing.zRot = wing;
        if (!resting) {
            float bob = Mth.cos(age * 0.18f);
            body.y -= 0.9f * bob;
            body.xRot = 0.1f + bob * Mth.PI * 0.025f;
        }
        stinger.visible = !bee.hasStung();
        size = bee.getSizeModifier() * (young ? 0.5f : 1.0f);
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay,
            float red, float green, float blue, float alpha) {
        pose.pushPose();
        pose.translate(0, 1.5f * (1.0f - size), 0);
        pose.scale(size, size, size);
        root.render(pose, vertices, light, overlay, red, green, blue, alpha);
        pose.popPose();
    }
}

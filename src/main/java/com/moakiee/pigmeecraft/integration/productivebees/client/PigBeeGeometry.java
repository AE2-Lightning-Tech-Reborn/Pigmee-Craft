package com.moakiee.pigmeecraft.integration.productivebees.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

/** Generated from the original Pigmee model and vanilla BeeModel by generate_pig_bee.py. */
public final class PigBeeGeometry {
    private PigBeeGeometry() {}

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).mirror(false).addBox(-4.0000000f, -4.0000000f, -5.0000000f, 8.0000000f, 8.0000000f, 5.0000000f)
                .texOffs(0, 14).mirror(false).addBox(-4.0000000f, -4.0000000f, 0.0000000f, 8.0000000f, 8.0000000f, 5.0000000f)
                .texOffs(32, 0).mirror(false).addBox(-2.0000000f, 0.0000000f, -6.0000000f, 4.0000000f, 3.0000000f, 1.0000000f)
                .texOffs(32, 6).mirror(false).addBox(1.5000000f, 4.0000000f, -3.6923077f, 2.0000000f, 2.0000000f, 2.0000000f)
                .texOffs(40, 6).mirror(false).addBox(-3.5000000f, 4.0000000f, -3.6923077f, 2.0000000f, 2.0000000f, 2.0000000f)
                .texOffs(48, 6).mirror(false).addBox(1.5000000f, 4.0000000f, 1.6923077f, 2.0000000f, 2.0000000f, 2.0000000f)
                .texOffs(56, 6).mirror(false).addBox(-3.5000000f, 4.0000000f, 1.6923077f, 2.0000000f, 2.0000000f, 2.0000000f),
                PartPose.offset(0.0000000f, 18.0000000f, 0.0000000f));
        PartDefinition leftWing = body.addOrReplaceChild("leftWing", CubeListBuilder.create()
                .texOffs(0, 32).mirror(true).addBox(0.0000000f, 0.0000000f, 0.0000000f, 9.0000000f, 0.0000000f, 6.0000000f, new CubeDeformation(0.0010000f)),
                PartPose.offsetAndRotation(1.5000000f, -4.0000000f, -3.0000000f, 0.0000000f, 0.2618000f, 0.0000000f));
        PartDefinition rightWing = body.addOrReplaceChild("rightWing", CubeListBuilder.create()
                .texOffs(0, 32).mirror(false).addBox(-9.0000000f, 0.0000000f, 0.0000000f, 9.0000000f, 0.0000000f, 6.0000000f, new CubeDeformation(0.0010000f)),
                PartPose.offsetAndRotation(-1.5000000f, -4.0000000f, -3.0000000f, 0.0000000f, -0.2618000f, 0.0000000f));
        PartDefinition stinger = body.addOrReplaceChild("stinger", CubeListBuilder.create()
                .texOffs(32, 12).mirror(false).addBox(0.0000000f, -1.0000000f, 5.0000000f, 0.0000000f, 1.0000000f, 2.0000000f),
                PartPose.offset(0.0000000f, 0.0000000f, 0.0000000f));
        return LayerDefinition.create(mesh, 64, 64);
    }
}

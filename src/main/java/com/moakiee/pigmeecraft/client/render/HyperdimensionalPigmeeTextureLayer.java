package com.moakiee.pigmeecraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

final class HyperdimensionalPigmeeTextureLayer {
    static final StandaloneModelKey<PigmeeModels.Baked> MODEL = PigmeeModels.key("block/hyperdimensional_pigmee_fumo_overlay");
    private HyperdimensionalPigmeeTextureLayer() {}

    static void submit(float yaw, PoseStack poses, SubmitNodeCollector collector, int overlay) {
        var model = PigmeeModels.get(MODEL);
        if (model == null) return;
        poses.pushPose();
        poses.translate(.5F, .5F, .5F);
        poses.mulPose(Axis.YP.rotationDegrees(yaw));
        poses.scale(1.008F, 1.008F, 1.008F);
        poses.translate(-.5F, -.5F, -.5F);
        PigmeeModels.submit(model.geometry().getAll(), poses, collector, 0, overlay, new int[0], true);
        poses.popPose();
    }
}

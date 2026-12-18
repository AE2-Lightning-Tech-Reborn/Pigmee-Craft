package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.block.FumoBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

public final class FlyingPigmeeRendererHelper {
    public static final StandaloneModelKey<PigmeeModels.Baked> BODY_MODEL = PigmeeModels.key("block/flying_pigmee/body");
    public static final StandaloneModelKey<PigmeeModels.Baked> WING_LEFT_MODEL = PigmeeModels.key("block/flying_pigmee/wing_left");
    public static final StandaloneModelKey<PigmeeModels.Baked> WING_RIGHT_MODEL = PigmeeModels.key("block/flying_pigmee/wing_right");
    public static final StandaloneModelKey<PigmeeModels.Baked> WING_LEFT_EMISSIVE = PigmeeModels.key("block/flying_pigmee/wing_left_emissive");
    public static final StandaloneModelKey<PigmeeModels.Baked> WING_RIGHT_EMISSIVE = PigmeeModels.key("block/flying_pigmee/wing_right_emissive");
    private FlyingPigmeeRendererHelper() {}

    static void submitBlock(BlockState state, float time, PoseStack poses, SubmitNodeCollector collector, int light, int overlay) {
        poses.pushPose();
        poses.translate(0, (.65F + Mth.sin(time * .1F) * .45F) / 16F, 0);
        poses.translate(.5F, .5F, .5F);
        poses.mulPose(Axis.YP.rotationDegrees(rotationFor(state)));
        poses.translate(-.5F, -.5F, -.5F);
        submitParts(16 + Mth.sin(time * .22F) * 18, poses, collector, light, overlay);
        poses.popPose();
    }

    static void submitItem(ItemDisplayContext context, float time, boolean flying, PoseStack poses,
            SubmitNodeCollector collector, int light, int overlay) {
        float angle = context == ItemDisplayContext.GUI || context == ItemDisplayContext.FIXED ? 22.5F
                : context == ItemDisplayContext.HEAD ? flying ? 14 + Mth.sin(time * .52F) * 26 : 18 + Mth.sin(time * .16F) * 10
                : 16 + Mth.sin(time * .22F) * 14;
        submitParts(angle, poses, collector, light, overlay);
    }

    private static void submitParts(float angle, PoseStack poses, SubmitNodeCollector collector, int light, int overlay) {
        submitPart(BODY_MODEL, poses, collector, light, overlay, false);
        wing(WING_LEFT_MODEL, 3.4F / 16, -angle, poses, collector, light, overlay, false);
        wing(WING_RIGHT_MODEL, 12.6F / 16, angle, poses, collector, light, overlay, false);
        wing(WING_LEFT_EMISSIVE, 3.4F / 16, -angle, poses, collector, light, overlay, true);
        wing(WING_RIGHT_EMISSIVE, 12.6F / 16, angle, poses, collector, light, overlay, true);
    }

    private static void wing(StandaloneModelKey<PigmeeModels.Baked> key, float x, float angle, PoseStack poses,
            SubmitNodeCollector collector, int light, int overlay, boolean emissive) {
        poses.pushPose();
        poses.translate(x, 10.75F / 16, 8.4F / 16);
        poses.mulPose(Axis.ZP.rotationDegrees(angle));
        poses.translate(-x, -10.75F / 16, -8.4F / 16);
        submitPart(key, poses, collector, light, overlay, emissive);
        poses.popPose();
    }

    private static void submitPart(StandaloneModelKey<PigmeeModels.Baked> key, PoseStack poses,
            SubmitNodeCollector collector, int light, int overlay, boolean emissive) {
        var model = PigmeeModels.get(key);
        if (model != null) PigmeeModels.submit(model.geometry().getAll(), poses, collector, light, overlay, new int[0], emissive);
    }

    static float rotationFor(BlockState state) {
        if (!state.hasProperty(FumoBlock.FACING)) return 0;
        return switch (state.getValue(FumoBlock.FACING)) {
            case SOUTH -> -180F;
            case WEST -> -270F;
            case EAST -> -90F;
            default -> 0;
        };
    }
}

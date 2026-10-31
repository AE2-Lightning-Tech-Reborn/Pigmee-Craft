package com.moakiee.pigmeecraft.integration.create.client;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.create.RunningWheelBlock;
import com.moakiee.pigmeecraft.integration.create.RunningWheelBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

public final class RunningWheelRenderer implements BlockEntityRenderer<RunningWheelBlockEntity> {
    public static final ModelResourceLocation WHEEL = model("wheel");
    public static final ModelResourceLocation BODY = model("pigmee_body");
    public static final ModelResourceLocation[] LEGS = {model("pigmee_leg_0"), model("pigmee_leg_1"),
            model("pigmee_leg_2"), model("pigmee_leg_3")};

    private static ModelResourceLocation model(String part) {
        return ModelResourceLocation.standalone(PigmeeCraft.id("block/running_wheel/" + part));
    }

    public RunningWheelRenderer(BlockEntityRendererProvider.Context context) {}

    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(WHEEL);
        event.register(BODY);
        for (var leg : LEGS) event.register(leg);
    }

    @Override
    public void render(RunningWheelBlockEntity wheel, float partialTick, PoseStack poses,
            MultiBufferSource buffers, int light, int overlay) {
        Direction facing = wheel.getBlockState().getValue(RunningWheelBlock.HORIZONTAL_FACING);
        float yaw = switch (facing) { case SOUTH -> 180; case WEST -> 90; case EAST -> 270; default -> 0; };
        // Keep the wheel's visible shaft rotation aligned with the world's positive kinetic axis.
        float angle = wheel.renderAngle(partialTick) * (facing == Direction.SOUTH || facing == Direction.WEST ? -1 : 1);
        poses.pushPose();
        poses.translate(.5, .5, .5);
        poses.mulPose(Axis.YP.rotationDegrees(yaw));
        poses.pushPose();
        poses.mulPose(Axis.XP.rotationDegrees(angle));
        poses.translate(-.5, -.5, -.5);
        renderPart(WHEEL, poses, buffers, light, overlay);
        poses.popPose();

        if (wheel.hasPigmee()) {
            boolean running = wheel.getSpeed() != 0 && !wheel.isStriking();
            float stride = running ? Mth.sin(angle * Mth.DEG_TO_RAD * 3) : 0;
            poses.translate(0, -.31 + Math.abs(stride) * .015, 0);
            poses.scale(.65F, .65F, .65F);
            poses.translate(-.5, 0, -.5);
            renderPart(BODY, poses, buffers, light, overlay);
            for (int i = 0; i < LEGS.length; i++) {
                float x = i % 2 == 0 ? 5.5F / 16 : 10.5F / 16;
                float z = i < 2 ? 5F / 16 : 12F / 16;
                poses.pushPose();
                poses.translate(x, 2F / 16, z);
                poses.mulPose(Axis.XP.rotationDegrees(stride * ((i == 0 || i == 3) ? 32 : -32)));
                poses.translate(-x, -2F / 16, -z);
                renderPart(LEGS[i], poses, buffers, light, overlay);
                poses.popPose();
            }
        }
        poses.popPose();
    }

    private static void renderPart(ModelResourceLocation part, PoseStack poses, MultiBufferSource buffers,
            int light, int overlay) {
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(poses.last(), buffers.getBuffer(RenderType.cutoutMipped()),
                null, mc.getModelManager().getModel(part), 1, 1, 1, light, overlay, ModelData.EMPTY, null);
    }
}

package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.block.PigmeeBankBlock;
import com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.fluids.FluidStack;

public final class PigmeeTankBlockEntityRenderer implements BlockEntityRenderer<PigmeeTankBlockEntity, PigmeeTankBlockEntityRenderer.State> {
    public static final StandaloneModelKey<PigmeeModels.Baked> FLOATIE_MODEL = PigmeeModels.key("block/pigmee_tank_floatie");
    private static final float[] LEG_X = {6.85F/16, 9.15F/16, 6.85F/16, 9.15F/16};
    private static final float[] LEG_Z = {6.45F/16, 6.45F/16, 9.55F/16, 9.55F/16};
    private static final float MIN = 2.08F/16, MAX = 13.92F/16, BOTTOM = 2.05F/16, TOP = 13.85F/16;
    public static final class State extends BlockEntityRenderState {
        TextureAtlasSprite sprite;
        int color, fluidLight;
        float top, floatieY, yaw, sway, stride;
        boolean fluid;
    }
    public PigmeeTankBlockEntityRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public State createRenderState() { return new State(); }

    public static int fluidColor(FluidStack fluid) {
        var model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.getFluid().defaultFluidState());
        return model.fluidTintSource() == null ? -1 : model.fluidTintSource().colorAsStack(fluid);
    }

    @Override public void extractRenderState(PigmeeTankBlockEntity tank, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tank, state, partialTick, camera, breakProgress);
        var fluid = tank.storedType();
        long amount = tank.available().longValue();
        state.fluid = !fluid.isEmpty() && amount > 0;
        state.fluidLight = state.lightCoords;
        state.sprite = null;
        state.top = BOTTOM;
        if (state.fluid) {
            var model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.getFluid().defaultFluidState());
            state.sprite = model.stillMaterial().sprite();
            state.color = fluidColor(fluid);
            state.top = Mth.lerp(Mth.clamp((float) amount / PigmeeTankBlockEntity.CAPACITY, .05F, 1), BOTTOM, TOP);
            state.fluidLight = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(state.lightCoords), fluid.getFluid().getFluidType().getLightLevel(fluid)), LightCoordsUtil.sky(state.lightCoords));
        }
        state.yaw = tank.getBlockState().hasProperty(PigmeeBankBlock.FACING) ? switch (tank.getBlockState().getValue(PigmeeBankBlock.FACING)) {
            case SOUTH -> 180F;
            case WEST -> 90F;
            case EAST -> -90F;
            default -> 0;
        } : 0;
        state.sway = state.stride = 0;
        state.floatieY = 2.70F/16;
        if (state.fluid) {
            float time = (tank.getLevel() == null ? 0 : tank.getLevel().getGameTime() + partialTick) + (state.blockPos.hashCode() & 255) * .37F;
            state.floatieY = Mth.clamp(state.top + Mth.sin(time * .09F) * .42F/16, 2.75F/16, 10F/16);
            state.sway = Mth.sin(time * .065F) * 4.5F;
            state.yaw += Mth.sin(time * .025F) * 18;
            state.stride = Mth.sin(time * .24F);
        }
    }

    @Override public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.fluid && state.sprite != null) {
            collector.submitCustomGeometry(
                    poses, Sheets.translucentBlockItemSheet(),
                    (pose, vertices) -> fluidBox(state, pose, vertices)
            );
        }
        poses.pushPose();
        poses.translate(.5F, state.floatieY, .5F);
        poses.rotateDegrees(Axis.YP, state.yaw);
        poses.rotateDegrees(Axis.ZP, state.sway);
        poses.translate(-.5F, 0, -.5F);
        var body = PigmeeModels.get(FLOATIE_MODEL);
        if (body != null) PigmeeModels.submit(body.geometry().getAll(), poses, collector, state.fluidLight, 0, new int[0], false);
        for (int i = 0; i < 4; i++) {
            var leg = PigmeeModels.get(PigmeeModels.key("block/pigmee_tank/floatie_leg_" + i));
            if (leg == null) continue;
            poses.pushPose();
            poses.translate(LEG_X[i], .25F/16, LEG_Z[i]);
            poses.rotateDegrees(Axis.XP, state.stride * (i == 0 || i == 3 ? 28 : -28));
            poses.translate(-LEG_X[i], -.25F/16, -LEG_Z[i]);
            PigmeeModels.submit(leg.geometry().getAll(), poses, collector, state.fluidLight, 0, new int[0], false);
            poses.popPose();
        }
        poses.popPose();
    }

    private static void fluidBox(State state, PoseStack.Pose pose, VertexConsumer vertices) {
        float top = state.top;
        float[][][] faces = {
            {{MIN,top,MIN},{MIN,top,MAX},{MAX,top,MAX},{MAX,top,MIN}},
            {{MIN,top,MIN},{MAX,top,MIN},{MAX,BOTTOM,MIN},{MIN,BOTTOM,MIN}},
            {{MAX,top,MAX},{MIN,top,MAX},{MIN,BOTTOM,MAX},{MAX,BOTTOM,MAX}},
            {{MIN,top,MAX},{MIN,top,MIN},{MIN,BOTTOM,MIN},{MIN,BOTTOM,MAX}},
            {{MAX,top,MIN},{MAX,top,MAX},{MAX,BOTTOM,MAX},{MAX,BOTTOM,MIN}}
        };
        float[][] normals = {{0,1,0},{0,0,-1},{0,0,1},{-1,0,0},{1,0,0}};
        for (int face = 0; face < faces.length; face++) {
            float shade = face == 0 ? 1 : face < 3 ? .88F : .78F;
            float v1 = face == 0 ? state.sprite.getV1() : Mth.lerp(Mth.clamp((top-BOTTOM)/(TOP-BOTTOM), .02F, 1), state.sprite.getV0(), state.sprite.getV1());
            for (int i = 0; i < 4; i++) {
                var p = faces[face][i];
                float alpha = (state.color >>> 24) / 255F;
                vertices.addVertex(pose.pose(), p[0], p[1], p[2])
                        .setColor((state.color >> 16 & 255)/255F*shade, (state.color >> 8 & 255)/255F*shade, (state.color & 255)/255F*shade, alpha <= .01F ? 1 : alpha)
                        .setUv(i == 0 || i == 3 ? state.sprite.getU0() : state.sprite.getU1(), i < 2 ? state.sprite.getV0() : v1)
                        .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                        .setLight(state.fluidLight).setNormal(pose, normals[face][0], normals[face][1], normals[face][2]);
            }
        }
    }
}

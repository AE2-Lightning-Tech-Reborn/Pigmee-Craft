package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.block.FumoBlock;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class FumoBlockRenderer implements BlockEntityRenderer<FumoBlockEntity, FumoBlockRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        BlockState modelState;
        List<BakedQuad> quads = List.of();
        int[] colors = new int[0];
        float angle;
        public float time;
        boolean spinning;
        List<List<BakedQuad>> satellites = List.of();
        List<int[]> satelliteColors = List.of();
    }

    public FumoBlockRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(FumoBlockEntity entity, State state, float partialTick, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, camera, breakProgress);
        state.spinning = entity.isSpinning();
        state.angle = entity.getRenderYRot(partialTick);
        state.modelState = entity.getBlockState();
        if (state.spinning && state.modelState.hasProperty(FumoBlock.FACING)) state.modelState = state.modelState.setValue(FumoBlock.FACING, Direction.NORTH);
        var level = entity.getLevel() instanceof BlockAndTintGetter getter ? getter : BlockAndTintGetter.EMPTY;
        state.quads = PigmeeModels.block(state.modelState, level, state.blockPos);
        state.colors = PigmeeModels.colors(state.modelState, level, state.blockPos);
        if (state.modelState.is(PigmeeFumos.WORLD_PIGMEE.get())) {
            var satellites = List.of(net.minecraft.world.level.block.Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.PINK).defaultBlockState(),
                    net.minecraft.world.level.block.Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE).defaultBlockState(),
                    net.minecraft.world.level.block.Blocks.GOLD_BLOCK.defaultBlockState());
            state.satellites = satellites.stream().map(block -> PigmeeModels.block(block, BlockAndTintGetter.EMPTY, state.blockPos)).toList();
            state.satelliteColors = satellites.stream().map(block -> PigmeeModels.colors(block, BlockAndTintGetter.EMPTY, state.blockPos)).toList();
        } else {
            state.satellites = List.of();
            state.satelliteColors = List.of();
        }
        state.time = entity.getLevel() == null ? 0 : entity.getLevel().getGameTime() + partialTick;
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        poses.pushPose();
        if (state.spinning) {
            poses.translate(.5F, 0, .5F);
            poses.rotateDegrees(Axis.YP, state.angle);
            poses.translate(-.5F, 0, -.5F);
        }
        if (state.modelState.is(PigmeeFumos.FLYING_PIGMEE_FUMO.get())) {
            FlyingPigmeeRendererHelper.submitBlock(state.modelState, state.time + (state.blockPos.hashCode() & 255) * .29F,
                    poses, collector, state.lightCoords, 0);
        } else if (state.modelState.is(PigmeeFumos.RAINBOW_PIGMEE_FUMO.get()) || state.modelState.is(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO.get())) {
            Direction facing = state.modelState.getValue(FumoBlock.FACING);
            if (state.modelState.is(PigmeeFumos.RAINBOW_PIGMEE_FUMO.get())) RainbowPigmeeSurfaceLayer.submit(state.quads, facing, poses, collector);
            else HyperdimensionalPigmeePortalLayer.submit(state.quads, poses, collector);
            HyperdimensionalPigmeeTextureLayer.submit(FlyingPigmeeRendererHelper.rotationFor(state.modelState), poses, collector, 0);
        } else PigmeeModels.submit(state.quads, poses, collector, state.lightCoords, 0, state.colors, false);
        if (state.modelState.is(PigmeeFumos.WORLD_PIGMEE.get())) {
            float angle = state.time * 1.1F;
            for (int i = 0; i < state.satellites.size(); i++) {
                poses.pushPose();
                poses.translate(.5, .18, .5);
                poses.rotateDegrees(Axis.YP, angle + i * 120);
                poses.translate(.49, .045 * Math.sin(Math.toRadians(angle * 2 + i * 120)), 0);
                poses.scale(.105F, .105F, .105F);
                poses.translate(-.5, -.5, -.5);
                PigmeeModels.submit(state.satellites.get(i), poses, collector, state.lightCoords, 0, state.satelliteColors.get(i), false);
                poses.popPose();
            }
        }
        poses.popPose();
    }
}

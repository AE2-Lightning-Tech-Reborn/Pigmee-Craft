package com.moakiee.pigmeecraft.client.render;

import appeng.core.particles.ParticleTypes;
import appeng.core.AEConfig;
import com.moakiee.pigmeecraft.blockentity.PigmeeMolecularAssemblerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

public final class PigmeeMolecularAssemblerRenderer implements BlockEntityRenderer<PigmeeMolecularAssemblerBlockEntity, PigmeeMolecularAssemblerRenderer.State> {
    public static final StandaloneModelKey<PigmeeModels.Baked> LIGHTS_MODEL = PigmeeModels.key("block/pigmee_molecular_assembler_lights");
    private final RandomSource random = RandomSource.create();
    public static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        boolean powered, blockItem;
    }
    public PigmeeMolecularAssemblerRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(PigmeeMolecularAssemblerBlockEntity entity, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, camera, breakProgress);
        state.powered = entity.isPowered();
        state.item.clear();
        var status = entity.getAnimationStatus();
        if (status == null) return;
        var minecraft = Minecraft.getInstance();
        if (!minecraft.isPaused()) {
            float delta = minecraft.getDeltaTracker().getGameTimeDeltaTicks();
            status.setAccumulatedTicks(status.getAccumulatedTicks() + delta);
            status.setTicksUntilParticles(status.getTicksUntilParticles() - delta);
            if (status.isExpired()) entity.setAnimationStatus(null);
            if (status.getTicksUntilParticles() <= 0) {
                status.setTicksUntilParticles(4);
                if (AEConfig.instance().isEnableEffects()) {
                    var pos = Vec3.atCenterOf(entity.getBlockPos());
                    for (int i = 0; i < (int) Math.ceil(status.getSpeed()/5D); i++) entity.getLevel().addParticle(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.CRAFTING, net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(status.getIs())), pos.x, pos.y, pos.z, 0, 0, 0);
                }
            }
        }
        state.blockItem = status.getIs().getItem() instanceof BlockItem;
        minecraft.getItemModelResolver().updateForTopItem(state.item, status.getIs(), ItemDisplayContext.GROUND, entity.getLevel(), null, 0);
    }

    @Override public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.powered) {
            var lights = PigmeeModels.get(LIGHTS_MODEL);
            if (lights != null) PigmeeModels.submit(lights.geometry().getAll(), poses, collector, state.lightCoords, 0, new int[0], false);
        }
        if (!state.item.isEmpty()) {
            poses.pushPose();
            poses.translate(.5F, state.blockItem ? .3F : .2F, .5F);
            state.item.submit(poses, collector, state.lightCoords, 0, 0);
            poses.popPose();
        }
    }
}

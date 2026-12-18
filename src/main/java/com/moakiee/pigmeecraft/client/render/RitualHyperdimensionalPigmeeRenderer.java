package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.entity.RitualHyperdimensionalPigmeeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.item.ItemEntity;

public final class RitualHyperdimensionalPigmeeRenderer extends ItemEntityRenderer {
    private static final class State extends ItemEntityRenderState { float scale = 1; }
    public RitualHyperdimensionalPigmeeRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ItemEntityRenderState createRenderState() { return new State(); }

    @Override public void extractRenderState(ItemEntity entity, ItemEntityRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        ((State) state).scale = entity instanceof RitualHyperdimensionalPigmeeEntity ritual ? ritual.getCeremonyScale(partialTick) : 1;
    }

    @Override public void submit(ItemEntityRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        poses.pushPose();
        float scale = ((State) state).scale;
        poses.scale(scale, scale, scale);
        super.submit(state, poses, collector, camera);
        poses.popPose();
    }
}

package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

@EventBusSubscriber(modid = PigmeeCraft.MODID, value = Dist.CLIENT)
public final class RainbowPigmeeShader {
    static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(PigmeeCraft.id("pipeline/rainbow_pigmee"))
            .withVertexShader(PigmeeCraft.id("core/rainbow_pigmee"))
            .withFragmentShader(PigmeeCraft.id("core/rainbow_pigmee"))
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS)
            .withDepthStencilState(DepthStencilState.DEFAULT).build();
    static final RenderType TYPE = RenderType.create("pigmeecraft_rainbow_pigmee", RenderSetup.builder(PIPELINE).createRenderSetup());
    private static boolean registered;
    private RainbowPigmeeShader() {}

    public static boolean isLoaded() {
        return registered && com.mojang.blaze3d.systems.RenderSystem.getDevice().precompilePipeline(PIPELINE).isValid();
    }

    @SubscribeEvent
    public static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
        registered = true;
    }
}

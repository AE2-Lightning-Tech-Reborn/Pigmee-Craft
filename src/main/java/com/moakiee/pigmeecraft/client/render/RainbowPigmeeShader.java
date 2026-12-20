package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

@EventBusSubscriber(modid = PigmeeCraft.MODID, value = Dist.CLIENT)
public final class RainbowPigmeeShader {
    static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withLocation(PigmeeCraft.id("pipeline/rainbow_pigmee"))
            .withVertexShader(PigmeeCraft.id("core/rainbow_pigmee"))
            .withFragmentShader(PigmeeCraft.id("core/rainbow_pigmee"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .build();
    static final RenderType TYPE = RenderType.create("pigmeecraft_rainbow_pigmee", RenderSetup.builder(PIPELINE).createRenderSetup());
    private static boolean registered;
    private RainbowPigmeeShader() {}

    public static boolean isLoaded() {
        return registered && RenderSystem.getCompiledPipelineNullable(PIPELINE) != null;
    }

    @SubscribeEvent
    public static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
        registered = true;
    }
}

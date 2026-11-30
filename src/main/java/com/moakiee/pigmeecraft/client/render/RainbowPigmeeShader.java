package com.moakiee.pigmeecraft.client.render;

import java.io.IOException;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.RegisterShadersEvent;

/** The local tick offset is interpolated before colour evaluation, once per surface pixel. */
@EventBusSubscriber(modid = com.moakiee.pigmeecraft.PigmeeCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RainbowPigmeeShader {
    private static ShaderInstance shader;

    private RainbowPigmeeShader() {
    }

    static ShaderInstance get() {
        if (shader instanceof TickShader tickShader) {
            tickShader.updateAnimationTicks();
        }
        return shader;
    }

    public static boolean isLoaded() {
        return shader != null;
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new TickShader(event.getResourceProvider()), loaded -> shader = loaded);
    }

    private static final class TickShader extends ShaderInstance {
        private final Uniform animationTicks;

        TickShader(ResourceProvider resources) throws IOException {
            super(resources, new ResourceLocation(com.moakiee.pigmeecraft.PigmeeCraft.MODID, "rainbow_pigmee"),
                    DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP);
            animationTicks = getUniform("AnimationTicks");
        }

        void updateAnimationTicks() {
            if (animationTicks != null) {
                animationTicks.set((float) RainbowPigmeeColors.animationTicks());
            }
        }
    }
}

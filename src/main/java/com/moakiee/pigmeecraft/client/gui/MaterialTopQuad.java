package com.moakiee.pigmeecraft.client.gui;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.joml.Matrix3x2f;

/** Projects model top faces onto the dimension editor's paint grid. */
public record MaterialTopQuad(BakedQuad quad, Matrix3x2f pose, int x, int y, int size,
        int color, TextureSetup textureSetup, ScreenRectangle bounds) implements GuiElementRenderState {
    public static void submit(GuiGraphicsExtractor graphics, BakedQuad quad, int x, int y, int size, int color) {
        var texture = Minecraft.getInstance().getTextureManager().getTexture(quad.materialInfo().sprite().atlasLocation());
        var pose = new Matrix3x2f(graphics.pose());
        graphics.submitGuiElementRenderState(new MaterialTopQuad(quad, pose, x, y, size, color,
                TextureSetup.singleTexture(texture.getTextureView(), texture.getSampler()),
                new ScreenRectangle(x, y, size, size).transformMaxBounds(pose)));
    }

    @Override public RenderPipeline pipeline() { return RenderPipelines.GUI_TEXTURED; }
    @Override public ScreenRectangle scissorArea() { return null; }
    @Override public void buildVertices(VertexConsumer vertices) {
        for (int i = 0; i < 4; i++) {
            var position = quad.position(i);
            vertices.addVertexWith2DPose(pose, x + size * position.x(), y + size * position.z())
                    .setUv(UVPair.unpackU(quad.packedUV(i)), UVPair.unpackV(quad.packedUV(i))).setColor(color);
        }
    }
}

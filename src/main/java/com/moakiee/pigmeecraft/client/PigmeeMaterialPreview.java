package com.moakiee.pigmeecraft.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.IQuadTransformer;

/** Top-face rendering shared by the dimension preview, swatches and painting grid. */
final class PigmeeMaterialPreview {
    private final Map<Block, MaterialPreview> materialPreviews = new HashMap<>();

    void draw(GuiGraphics graphics, Block block, int x, int y, int size) {
        var minecraft = Minecraft.getInstance();
        BlockState state = block.defaultBlockState();
        BakedModel model = minecraft.getBlockRenderer().getBlockModel(state);
        MaterialPreview preview = materialPreviews.get(block);
        if (preview == null || preview.model() != model) {
            var quads = new ArrayList<>(model.getQuads(state, Direction.UP, RandomSource.create(42L)));
            for (BakedQuad quad : model.getQuads(state, null, RandomSource.create(42L))) {
                if (quad.getDirection() == Direction.UP) quads.add(quad);
            }
            preview = new MaterialPreview(model, quads);
            materialPreviews.put(block, preview);
        }
        if (preview.quads().isEmpty()) {
            graphics.blit(x, y, 0, size, size, model.getParticleIcon());
            return;
        }
        var pose = graphics.pose().last().pose();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        for (BakedQuad quad : preview.quads()) {
            int color = quad.isTinted() ? minecraft.getBlockColors().getColor(state, null, null, quad.getTintIndex()) : -1;
            RenderSystem.setShaderTexture(0, quad.getSprite().atlasLocation());
            var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int[] vertices = quad.getVertices();
            // Project the top face onto the GUI's X/Z grid using the model's atlas UVs.
            for (int vertex = 0; vertex < vertices.length; vertex += IQuadTransformer.STRIDE) {
                int pos = vertex + IQuadTransformer.POSITION;
                int uv = vertex + IQuadTransformer.UV0;
                buffer.addVertex(pose, x + size * Float.intBitsToFloat(vertices[pos]),
                                y + size * Float.intBitsToFloat(vertices[pos + 2]), 0)
                        .setUv(Float.intBitsToFloat(vertices[uv]), Float.intBitsToFloat(vertices[uv + 1]))
                        .setColor(color | 0xff000000);
            }
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        }
    }

    private record MaterialPreview(BakedModel model, List<BakedQuad> quads) {}
}

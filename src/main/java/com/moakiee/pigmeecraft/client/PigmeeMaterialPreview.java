package com.moakiee.pigmeecraft.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class PigmeeMaterialPreview {
    private final Map<Block, MaterialPreview> materialPreviews = new HashMap<>();
    void draw(GuiGraphicsExtractor graphics, Block block, int x, int y, int size) {
        BlockState state = block.defaultBlockState();
        var model = net.minecraft.client.Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        MaterialPreview preview = materialPreviews.get(block);
        if (preview == null || preview.model() != model) {
            var quads = com.moakiee.pigmeecraft.client.render.PigmeeModels.block(state,
                    net.minecraft.client.renderer.block.BlockAndTintGetter.EMPTY, net.minecraft.core.BlockPos.ZERO)
                    .stream().filter(quad -> quad.direction() == Direction.UP).toList();
            preview = new MaterialPreview(model, quads);
            materialPreviews.put(block, preview);
        }
        if (preview.quads().isEmpty()) {
            graphics.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
                    model.particleMaterial(net.minecraft.client.renderer.block.BlockAndTintGetter.EMPTY, net.minecraft.core.BlockPos.ZERO, state).sprite(), x, y, size, size);
            return;
        }
        int[] colors = com.moakiee.pigmeecraft.client.render.PigmeeModels.colors(state,
                net.minecraft.client.renderer.block.BlockAndTintGetter.EMPTY, net.minecraft.core.BlockPos.ZERO);
        for (var quad : preview.quads()) {
            var info = quad.materialInfo();
            int color = info.isTinted() && info.tintIndex() < colors.length ? colors[info.tintIndex()] : -1;
            com.moakiee.pigmeecraft.client.gui.MaterialTopQuad.submit(graphics, quad, x, y, size, color | 0xff000000);
        }
    }

    private record MaterialPreview(BlockStateModel model, List<BakedQuad> quads) {}

}

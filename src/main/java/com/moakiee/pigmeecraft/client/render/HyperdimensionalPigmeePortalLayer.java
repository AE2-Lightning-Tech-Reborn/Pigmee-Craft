package com.moakiee.pigmeecraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.geometry.BakedQuad;

final class HyperdimensionalPigmeePortalLayer {
    private HyperdimensionalPigmeePortalLayer() {}

    static void submit(List<BakedQuad> quads, PoseStack poses, SubmitNodeCollector collector) {
        collector.submitCustomGeometry(poses, RenderTypes.endPortal(), (pose, consumer) -> {
            for (var quad : quads) {
                var direction = quad.direction();
                for (int i = 0; i < 4; i++) {
                    var vertex = quad.position(i);
                    consumer.addVertex(pose.pose(), vertex.x() + direction.getStepX() * .002F,
                            vertex.y() + direction.getStepY() * .002F, vertex.z() + direction.getStepZ() * .002F);
                }
            }
        });
    }
}

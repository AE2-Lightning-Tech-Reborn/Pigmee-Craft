package com.moakiee.pigmeecraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;

final class RainbowPigmeeSurfaceLayer {
    private RainbowPigmeeSurfaceLayer() {}

    static void submit(List<BakedQuad> quads, Direction facing, PoseStack poses, SubmitNodeCollector collector) {
        collector.submitCustomGeometry(poses, RainbowPigmeeShader.TYPE, (pose, consumer) -> {
            for (var quad : quads) {
                var side = quad.direction();
                float shade = switch (side) {
                    case UP -> 1;
                    case DOWN -> .5F;
                    case NORTH, SOUTH -> .8F;
                    case EAST, WEST -> .6F;
                };
                for (int i = 0; i < 4; i++) {
                    var vertex = quad.position(i);
                    float x = vertex.x(), y = vertex.y(), z = vertex.z();
                    float u = side.getAxis() == Direction.Axis.X ? z : x;
                    float v = side.getAxis() == Direction.Axis.Y ? z : y;
                    float depth = switch (facing) {
                        case SOUTH -> 1-z;
                        case EAST -> 1-x;
                        case WEST -> x;
                        default -> z;
                    };
                    consumer.addVertex(pose.pose(), x + side.getStepX() * .002F,
                            y + side.getStepY() * .002F, z + side.getStepZ() * .002F)
                            .setUv(u, v).setColor(shade, shade, shade, 1)
                            .setUv2(Math.round(depth * 4096), Math.round(y * 4096));
                }
            }
        });
    }
}

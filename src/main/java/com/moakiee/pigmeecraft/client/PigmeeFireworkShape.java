package com.moakiee.pigmeecraft.client;

import com.moakiee.pigmeecraft.firework.PigmeeFireworks;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.particle.FireworkParticles;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.FireworkShapeFactoryRegistry;

/** Front silhouette of the Pigmee doll: square body, short feet, eyes and rectangular snout. */
public final class PigmeeFireworkShape {
    private static final RandomSource RANDOM = RandomSource.create();
    private static final double SPEED = 0.5;
    private static final double[][][] CONTOURS = {
        {{-1, 1}, {1, 1}, {1, -.75}, {.8, -.75}, {.8, -1}, {.35, -1},
                {.35, -.75}, {-.35, -.75}, {-.35, -1}, {-.8, -1}, {-.8, -.75}, {-1, -.75}, {-1, 1}},
        {{-.62, .38}, {-.62, .15}},
        {{.62, .38}, {.62, .15}},
        {{-.45, -.1}, {.45, -.1}, {.45, -.5}, {-.45, -.5}, {-.45, -.1}},
        {{-.18, -.23}, {-.18, -.37}},
        {{.18, -.23}, {.18, -.37}}
    };

    private PigmeeFireworkShape() {}

    public static void register() {
        FireworkShapeFactoryRegistry.register(PigmeeFireworks.shape(), PigmeeFireworkShape::build);
    }

    private static void build(FireworkParticles.Starter starter, boolean trail, boolean flicker,
                              int[] colors, int[] fadeColors) {
        var origin = starter.getPos();
        var palette = IntList.of(colors);
        var fades = IntList.of(fadeColors);
        double angle = RANDOM.nextDouble() * Math.PI;
        // Like the creeper shape, use three closely spaced planes. All facial strokes share a plane.
        for (int plane = 0; plane < 3; plane++) {
            double yaw = angle + plane * Math.PI * .034;
            for (var contour : CONTOURS) {
                for (int segment = 1; segment < contour.length; segment++) {
                    var from = contour[segment - 1];
                    var to = contour[segment];
                    int steps = Math.max(1, (int) Math.ceil(Math.hypot(to[0] - from[0], to[1] - from[1]) / .12));
                    for (int step = 0; step <= steps; step++) {
                        double t = (double) step / steps;
                        double x = (from[0] + (to[0] - from[0]) * t) * SPEED;
                        double y = (from[1] + (to[1] - from[1]) * t) * SPEED;
                        starter.createParticle(origin.x, origin.y, origin.z,
                                x * Math.cos(yaw), y, x * Math.sin(yaw), palette, fades, trail, flicker);
                    }
                }
            }
        }
    }
}

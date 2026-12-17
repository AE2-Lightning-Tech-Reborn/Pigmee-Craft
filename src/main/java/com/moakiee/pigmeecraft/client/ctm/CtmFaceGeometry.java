package com.moakiee.pigmeecraft.client.ctm;

import com.mojang.blaze3d.platform.Transparency;
import java.util.EnumMap;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Per-face geometry for Mekanism-style compact CTM.
 */
public final class CtmFaceGeometry {
    public static final int UP = 0;
    public static final int RIGHT = 1;
    public static final int DOWN = 2;
    public static final int LEFT = 3;

    private static final EnumMap<Direction, Vector3f[]> CORNERS = buildCorners();
    private static final EnumMap<Direction, Direction[]> NEIGHBORS = buildNeighbors();

    private CtmFaceGeometry() {}

    public static Direction neighborDir(Direction face, int edge) {
        return NEIGHBORS.get(face)[edge];
    }

    public static BlockPos cornerPos(BlockPos pos, Direction face, CtmTileSelector.Quadrant quadrant) {
        return switch (quadrant) {
            case TOP_LEFT -> pos.relative(neighborDir(face, UP)).relative(neighborDir(face, LEFT));
            case TOP_RIGHT -> pos.relative(neighborDir(face, UP)).relative(neighborDir(face, RIGHT));
            case BOTTOM_RIGHT -> pos.relative(neighborDir(face, DOWN)).relative(neighborDir(face, RIGHT));
            case BOTTOM_LEFT -> pos.relative(neighborDir(face, DOWN)).relative(neighborDir(face, LEFT));
        };
    }

    public static BakedQuad fullFace(Direction side, Material.Baked material, Transparency transparency,
            float offset, int tintIndex, @Nullable SlabType slabType) {
        Vector3f[] c = CORNERS.get(side);
        Vec3i n = side.getUnitVec3i();
        return quad(
                side,
                mapSlab(offset(c[0], n, offset), slabType),
                mapSlab(offset(c[1], n, offset), slabType),
                mapSlab(offset(c[2], n, offset), slabType),
                mapSlab(offset(c[3], n, offset), slabType),
                material,
                transparency,
                0f, 0f, 1f, 1f,
                tintIndex);
    }

    static BakedQuad quadrant(Direction side, int sq, int tq, CtmTileSelector.Tile tile,
            Material.Baked material, Transparency transparency, int tintIndex, @Nullable SlabType slabType) {
        Vector3f[] c = CORNERS.get(side);
        float s0 = sq * 0.5f, s1 = s0 + 0.5f;
        float t0 = tq * 0.5f, t1 = t0 + 0.5f;
        Vector3f tl = mapSlab(lerp(c, s0, t0), slabType);
        Vector3f bl = mapSlab(lerp(c, s0, t1), slabType);
        Vector3f br = mapSlab(lerp(c, s1, t1), slabType);
        Vector3f tr = mapSlab(lerp(c, s1, t0), slabType);
        float step = 1f / tile.source().gridSize();
        float u0 = tile.x() * step, u1 = u0 + step;
        float v0 = tile.y() * step, v1 = v0 + step;
        return quad(side, tl, bl, br, tr, material, transparency, u0, v0, u1, v1, tintIndex);
    }

    private static Vector3f mapSlab(Vector3f point, @Nullable SlabType slabType) {
        if (slabType == null || slabType == SlabType.DOUBLE) {
            return point;
        }
        float y = point.y * 0.5F + (slabType == SlabType.TOP ? 0.5F : 0.0F);
        return new Vector3f(point.x, y, point.z);
    }

    private static Vector3f lerp(Vector3f[] c, float s, float t) {
        Vector3f tl = c[0], bl = c[1], tr = c[3];
        return new Vector3f(
                tl.x + s * (tr.x - tl.x) + t * (bl.x - tl.x),
                tl.y + s * (tr.y - tl.y) + t * (bl.y - tl.y),
                tl.z + s * (tr.z - tl.z) + t * (bl.z - tl.z));
    }

    private static Vector3f offset(Vector3f point, Vec3i normal, float amount) {
        return new Vector3f(
                point.x + normal.getX() * amount,
                point.y + normal.getY() * amount,
                point.z + normal.getZ() * amount);
    }

    private static BakedQuad quad(Direction side, Vector3f tl, Vector3f bl, Vector3f br, Vector3f tr,
            Material.Baked material, Transparency transparency, float u0, float v0, float u1, float v1,
            int tintIndex) {
        TextureAtlasSprite sprite = material.sprite();
        QuadBakingVertexConsumer builder = new QuadBakingVertexConsumer();
        builder.setSprite(material, transparency);
        builder.setDirection(side);
        builder.setTintIndex(tintIndex);
        Vec3i n = side.getUnitVec3i();
        putVertex(builder, n, tl, sprite, u0, v0);
        putVertex(builder, n, bl, sprite, u0, v1);
        putVertex(builder, n, br, sprite, u1, v1);
        putVertex(builder, n, tr, sprite, u1, v0);
        return builder.bakeQuad();
    }

    private static void putVertex(QuadBakingVertexConsumer builder, Vec3i normal, Vector3f pos,
            TextureAtlasSprite sprite, float u, float v) {
        builder.addVertex(pos.x, pos.y, pos.z);
        builder.setColor(1f, 1f, 1f, 1f);
        builder.setNormal(normal.getX(), normal.getY(), normal.getZ());
        builder.setUv(sprite.getU(u), sprite.getV(v));
    }

    private static EnumMap<Direction, Vector3f[]> buildCorners() {
        EnumMap<Direction, Vector3f[]> map = new EnumMap<>(Direction.class);
        for (Direction facing : Direction.values()) {
            float o = facing.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? 0f : 1f;
            Vector3f[] corners = switch (facing.getAxis()) {
                case X -> new Vector3f[] { new Vector3f(o, 1, 1), new Vector3f(o, 0, 1),
                        new Vector3f(o, 0, 0), new Vector3f(o, 1, 0) };
                case Y -> new Vector3f[] { new Vector3f(1, o, 1), new Vector3f(1, o, 0),
                        new Vector3f(0, o, 0), new Vector3f(0, o, 1) };
                case Z -> new Vector3f[] { new Vector3f(0, 1, o), new Vector3f(0, 0, o),
                        new Vector3f(1, 0, o), new Vector3f(1, 1, o) };
            };
            if (facing.getAxisDirection() == Direction.AxisDirection.NEGATIVE) {
                corners = new Vector3f[] { corners[3], corners[2], corners[1], corners[0] };
            }
            map.put(facing, corners);
        }
        return map;
    }

    private static EnumMap<Direction, Direction[]> buildNeighbors() {
        EnumMap<Direction, Direction[]> map = new EnumMap<>(Direction.class);
        map.put(Direction.DOWN, new Direction[] { Direction.SOUTH, Direction.EAST, Direction.NORTH, Direction.WEST });
        map.put(Direction.UP, new Direction[] { Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST });
        map.put(Direction.NORTH, new Direction[] { Direction.UP, Direction.WEST, Direction.DOWN, Direction.EAST });
        map.put(Direction.SOUTH, new Direction[] { Direction.UP, Direction.EAST, Direction.DOWN, Direction.WEST });
        map.put(Direction.WEST, new Direction[] { Direction.UP, Direction.SOUTH, Direction.DOWN, Direction.NORTH });
        map.put(Direction.EAST, new Direction[] { Direction.UP, Direction.NORTH, Direction.DOWN, Direction.SOUTH });
        return map;
    }
}

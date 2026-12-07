package com.moakiee.pigmeecraft.client.ctm;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraftforge.client.model.data.ModelData;
import org.junit.jupiter.api.Test;

/** Cached quads must match the geometry the model used to bake on every call. */
class ConnectedTextureBakedModelTest {
    private static final float OVERLAY_OFFSET = 1.0F / 1024.0F;
    private static final RandomSource RANDOM = RandomSource.create(1);
    private static final Direction[] SIDES_AND_UNCULLED = {null, Direction.DOWN, Direction.UP,
            Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private static final class Sprite extends TextureAtlasSprite {
        Sprite(String name, int x) {
            super(new ResourceLocation("textures/atlas/blocks.png"),
                    new SpriteContents(new ResourceLocation("pigmeecraft", name), new FrameSize(16, 16),
                            new NativeImage(16, 16, false), AnimationMetadataSection.EMPTY),
                    256, 256, x, 0);
        }
    }

    private final TextureAtlasSprite base = new Sprite("base", 0);
    private final TextureAtlasSprite ctm = new Sprite("ctm", 16);
    private final TextureAtlasSprite overlay = new Sprite("overlay", 32);

    @Test void blockFacesMatchFreshGeometryForEveryConnection() {
        for (var withOverlay : new TextureAtlasSprite[] {null, overlay}) {
            var model = new ConnectedTextureBakedModel(base, ctm, withOverlay, ConnectionPredicates.SAME_BLOCK,
                    null, true, true, true, ItemTransforms.NO_TRANSFORMS, 0);
            for (var side : Direction.values()) for (int edges = 0; edges < 16; edges++) for (int corners = 0; corners < 16; corners++) {
                var data = connection(side, false, edges, corners);
                var quads = model.getQuads(null, side, RANDOM, data, null);
                assertQuads(expectedFace(side, edges, corners, withOverlay), quads);
                assertSameInstances(quads, model.getQuads(null, side, RANDOM, data, null));
            }
        }
    }

    @Test void culledUnculledAndItemFacesKeepTheirContract() {
        var model = new ConnectedTextureBakedModel(base, ctm, overlay, ConnectionPredicates.SAME_BLOCK,
                null, true, true, true, ItemTransforms.NO_TRANSFORMS, 0);
        for (var side : Direction.values()) {
            assertTrue(model.getQuads(null, side, RANDOM, connection(side, true, 15, 15), null).isEmpty());
            assertQuads(List.of(CtmFaceGeometry.fullFace(side, base, 0.0F, 0), CtmFaceGeometry.fullFace(side, overlay, OVERLAY_OFFSET)),
                    model.getQuads(null, side, RANDOM, ModelData.EMPTY, null));
        }
        assertTrue(model.getQuads(null, null, RANDOM, ModelData.EMPTY, null).isEmpty());
    }

    @Test void slabsMatchSquashedGeometry() {
        for (var type : SlabType.values()) {
            var model = new ConnectedSlabBakedModel(base, ctm, overlay, null, true, true, true,
                    ItemTransforms.NO_TRANSFORMS, type, 0);
            Direction inset = type == SlabType.BOTTOM ? Direction.UP : type == SlabType.TOP ? Direction.DOWN : null;
            for (var side : SIDES_AND_UNCULLED) {
                Direction source = type == SlabType.DOUBLE || side != null ? side : inset;
                boolean empty = source == null || side != null && side == inset;
                for (int edges = 0; edges < 16; edges += 5) for (int corners = 0; corners < 16; corners += 3) {
                    var data = source == null ? ModelData.EMPTY : connection(source, false, edges, corners);
                    var quads = model.getQuads(null, side, RANDOM, data, null);
                    if (empty) {
                        assertTrue(quads.isEmpty(), type + " " + side);
                        continue;
                    }
                    assertQuads(squash(expectedFace(source, edges, corners, overlay), type), quads);
                }
                if (!empty) {
                    var item = model.getQuads(null, side, RANDOM, ModelData.EMPTY, null);
                    assertQuads(squash(List.of(CtmFaceGeometry.fullFace(source, base, 0.0F, 0),
                            CtmFaceGeometry.fullFace(source, overlay, OVERLAY_OFFSET)), type), item);
                    assertSameInstances(item, model.getQuads(null, side, RANDOM, ModelData.EMPTY, null));
                }
            }
        }
    }

    @Test void fullFaceSpansTheAtlasSprite() {
        for (Direction side : Direction.values()) {
            var quad = CtmFaceGeometry.fullFace(side, base, 0.0F, 0);
            int[] vertices = quad.getVertices();
            int stride = vertices.length / 4;
            for (int i = 0; i < 4; i++) {
                float u = Float.intBitsToFloat(vertices[i * stride + 4]);
                float v = Float.intBitsToFloat(vertices[i * stride + 5]);
                assertTrue(u == base.getU0() || u == base.getU1());
                assertTrue(v == base.getV0() || v == base.getV1());
            }
            assertNotEquals(vertices[4], vertices[2 * stride + 4]);
            assertNotEquals(vertices[5], vertices[2 * stride + 5]);
        }
    }

    private static ModelData connection(Direction side, boolean culled, int edges, int corners) {
        boolean[] faceCulled = new boolean[6];
        int[] edgeMasks = new int[6], cornerMasks = new int[6];
        faceCulled[side.get3DDataValue()] = culled;
        edgeMasks[side.get3DDataValue()] = edges;
        cornerMasks[side.get3DDataValue()] = corners;
        return ModelData.builder().with(ConnectedTextureBakedModel.CONNECTION,
                new CtmConnectionState(faceCulled, edgeMasks, cornerMasks)).build();
    }

    /** The per-call baking that the cache replaced. */
    private List<BakedQuad> expectedFace(Direction side, int edges, int corners, TextureAtlasSprite withOverlay) {
        var quads = new ArrayList<BakedQuad>();
        for (int sq = 0; sq < 2; sq++) for (int tq = 0; tq < 2; tq++) {
            var tile = CtmTileSelector.select(CtmTileSelector.quadrant(sq, tq), edges, corners);
            quads.add(CtmFaceGeometry.quadrant(side, sq, tq, tile, tile.source() == CtmTileSelector.Source.BASE ? base : ctm, 0));
        }
        if (withOverlay != null) quads.add(CtmFaceGeometry.fullFace(side, withOverlay, OVERLAY_OFFSET));
        return quads;
    }

    private static List<BakedQuad> squash(List<BakedQuad> quads, SlabType type) {
        if (type == SlabType.DOUBLE) return quads;
        var result = new ArrayList<BakedQuad>();
        for (var quad : quads) {
            int[] vertices = quad.getVertices().clone();
            int stride = vertices.length / 4;
            for (int v = 0; v < 4; v++) {
                float y = Float.intBitsToFloat(vertices[v * stride + 1]);
                vertices[v * stride + 1] = Float.floatToRawIntBits(y * 0.5F + (type == SlabType.TOP ? 0.5F : 0));
            }
            result.add(new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), quad.getSprite(),
                    quad.isShade(), quad.hasAmbientOcclusion()));
        }
        return result;
    }

    private static void assertQuads(List<BakedQuad> expected, List<BakedQuad> actual) {
        assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) {
            var want = expected.get(i);
            var got = actual.get(i);
            assertArrayEquals(want.getVertices(), got.getVertices(), "vertices of quad " + i);
            assertEquals(want.getTintIndex(), got.getTintIndex());
            assertEquals(want.getDirection(), got.getDirection());
            assertSame(want.getSprite(), got.getSprite());
            assertEquals(want.isShade(), got.isShade());
            assertEquals(want.hasAmbientOcclusion(), got.hasAmbientOcclusion());
        }
    }

    private static void assertSameInstances(List<BakedQuad> first, List<BakedQuad> second) {
        assertEquals(first.size(), second.size());
        for (int i = 0; i < first.size(); i++) assertSame(first.get(i), second.get(i), "quad " + i + " is cached");
    }
}

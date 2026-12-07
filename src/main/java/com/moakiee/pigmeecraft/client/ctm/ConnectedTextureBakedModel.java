package com.moakiee.pigmeecraft.client.ctm;

import java.util.List;
import java.util.function.UnaryOperator;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.model.IDynamicBakedModel;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;

/**
 * Generic connected-texture baked model (Mekanism-style compact CTM).
 *
 * <p>Connection info is computed once per block in {@link #getModelData} (which has
 * level/pos access) and carried via {@link #CONNECTION}; {@link #getQuads} then has
 * no world access and only consumes that data. Without connection data (item rendering),
 * the plain base texture is drawn instead of the CTM.
 *
 * <p>Every quad depends only on its face, quadrant and tile, so each one is baked on first
 * use and then shared. Chunk builder threads may race to fill a slot; quads are immutable,
 * so a duplicate is harmless.
 */
public class ConnectedTextureBakedModel implements IDynamicBakedModel {

    public static final ModelProperty<CtmConnectionState> CONNECTION = new ModelProperty<>();
    private static final float OVERLAY_OFFSET = 1.0F / 1024.0F;
    // Base tiles use a 2x2 grid and CTM tiles a 4x4 grid: 4 + 16 slots per face quadrant.
    private static final int TILE_SLOTS = 20;

    private final TextureAtlasSprite baseSprite;
    private final TextureAtlasSprite ctmSprite;
    @Nullable
    private final TextureAtlasSprite overlaySprite;
    private final ConnectionPredicate predicate;
    private final ChunkRenderTypeSet renderTypes;
    private final boolean ambientOcclusion;
    private final boolean gui3d;
    private final boolean usesBlockLight;
    private final ItemTransforms transforms;
    private final int tintIndex;
    private final UnaryOperator<BakedQuad> transform;
    private final BakedQuad[] tileQuads = new BakedQuad[6 * 4 * TILE_SLOTS];
    @SuppressWarnings("unchecked")
    private final List<BakedQuad>[] plainFaces = new List[6];

    public ConnectedTextureBakedModel(TextureAtlasSprite baseSprite, TextureAtlasSprite ctmSprite,
            @Nullable TextureAtlasSprite overlaySprite, ConnectionPredicate predicate,
            ChunkRenderTypeSet renderTypes,
            boolean ambientOcclusion, boolean gui3d, boolean usesBlockLight, ItemTransforms transforms, int tintIndex) {
        this(baseSprite, ctmSprite, overlaySprite, predicate, renderTypes, ambientOcclusion, gui3d, usesBlockLight,
                transforms, tintIndex, UnaryOperator.identity());
    }

    /** {@code transform} is applied once to every quad before it is cached. */
    protected ConnectedTextureBakedModel(TextureAtlasSprite baseSprite, TextureAtlasSprite ctmSprite,
            @Nullable TextureAtlasSprite overlaySprite, ConnectionPredicate predicate,
            ChunkRenderTypeSet renderTypes, boolean ambientOcclusion, boolean gui3d, boolean usesBlockLight,
            ItemTransforms transforms, int tintIndex, UnaryOperator<BakedQuad> transform) {
        this.baseSprite = baseSprite;
        this.ctmSprite = ctmSprite;
        this.overlaySprite = overlaySprite;
        this.predicate = predicate;
        this.renderTypes = renderTypes;
        this.ambientOcclusion = ambientOcclusion;
        this.gui3d = gui3d;
        this.usesBlockLight = usesBlockLight;
        this.transforms = transforms;
        this.tintIndex = tintIndex;
        this.transform = transform;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
        return modelData.derive().with(CONNECTION, CtmNeighborhood.sample(predicate, level, pos, state)).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
            ModelData extraData, @Nullable RenderType renderType) {
        if (side == null) {
            return List.of();
        }
        CtmConnectionState conn = extraData.get(CONNECTION);
        if (conn == null) {
            // No level (item) -> plain base face.
            return plainFace(side);
        }
        if (conn.culled(side)) {
            return List.of();
        }
        int edges = conn.edges(side);
        int corners = conn.corners(side);
        BakedQuad topLeft = tileQuad(side, 0, 0, edges, corners);
        BakedQuad bottomLeft = tileQuad(side, 0, 1, edges, corners);
        BakedQuad topRight = tileQuad(side, 1, 0, edges, corners);
        BakedQuad bottomRight = tileQuad(side, 1, 1, edges, corners);
        if (overlaySprite == null) {
            return List.of(topLeft, bottomLeft, topRight, bottomRight);
        }
        return List.of(topLeft, bottomLeft, topRight, bottomRight, plainFace(side).get(1));
    }

    /** The base face, followed by the overlay face when this model has one. */
    private List<BakedQuad> plainFace(Direction side) {
        int index = side.get3DDataValue();
        List<BakedQuad> quads = plainFaces[index];
        if (quads == null) {
            BakedQuad base = transform.apply(CtmFaceGeometry.fullFace(side, baseSprite, 0.0F, tintIndex));
            quads = overlaySprite == null ? List.of(base)
                    : List.of(base, transform.apply(CtmFaceGeometry.fullFace(side, overlaySprite, OVERLAY_OFFSET)));
            plainFaces[index] = quads;
        }
        return quads;
    }

    private BakedQuad tileQuad(Direction side, int sq, int tq, int edges, int corners) {
        var tile = CtmTileSelector.select(CtmTileSelector.quadrant(sq, tq), edges, corners);
        boolean base = tile.source() == CtmTileSelector.Source.BASE;
        int slot = ((side.get3DDataValue() * 2 + sq) * 2 + tq) * TILE_SLOTS
                + (base ? 0 : 4) + tile.x() * tile.source().gridSize() + tile.y();
        BakedQuad quad = tileQuads[slot];
        if (quad == null) {
            quad = transform.apply(CtmFaceGeometry.quadrant(side, sq, tq, tile, base ? baseSprite : ctmSprite, tintIndex));
            tileQuads[slot] = quad;
        }
        return quad;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return renderTypes;
    }

    @Override
    public boolean useAmbientOcclusion() {
        return ambientOcclusion;
    }

    @Override
    public boolean isGui3d() {
        return gui3d;
    }

    @Override
    public boolean usesBlockLight() {
        return usesBlockLight;
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return baseSprite;
    }

    @Override
    public ItemTransforms getTransforms() {
        return transforms;
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }
}

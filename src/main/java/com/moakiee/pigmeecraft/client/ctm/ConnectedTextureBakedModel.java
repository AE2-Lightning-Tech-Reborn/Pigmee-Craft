package com.moakiee.pigmeecraft.client.ctm;

import com.mojang.blaze3d.platform.Transparency;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import org.jetbrains.annotations.Nullable;

/** Connected-texture blockstate model supporting full cubes and slabs. */
public class ConnectedTextureBakedModel implements DynamicBlockStateModel {
    private static final float OVERLAY_OFFSET = 1.0F / 1024.0F;

    protected final Material.Baked baseMaterial;
    protected final Material.Baked ctmMaterial;
    @Nullable
    protected final Material.Baked overlayMaterial;
    protected final ConnectionPredicate predicate;
    protected final Transparency transparency;
    protected final boolean ambientOcclusion;
    @SuppressWarnings("unused") protected final boolean gui3d;
    @SuppressWarnings("unused") protected final boolean usesBlockLight;
    protected final int tintIndex;

    public ConnectedTextureBakedModel(Material.Baked baseMaterial, Material.Baked ctmMaterial,
            @Nullable Material.Baked overlayMaterial, ConnectionPredicate predicate,
            String renderType, boolean ambientOcclusion, boolean gui3d, boolean usesBlockLight,
            int tintIndex) {
        this.baseMaterial = baseMaterial;
        this.ctmMaterial = ctmMaterial;
        this.overlayMaterial = overlayMaterial;
        this.predicate = predicate;
        this.transparency = switch (renderType) {
            case "solid", "minecraft:solid" -> Transparency.NONE;
            case "cutout", "minecraft:cutout", "cutout_mipped", "minecraft:cutout_mipped" -> Transparency.TRANSPARENT;
            default -> Transparency.TRANSLUCENT;
        };
        this.ambientOcclusion = ambientOcclusion;
        this.gui3d = gui3d;
        this.usesBlockLight = usesBlockLight;
        this.tintIndex = tintIndex;
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state,
            RandomSource random, List<BlockStateModelPart> output) {
        output.add(createPart(CtmNeighborhood.sample(predicate, level, pos, state)));
    }

    protected BlockStateModelPart createPart(@Nullable CtmConnectionState connections) {
        return new Part(connections, null);
    }

    @Override
    public Material.Baked particleMaterial() {
        return baseMaterial;
    }

    @Override
    public int materialFlags() {
        int flags = transparency.hasTranslucent() ? BakedQuad.FLAG_TRANSLUCENT : 0;
        if (baseMaterial.sprite().contents().isAnimated()
                || ctmMaterial.sprite().contents().isAnimated()
                || (overlayMaterial != null && overlayMaterial.sprite().contents().isAnimated())) {
            flags |= BakedQuad.FLAG_ANIMATED;
        }
        return flags;
    }

    protected List<BakedQuad> faceQuads(@Nullable CtmConnectionState connections, Direction face,
            @Nullable SlabType slabType) {
        if (connections == null) {
            if (overlayMaterial == null) {
                return List.of(CtmFaceGeometry.fullFace(face, baseMaterial, transparency, 0.0F, tintIndex, slabType));
            }
            return List.of(
                    CtmFaceGeometry.fullFace(face, baseMaterial, transparency, 0.0F, tintIndex, slabType),
                    CtmFaceGeometry.fullFace(face, overlayMaterial, Transparency.TRANSPARENT, OVERLAY_OFFSET, -1, slabType));
        }
        if (connections.culled(face)) {
            return List.of();
        }
        int edges = connections.edges(face);
        int corners = connections.corners(face);
        List<BakedQuad> quads = new ArrayList<>(overlayMaterial == null ? 4 : 5);
        for (int sq = 0; sq < 2; sq++) {
            for (int tq = 0; tq < 2; tq++) {
                var tile = CtmTileSelector.select(CtmTileSelector.quadrant(sq, tq), edges, corners);
                Material.Baked material = tile.source() == CtmTileSelector.Source.BASE ? baseMaterial : ctmMaterial;
                quads.add(CtmFaceGeometry.quadrant(face, sq, tq, tile, material, transparency, tintIndex, slabType));
            }
        }
        if (overlayMaterial != null) {
            quads.add(CtmFaceGeometry.fullFace(face, overlayMaterial, Transparency.TRANSPARENT, OVERLAY_OFFSET, -1, slabType));
        }
        return quads;
    }

    protected final class Part implements BlockStateModelPart {
        @Nullable private final CtmConnectionState connections;
        @Nullable private final SlabType slabType;

        Part(@Nullable CtmConnectionState connections, @Nullable SlabType slabType) {
            this.connections = connections;
            this.slabType = slabType;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable Direction side) {
            if (slabType == null || slabType == SlabType.DOUBLE) {
                if (side == null) return List.of();
                return faceQuads(connections, side, slabType);
            }
            Direction insetFace = slabType == SlabType.BOTTOM ? Direction.UP : Direction.DOWN;
            if (side == insetFace) return List.of();
            return faceQuads(connections, side == null ? insetFace : side, slabType);
        }

        @Override
        public boolean useAmbientOcclusion() {
            return ambientOcclusion;
        }

        @Override
        public Material.Baked particleMaterial() {
            return baseMaterial;
        }

        @Override
        public int materialFlags() {
            return ConnectedTextureBakedModel.this.materialFlags();
        }
    }
}

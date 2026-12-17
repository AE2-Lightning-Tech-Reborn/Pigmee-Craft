package com.moakiee.pigmeecraft.client.ctm;

import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.jetbrains.annotations.Nullable;

/** The same CTM surface mapped onto a slab, with its inset face in the unculled quad group. */
public final class ConnectedSlabBakedModel extends ConnectedTextureBakedModel {
    private final SlabType type;

    public ConnectedSlabBakedModel(Material.Baked base, Material.Baked ctm,
            @Nullable Material.Baked overlay, String renderType,
            boolean ambientOcclusion, boolean gui3d, boolean usesBlockLight,
            SlabType type, int tintIndex) {
        super(base, ctm, overlay, ConnectionPredicates.SAME_SLAB, renderType,
                ambientOcclusion, gui3d, usesBlockLight, tintIndex);
        this.type = type;
    }

    @Override
    protected BlockStateModelPart createPart(@Nullable CtmConnectionState connections) {
        return new Part(connections, type);
    }
}

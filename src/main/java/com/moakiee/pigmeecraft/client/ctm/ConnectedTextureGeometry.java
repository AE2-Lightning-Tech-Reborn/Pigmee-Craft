package com.moakiee.pigmeecraft.client.ctm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import org.jetbrains.annotations.Nullable;

/** Unbaked 26.1 blockstate model for Pigmee Craft connected textures. */
public record ConnectedTextureGeometry(
        Identifier connection,
        Identifier base,
        Identifier ctm,
        @Nullable Identifier overlay,
        String renderType,
        boolean ambientOcclusion,
        boolean gui3d,
        boolean usesBlockLight,
        @Nullable SlabType slabType,
        int tintIndex) implements CustomUnbakedBlockStateModel {

    public static final MapCodec<ConnectedTextureGeometry> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("connection", Identifier.fromNamespaceAndPath("pigmeecraft", "same_block"))
                    .forGetter(ConnectedTextureGeometry::connection),
            Identifier.CODEC.fieldOf("base").forGetter(ConnectedTextureGeometry::base),
            Identifier.CODEC.fieldOf("ctm").forGetter(ConnectedTextureGeometry::ctm),
            Identifier.CODEC.optionalFieldOf("overlay").forGetter(model -> Optional.ofNullable(model.overlay())),
            Codec.STRING.optionalFieldOf("render_type", "minecraft:translucent")
                    .forGetter(ConnectedTextureGeometry::renderType),
            Codec.BOOL.optionalFieldOf("ambientocclusion", true)
                    .forGetter(ConnectedTextureGeometry::ambientOcclusion),
            Codec.BOOL.optionalFieldOf("gui3d", true)
                    .forGetter(ConnectedTextureGeometry::gui3d),
            Codec.BOOL.optionalFieldOf("uses_block_light", true)
                    .forGetter(ConnectedTextureGeometry::usesBlockLight),
            net.minecraft.util.StringRepresentable.fromValues(SlabType::values).optionalFieldOf("slab_type")
                    .forGetter(model -> Optional.ofNullable(model.slabType())),
            Codec.INT.optionalFieldOf("tint_index", -1)
                    .forGetter(ConnectedTextureGeometry::tintIndex))
            .apply(instance, (connection, base, ctm, overlay, renderType, ambientOcclusion, gui3d,
                    usesBlockLight, slabType, tintIndex) ->
                    new ConnectedTextureGeometry(connection, base, ctm, overlay.orElse(null), renderType,
                            ambientOcclusion, gui3d, usesBlockLight, slabType.orElse(null), tintIndex)));

    @Override
    public void resolveDependencies(ResolvableModel.Resolver resolver) {
    }

    @Override
    public BlockStateModel bake(ModelBaker baker) {
        var materials = baker.materials();
        var baseMaterial = materials.get(new Material(base), () -> "pigmeecraft CTM base " + base);
        var ctmMaterial = materials.get(new Material(ctm), () -> "pigmeecraft CTM sheet " + ctm);
        var overlayMaterial = overlay == null ? null
                : materials.get(new Material(overlay), () -> "pigmeecraft CTM overlay " + overlay);
        if (slabType != null) {
            return new ConnectedSlabBakedModel(baseMaterial, ctmMaterial, overlayMaterial, renderType,
                    ambientOcclusion, gui3d, usesBlockLight, slabType, tintIndex);
        }
        return new ConnectedTextureBakedModel(baseMaterial, ctmMaterial, overlayMaterial,
                ConnectionPredicates.get(connection), renderType, ambientOcclusion, gui3d, usesBlockLight, tintIndex);
    }

    @Override
    public MapCodec<ConnectedTextureGeometry> codec() {
        return CODEC;
    }
}

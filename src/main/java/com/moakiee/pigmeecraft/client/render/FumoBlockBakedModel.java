package com.moakiee.pigmeecraft.client.render;

import java.util.List;

import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

/** Leaves animated Pigmees out of the chunk mesh; {@link FumoBlockRenderer} draws them instead. */
public class FumoBlockBakedModel extends BakedModelWrapper<BakedModel> {

    public FumoBlockBakedModel(BakedModel originalModel) {
        super(originalModel);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
                                    ModelData extraData, @Nullable RenderType renderType) {
        return Boolean.TRUE.equals(extraData.get(FumoBlockEntity.ANIMATED))
                ? List.of()
                : super.getQuads(state, side, rand, extraData, renderType);
    }
}

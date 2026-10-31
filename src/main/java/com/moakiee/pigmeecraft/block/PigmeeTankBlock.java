package com.moakiee.pigmeecraft.block;

import com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class PigmeeTankBlock extends PigmeeBankBlock {
    public static final MapCodec<PigmeeTankBlock> CODEC = simpleCodec(PigmeeTankBlock::new);
    public PigmeeTankBlock() { super(); }
    private PigmeeTankBlock(Properties properties) { super(properties); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected boolean isFluidBank() { return true; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PigmeeTankBlockEntity(pos, state); }
}

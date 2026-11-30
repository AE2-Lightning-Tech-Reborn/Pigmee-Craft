package com.moakiee.pigmeecraft.block;

import com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class PigmeeTankBlock extends PigmeeBankBlock {
    public PigmeeTankBlock() { super(); }
    private PigmeeTankBlock(Properties properties) { super(properties); }
    @Override protected boolean isFluidBank() { return true; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PigmeeTankBlockEntity(pos, state); }
}

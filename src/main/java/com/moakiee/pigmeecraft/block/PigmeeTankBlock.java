package com.moakiee.pigmeecraft.block;

import com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PigmeeTankBlock extends PigmeeBankBlock {
    private static final VoxelShape TANK_SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0);

    public PigmeeTankBlock() { super(); }
    @Override protected boolean isFluidBank() { return true; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return TANK_SHAPE;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PigmeeTankBlockEntity(pos, state); }
}

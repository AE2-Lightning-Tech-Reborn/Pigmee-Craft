package com.moakiee.pigmeecraft.integration.create;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class RunningWheelBlock extends HorizontalKineticBlock implements IBE<RunningWheelBlockEntity> {
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 16, 16);

    public RunningWheelBlock() {
        super(Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getClockWise().getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isSpectator() || !player.mayBuild()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        var wheel = getBlockEntity(level, pos);
        if (wheel != null && wheel.interact(player, hand)) return ItemInteractionResult.sidedSuccess(level.isClientSide);
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSpectator() || !player.mayBuild()) return InteractionResult.PASS;
        var wheel = getBlockEntity(level, pos);
        if (wheel != null && player.getMainHandItem().isEmpty() && wheel.interact(player, InteractionHand.MAIN_HAND))
            return InteractionResult.sidedSuccess(level.isClientSide);
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide) {
            var wheel = getBlockEntity(level, pos);
            if (wheel != null) popResource(level, pos, wheel.removePigmee());
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override public Class<RunningWheelBlockEntity> getBlockEntityClass() { return RunningWheelBlockEntity.class; }
    @Override public BlockEntityType<? extends RunningWheelBlockEntity> getBlockEntityType() {
        return CreateIntegration.RUNNING_WHEEL_ENTITY.get();
    }
}

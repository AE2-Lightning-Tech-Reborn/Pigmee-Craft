package com.moakiee.pigmeecraft.block;

import com.moakiee.pigmeecraft.blockentity.PigmeeAccountBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeBankBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.fluids.FluidUtil;

public class PigmeeBankBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape BANK_SHAPE_Z = Shapes.or(
            Block.box(1.5, 0.0, 1.0, 14.5, 1.5, 15.5),
            Block.box(3.0, 1.5, 1.5, 13.0, 13.5, 15.0));
    private static final VoxelShape BANK_SHAPE_X = Shapes.or(
            Block.box(1.0, 0.0, 1.5, 15.5, 1.5, 14.5),
            Block.box(1.5, 1.5, 3.0, 15.0, 13.5, 13.0));

    public PigmeeBankBlock() {
        this(Properties.of().mapColor(MapColor.COLOR_PINK).strength(3.0F, 6.0F)
                .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK).noOcclusion());
    }
    protected PigmeeBankBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? BANK_SHAPE_X : BANK_SHAPE_Z;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PigmeeBankBlockEntity(pos, state); }
    protected boolean isFluidBank() { return false; }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (isFluidBank() && FluidUtil.getFluidHandler(stack).isPresent()) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof PigmeeTankBlockEntity tank) {
                if (!FluidUtil.interactWithFluidHandler(player, hand, tank)) player.openMenu(tank);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!stack.isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PigmeeAccountBlockEntity bank) player.openMenu(bank);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        List<ItemStack> drops = super.getDrops(state, builder);
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof PigmeeAccountBlockEntity bank) {
            return drops.stream().map(stack -> stack.is(asItem()) ? bank.settledDrop() : stack).toList();
        }
        return drops;
    }
    @Override public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()
                && level.getBlockEntity(pos) instanceof PigmeeAccountBlockEntity bank && bank.hasContents()) {
            popResource(level, pos, bank.settledDrop());
        }
        super.playerWillDestroy(level, pos, state, player);
    }
    @Override public void appendHoverText(ItemStack stack, BlockGetter context,
            List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.pigmeecraft.pigmee_bank.rules").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable(isFluidBank() ? "tooltip.pigmeecraft.pigmee_tank.single"
                : "tooltip.pigmeecraft.pigmee_bank.single").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.pigmeecraft.pigmee_bank.break").withStyle(ChatFormatting.GRAY));
    }
}

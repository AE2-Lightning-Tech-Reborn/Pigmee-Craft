package com.moakiee.pigmeecraft.block;

import com.moakiee.pigmeecraft.blockentity.PigmeeAccountBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeBankBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

public class PigmeeBankBlock extends BaseEntityBlock implements PigmeeBlocks.TooltipBlock {
    public static final MapCodec<PigmeeBankBlock> CODEC = simpleCodec(PigmeeBankBlock::new);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape BANK_SHAPE = Shapes.or(
            Block.box(1.5, 0.0, 1.0, 14.5, 1.5, 15.5),
            Block.box(3.0, 1.5, 1.5, 13.0, 13.5, 15.0));

    public PigmeeBankBlock() {
        this(PigmeeBlocks.registeredProperties(Properties.of().mapColor(MapColor.COLOR_PINK).strength(3.0F, 6.0F)
                .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK).noOcclusion()));
    }
    protected PigmeeBankBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BANK_SHAPE;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PigmeeBankBlockEntity(pos, state); }
    protected boolean isFluidBank() { return false; }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PigmeeAccountBlockEntity bank) player.openMenu(bank);
        return InteractionResult.SUCCESS;
    }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (isFluidBank() && PigmeeTankBlockEntity.isFluidContainer(stack)) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PigmeeTankBlockEntity tank) {
                if (!FluidUtil.interactWithFluidHandler(player, hand, pos, tank.resourceHandler())) player.openMenu(tank);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }
    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        List<ItemStack> drops = super.getDrops(state, builder);
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof PigmeeAccountBlockEntity bank) {
            return drops.stream().map(stack -> stack.is(asItem()) ? bank.settledDrop() : stack).toList();
        }
        return drops;
    }
    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.isCreative()
                && level.getBlockEntity(pos) instanceof PigmeeAccountBlockEntity bank && bank.hasContents()) {
            popResource(level, pos, bank.settledDrop());
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
    @Override public void appendBlockTooltip(ItemStack stack, Item.TooltipContext context,
            Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.pigmeecraft.pigmee_bank.rules").withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.translatable(isFluidBank() ? "tooltip.pigmeecraft.pigmee_tank.single"
                : "tooltip.pigmeecraft.pigmee_bank.single").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.pigmeecraft.pigmee_bank.break").withStyle(ChatFormatting.GRAY));
    }
}

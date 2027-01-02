package com.moakiee.pigmeecraft.block;

import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FumoBlock extends Block implements EntityBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static final VoxelShape SHAPE_NORTH = Block.box(3.9, 0, 4, 12.2, 13.6, 14.7);
    private static final VoxelShape SHAPE_SOUTH = Block.box(3.8, 0, 1.3, 12.1, 13.6, 12);
    private static final VoxelShape SHAPE_WEST = Block.box(4, 0, 3.8, 14.7, 13.6, 12.2);
    private static final VoxelShape SHAPE_EAST = Block.box(1.3, 0, 3.8, 12, 13.6, 12.2);

    public FumoBlock() {
        this(BlockBehaviour.Properties.of().mapColor(MapColor.NONE).sound(SoundType.WOOL)
                .strength(0.5f).noOcclusion());
    }

    protected FumoBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, WATERLOGGED);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        FluidState fluidState = context.getLevel().getFluidState(context.getClickedPos());
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(WATERLOGGED, fluidState.getType() == Fluids.WATER);
    }

    @Override
    public boolean isCollisionShapeFullBlock(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return false;
    }

    @Override
    public int getLightBlock(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return 2;
    }

    @Override
    public float getShadeBrightness(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return 1.0F;
    }

    @Override
    public boolean propagatesSkylightDown(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return true;
    }

    @Override
    public @NotNull FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED)
                ? Fluids.WATER.getSource(false)
                : super.getFluidState(state);
    }

    @Override
    public @NotNull BlockState updateShape(BlockState state, @NotNull Direction facing, @NotNull BlockState facingState, @NotNull LevelAccessor level, @NotNull BlockPos currentPos, @NotNull BlockPos facingPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(currentPos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, facing, facingState, level, currentPos, facingPos);
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return getShapeForFacing(state.getValue(FACING));
    }

    @Override
    public @NotNull VoxelShape getCollisionShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return getShapeForFacing(state.getValue(FACING));
    }

    private VoxelShape getShapeForFacing(Direction facing) {
        return switch (facing) {
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            default -> SHAPE_NORTH;
        };
    }

    public static boolean alwaysUsesBlockEntityRenderer(BlockState state) {
        return state.is(PigmeeFumos.RAINBOW_PIGMEE_FUMO.get())
                || state.is(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO.get())
                || state.is(PigmeeFumos.FLYING_PIGMEE_FUMO.get());
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        // Other Pigmees stay in the chunk mesh until they animate; see FumoBlockEntity#isAnimated.
        return alwaysUsesBlockEntityRenderer(state) ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.MODEL;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && stack.hasCustomHoverName() && level.getBlockEntity(pos) instanceof FumoBlockEntity fumo) {
            fumo.setCustomName(stack.getHoverName());
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (state.is(com.moakiee.pigmeecraft.registry.PigmeeFumos.PIGMEE_FUMO.get())
                && stack.is(net.minecraft.world.item.Items.BOOK)) {
            if (!level.isClientSide) {
                var book = com.moakiee.pigmeecraft.registry.PigmeeItems.STORY_BOOK.get().getDefaultInstance();
                player.setItemInHand(hand, net.minecraft.world.item.ItemUtils.createFilledResult(stack, player, book));
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.9F, 1.05F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!com.moakiee.pigmeecraft.workstation.PigmeeWorkstationRuntime.enabled()
                || com.moakiee.pigmeecraft.workstation.PigmeeVariant.fromBlock(state) == null
                || !isExperimentalActivationItem(stack)) {
            if (!stack.isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof FumoBlockEntity be) {
                be.toggleSpinning();
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        // The native game mode fires and resolves RightClickBlock before calling this method.
        if (player instanceof net.minecraft.server.level.ServerPlayer owner) {
            if (!owner.isCreative()) {
                owner.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.pigmeecraft.pigmee_activation_creative_only"), true);
            } else {
                try { com.moakiee.pigmeecraft.workstation.PigmeeFumoActivation.activateCreative(owner, pos); }
                catch (IllegalStateException | IllegalArgumentException failed) {
                    owner.displayClientMessage(net.minecraft.network.chat.Component.literal(failed.getMessage()), true);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static boolean isExperimentalActivationItem(net.minecraft.world.item.ItemStack stack) {
        if (stack.is(com.moakiee.pigmeecraft.registry.PigmeeItems.PIGMEE_CORE.get())) {
            return true;
        }
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return "ae2lt".equals(id.getNamespace()) && "overloaded_controller".equals(id.getPath());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new FumoBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state,
                                                                  @NotNull BlockEntityType<T> blockEntityType) {
        if (!level.isClientSide() || blockEntityType != PigmeeBlockEntities.FUMO.get()) {
            return null;
        }
        return (l, p, s, be) -> FumoBlockEntity.clientTick(l, p, s, (FumoBlockEntity) be);
    }
}

package com.moakiee.pigmeecraft.block;

import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.block.AEBaseEntityBlock;
import appeng.menu.locator.MenuLocators;
import com.moakiee.ae2lt.block.CrystalCatalyzerBlock;
import com.moakiee.ae2lt.blockentity.CrystalCatalyzerBlockEntity;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Pigmee-themed, low-cost variant of the crystal catalyzer.
 */
public final class PigmeeCrystalCatalyzerBlock extends AEBaseEntityBlock<CrystalCatalyzerBlockEntity>
        implements PigmeeBlocks.TooltipBlock {
    public static final BooleanProperty WORKING = CrystalCatalyzerBlock.WORKING;
    public static final EnumProperty<Direction> FACING = CrystalCatalyzerBlock.FACING;
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 0, 0, 16, 3, 16),
            Block.box(0, 13, 0, 16, 16, 16),
            Block.box(0, 3, 0, 3, 13, 3),
            Block.box(0, 3, 13, 3, 13, 16),
            Block.box(13, 3, 0, 16, 13, 3),
            Block.box(13, 3, 13, 16, 13, 16),
            Block.box(4, 3, 4, 12, 6, 12),
            Block.box(4, 10, 4, 12, 13, 12));

    public PigmeeCrystalCatalyzerBlock() {
        super(PigmeeBlocks.registeredProperties(
                metalProps(BlockBehaviour.Properties.of()).noOcclusion().forceSolidOn()));
        registerDefaultState(defaultBlockState()
                .setValue(WORKING, false)
                .setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WORKING);
    }

    @Override
    public IOrientationStrategy getOrientationStrategy() {
        return OrientationStrategies.horizontalFacing();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos,
            Block block, Orientation orientation, boolean isMoving) {
        var be = getBlockEntity(level, pos);
        if (be != null) {
            be.onNeighborChanged();
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hitResult) {
        var be = getBlockEntity(level, pos);
        if (be == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            be.openMenu(player, MenuLocators.forBlockEntity(be));
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendBlockTooltip(ItemStack stack, TooltipContext context,
            Consumer<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.accept(Component.translatable("tooltip.pigmeecraft.pigmee_crystal_catalyzer.1")
                .withStyle(ChatFormatting.GRAY));
        tooltipComponents.accept(Component.translatable("tooltip.pigmeecraft.pigmee_crystal_catalyzer.2")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltipComponents.accept(Component.translatable("tooltip.pigmeecraft.pigmee_crystal_catalyzer.3")
                .withStyle(ChatFormatting.GRAY));
    }
}

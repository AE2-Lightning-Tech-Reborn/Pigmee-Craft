package com.moakiee.pigmeecraft.block;

import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.block.AEBaseEntityBlock;
import com.moakiee.pigmeecraft.blockentity.BigPigmeeMentalmathUnitBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeMentalmathUnitBlockEntity;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.menu.BigMentalmathMenu;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public class PigmeeMentalmathUnitBlock extends AEBaseEntityBlock<PigmeeMentalmathUnitBlockEntity>
        implements PigmeeBlocks.TooltipBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public PigmeeMentalmathUnitBlock() {
        super(PigmeeBlocks.registeredProperties(metalProps(BlockBehaviour.Properties.of()).forceSolidOn()));
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    public IOrientationStrategy getOrientationStrategy() {
        return OrientationStrategies.horizontalFacing();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BigPigmeeMentalmathUnitBlockEntity unit)) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide()) {
            player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new BigMentalmathMenu(id, inventory, unit),
                    Component.translatable("gui.pigmeecraft.bi.patterns")));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendBlockTooltip(ItemStack stack, TooltipContext context,
            Consumer<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        if (Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT != null && this == Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get()) {
            tooltipComponents.accept(Component.translatable("tooltip.pigmeecraft.big_pigmee_mentalmath_unit.2")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltipComponents.accept(Component.translatable("tooltip.pigmeecraft.pigmee_mentalmath_unit.1")
                .withStyle(ChatFormatting.GRAY));
        tooltipComponents.accept(Component.translatable("tooltip.pigmeecraft.pigmee_mentalmath_unit.2")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}

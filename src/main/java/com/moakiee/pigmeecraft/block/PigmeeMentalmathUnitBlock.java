package com.moakiee.pigmeecraft.block;

import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.block.AEBaseEntityBlock;
import com.moakiee.pigmeecraft.blockentity.BigPigmeeMentalmathUnitBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeMentalmathUnitBlockEntity;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.menu.BigMentalmathMenu;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

public class PigmeeMentalmathUnitBlock extends AEBaseEntityBlock<PigmeeMentalmathUnitBlockEntity> {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public PigmeeMentalmathUnitBlock() {
        super(metalProps().forceSolidOn());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    public IOrientationStrategy getOrientationStrategy() {
        return OrientationStrategies.horizontalFacing();
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BigPigmeeMentalmathUnitBlockEntity unit)) {
            return super.use(state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide()) {
            player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new BigMentalmathMenu(id, inventory, unit),
                    Component.translatable("gui.pigmeecraft.bi.patterns")));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            BlockGetter context,
            List<Component> tooltipComponents,
            TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        if (Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT != null && this == Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get()) {
            tooltipComponents.add(Component.translatable("tooltip.pigmeecraft.big_pigmee_mentalmath_unit.1")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltipComponents.add(Component.translatable("tooltip.pigmeecraft.big_pigmee_mentalmath_unit.functions")
                    .withStyle(ChatFormatting.AQUA));
            tooltipComponents.add(Component.translatable("tooltip.pigmeecraft.big_pigmee_mentalmath_unit.2")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltipComponents.add(Component.translatable("tooltip.pigmeecraft.pigmee_mentalmath_unit.1")
                .withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("tooltip.pigmeecraft.pigmee_mentalmath_unit.2")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}

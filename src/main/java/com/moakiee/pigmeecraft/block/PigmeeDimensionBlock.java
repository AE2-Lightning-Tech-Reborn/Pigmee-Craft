package com.moakiee.pigmeecraft.block;

import com.moakiee.pigmeecraft.blockentity.PigmeeDimensionBlockEntity;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionKind;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionTravel;
import com.moakiee.pigmeecraft.menu.PigmeeDimensionMenu;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

public final class PigmeeDimensionBlock extends Block implements EntityBlock, PigmeeBlocks.TooltipBlock {
    private final PigmeeDimensionKind kind;
    public PigmeeDimensionBlock(boolean even) {
        this(even ? PigmeeDimensionKind.EVEN : PigmeeDimensionKind.ODD);
    }
    public PigmeeDimensionBlock(PigmeeDimensionKind kind) {
        super(PigmeeBlocks.registeredProperties(Properties.of().mapColor(MapColor.COLOR_PINK).strength(3.0F, 6.0F)));
        this.kind = kind;
    }
    public PigmeeDimensionKind kind() { return kind; }
    public boolean even() { return kind == PigmeeDimensionKind.EVEN; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PigmeeDimensionBlockEntity(pos, state); }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof PigmeeDimensionBlockEntity be) {
            var saved = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            if (saved.contains("DimensionId")) be.bind(saved.getIntOr("DimensionId", 0));
            saved.read("Placer", UUIDUtil.CODEC).ifPresent(be::setPlacer);
            if (placer instanceof Player && be.placer() == null) be.setPlacer(placer.getUUID());
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof PigmeeDimensionBlockEntity be) {
            if (be.dimensionId() > 0 && !player.isShiftKeyDown()) {
                PigmeeDimensionTravel.enter(serverPlayer, be.dimensionId());
            } else {
                PigmeeDimensionMenu.open(serverPlayer, pos);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendBlockTooltip(ItemStack stack, Item.TooltipContext context, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tooltip.pigmeecraft.pigmee_dimension.wip").withStyle(ChatFormatting.RED));
        lines.accept(Component.translatable("tooltip.pigmeecraft.pigmee_dimension.use").withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("tooltip.pigmeecraft.pigmee_dimension.owner").withStyle(ChatFormatting.GRAY));
    }
}

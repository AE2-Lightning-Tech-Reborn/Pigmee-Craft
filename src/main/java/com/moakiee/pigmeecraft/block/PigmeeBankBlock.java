package com.moakiee.pigmeecraft.block;

import com.moakiee.pigmeecraft.blockentity.PigmeeAccountBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeBankBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;

public class PigmeeBankBlock extends BaseEntityBlock {
    public static final MapCodec<PigmeeBankBlock> CODEC = simpleCodec(PigmeeBankBlock::new);
    public PigmeeBankBlock() {
        this(Properties.of().mapColor(MapColor.COLOR_PINK).strength(3.0F, 6.0F)
                .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK));
    }
    protected PigmeeBankBlock(Properties properties) { super(properties); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PigmeeBankBlockEntity(pos, state); }
    protected boolean isFluidBank() { return false; }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PigmeeAccountBlockEntity bank) player.openMenu(bank);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (isFluidBank() && FluidUtil.getFluidHandler(stack).isPresent()) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof PigmeeTankBlockEntity tank) {
                if (!FluidUtil.interactWithFluidHandler(player, hand, tank)) player.openMenu(tank);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        List<ItemStack> drops = super.getDrops(state, builder);
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof PigmeeAccountBlockEntity bank) {
            return drops.stream().map(stack -> stack.is(asItem()) ? bank.settledDrop() : stack).toList();
        }
        return drops;
    }
    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()
                && level.getBlockEntity(pos) instanceof PigmeeAccountBlockEntity bank && bank.hasContents()) {
            popResource(level, pos, bank.settledDrop());
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
    @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.pigmeecraft.pigmee_bank.rules").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable(isFluidBank() ? "tooltip.pigmeecraft.pigmee_tank.single"
                : "tooltip.pigmeecraft.pigmee_bank.single").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.pigmeecraft.pigmee_bank.break").withStyle(ChatFormatting.GRAY));
    }
}

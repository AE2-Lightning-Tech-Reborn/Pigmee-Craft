package com.moakiee.pigmeecraft.item;

import com.moakiee.pigmeecraft.block.FumoBlock;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

public final class WoodenPigmeeWingsItem extends Item {
    public WoodenPigmeeWingsItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var player = context.getPlayer();
        var state = level.getBlockState(pos);
        if (player == null || !player.mayBuild() || !state.is(PigmeeFumos.PIGMEE_FUMO.get())
                || !(level.getBlockEntity(pos) instanceof FumoBlockEntity old)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        var name = old.getCustomName();
        boolean spinning = old.isSpinning();
        var result = PigmeeFumos.WINGED_PIGMEE_FUMO.get().defaultBlockState()
                .setValue(FumoBlock.FACING, state.getValue(FumoBlock.FACING))
                .setValue(FumoBlock.WATERLOGGED, state.getValue(FumoBlock.WATERLOGGED));
        if (!level.setBlock(pos, result, Block.UPDATE_ALL)) return InteractionResult.FAIL;
        if (level.getBlockEntity(pos) instanceof FumoBlockEntity converted) {
            converted.setCustomName(name);
            if (converted.isSpinning() != spinning) converted.toggleSpinning();
        }
        if (!player.getAbilities().instabuild) stack.shrink(1);
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_ELYTRA.value(), SoundSource.BLOCKS, 0.8F, 0.7F);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.pigmeecraft.wooden_pigmee_wings")
                .withStyle(ChatFormatting.GRAY));
    }
}

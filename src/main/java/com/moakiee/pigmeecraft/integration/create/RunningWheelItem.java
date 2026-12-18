package com.moakiee.pigmeecraft.integration.create;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

public final class RunningWheelItem extends BlockItem {
    public RunningWheelItem(Block block, Properties properties) { super(block, properties); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        for (String part : List.of("insert", "boost", "remove"))
            tooltip.accept(Component.translatable("tooltip.pigmeecraft.running_wheel." + part).withStyle(ChatFormatting.GRAY));
    }
}

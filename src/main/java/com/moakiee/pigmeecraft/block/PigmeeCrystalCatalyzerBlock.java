package com.moakiee.pigmeecraft.block;

import java.util.List;

import com.moakiee.ae2lt.block.CrystalCatalyzerBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import org.jetbrains.annotations.Nullable;

public final class PigmeeCrystalCatalyzerBlock extends CrystalCatalyzerBlock {
    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip,
            TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.pigmeecraft.pigmee_crystal_catalyzer.1")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.pigmeecraft.pigmee_crystal_catalyzer.2")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.pigmeecraft.pigmee_crystal_catalyzer.3")
                .withStyle(ChatFormatting.GRAY));
    }
}

package com.moakiee.pigmeecraft.integration.cataclysm;

import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.item.FumoBlockItem;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class CataclysmPigmeeItem extends FumoBlockItem {
    private final Variant variant;

    CataclysmPigmeeItem(CataclysmPigmeeBlock block, Properties properties, Variant variant) {
        super(block, properties, "tooltip.pigmeecraft." + variant.id);
        this.variant = variant;
    }

    public Variant variant() {
        return variant;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.pigmeecraft." + variant.id).withStyle(ChatFormatting.GRAY));
    }
}

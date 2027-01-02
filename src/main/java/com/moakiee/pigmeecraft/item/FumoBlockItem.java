package com.moakiee.pigmeecraft.item;

import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

public class FumoBlockItem extends BlockItem {
    private final String tooltipKey;

    public FumoBlockItem(Block block, Item.Properties properties, String tooltipKey) {
        super(block, properties.equippable(EquipmentSlot.HEAD));
        this.tooltipKey = tooltipKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipComponents, tooltipFlag);
        tooltipComponents.accept(Component.translatable(tooltipKey + ".1").withStyle(ChatFormatting.GRAY));
        tooltipComponents.accept(Component.translatable(tooltipKey + ".2").withStyle(ChatFormatting.GRAY));
        tooltipComponents.accept(Component.translatable(tooltipKey + ".3").withStyle(ChatFormatting.GRAY));
        tooltipComponents.accept(Component.translatable(tooltipKey + ".4").withStyle(ChatFormatting.LIGHT_PURPLE));
        if (this == PigmeeFumos.PIGMEE_FUMO_ITEM.get()) {
            tooltipComponents.accept(Component.translatable("story.pigmeecraft.hint").withStyle(ChatFormatting.AQUA));
        }
        if (this == PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get() && PigmeeCompat.hasCreativePigmeeCrafting()) {
            tooltipComponents.accept(Component.translatable(tooltipKey + ".perch").withStyle(ChatFormatting.GRAY));
            tooltipComponents.accept(Component.translatable(tooltipKey + ".dream")
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        }
    }
}

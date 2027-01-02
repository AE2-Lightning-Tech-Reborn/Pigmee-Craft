package com.moakiee.pigmeecraft.item;

import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

public class FumoBlockItem extends BlockItem implements Equipable {
    private final String tooltipKey;

    public FumoBlockItem(Block block, Item.Properties properties, String tooltipKey) {
        super(block, properties);
        this.tooltipKey = tooltipKey;
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level context,
                                List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.translatable(tooltipKey + ".1").withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable(tooltipKey + ".2").withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable(tooltipKey + ".3").withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable(tooltipKey + ".4").withStyle(ChatFormatting.LIGHT_PURPLE));
        if (this == PigmeeFumos.PIGMEE_FUMO_ITEM.get()) {
            tooltipComponents.add(Component.translatable("story.pigmeecraft.hint").withStyle(ChatFormatting.AQUA));
        }
        if (this == PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get() && PigmeeCompat.hasCreativePigmeeCrafting()) {
            tooltipComponents.add(Component.translatable(tooltipKey + ".perch").withStyle(ChatFormatting.GRAY));
            tooltipComponents.add(Component.translatable(tooltipKey + ".dream")
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        }
    }
}

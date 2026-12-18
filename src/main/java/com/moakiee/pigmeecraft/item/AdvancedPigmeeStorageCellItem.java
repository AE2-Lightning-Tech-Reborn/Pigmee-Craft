package com.moakiee.pigmeecraft.item;

import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.GenericStack;
import appeng.items.storage.BasicStorageCell;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

/** A 256-type item cell whose running host feeds its Pigmee from the cell's own contents. */
public final class AdvancedPigmeeStorageCellItem extends BasicStorageCell {
    public static final int TOTAL_BYTES = 256 * 1024;
    public static final int TOTAL_TYPES = 256;
    public static final int BYTES_PER_TYPE = 512;
    public static final int MAX_FOOD = 64;

    public AdvancedPigmeeStorageCellItem(Properties properties) {
        super(properties.stacksTo(1), 2.0, 256, BYTES_PER_TYPE, TOTAL_TYPES, AEKeyType.items());
    }

    @Override
    public boolean isBlackListed(ItemStack stack, AEKey addition) {
        // A removed cell's previously mounted inventory must not accept new items.
        return !stack.is(this);
    }

    public static boolean isFood(AEKey key) {
        return key instanceof AEItemKey item && item.getItem() == Items.CARROT;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, lines, flag);
        long carrots = 0;
        for (GenericStack stored : stack.getOrDefault(AEComponents.STORAGE_CELL_INV, List.<GenericStack>of())) {
            if (isFood(stored.what())) carrots += stored.amount();
        }
        lines.accept(Component.translatable("tooltip.pigmeecraft.advanced_cell.food", carrots, MAX_FOOD)
                .withStyle(carrots == 0 || carrots > MAX_FOOD ? ChatFormatting.RED : ChatFormatting.GOLD));
        lines.accept(Component.translatable("tooltip.pigmeecraft.advanced_cell.feeding").withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("tooltip.pigmeecraft.advanced_cell.death").withStyle(ChatFormatting.RED));
    }
}

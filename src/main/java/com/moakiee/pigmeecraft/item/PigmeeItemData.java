package com.moakiee.pigmeecraft.item;

import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

public final class PigmeeItemData {
    private static final String ROOT = "pigmeecraft";

    private PigmeeItemData() {}

    public static CompoundTag read(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(ROOT);
        return tag == null ? new CompoundTag() : tag.copy();
    }

    public static void update(ItemStack stack, Consumer<CompoundTag> updater) {
        updater.accept(stack.getOrCreateTagElement(ROOT));
    }
}

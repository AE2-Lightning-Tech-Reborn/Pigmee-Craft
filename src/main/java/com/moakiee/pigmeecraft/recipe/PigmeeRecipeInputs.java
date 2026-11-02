package com.moakiee.pigmeecraft.recipe;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;

final class PigmeeRecipeInputs {
    private PigmeeRecipeInputs() {}

    /** Requires exactly one occupied catalyst slot and one occupied target slot. */
    static ItemStack findTarget(CraftingInput input, Item catalyst) {
        ItemStack target = ItemStack.EMPTY;
        boolean foundCatalyst = false;
        for (var stack : input.items()) {
            if (stack.isEmpty()) continue;
            if (stack.is(catalyst)) {
                if (foundCatalyst) return ItemStack.EMPTY;
                foundCatalyst = true;
            } else if (target.isEmpty()) {
                target = stack;
            } else {
                return ItemStack.EMPTY;
            }
        }
        return foundCatalyst ? target : ItemStack.EMPTY;
    }

    static NonNullList<ItemStack> returnCatalysts(CraftingInput input, Item catalyst,
            NonNullList<ItemStack> remaining) {
        for (int slot = 0; slot < input.size(); slot++) {
            var stack = input.getItem(slot);
            if (stack.is(catalyst)) remaining.set(slot, stack.copyWithCount(1));
        }
        return remaining;
    }
}

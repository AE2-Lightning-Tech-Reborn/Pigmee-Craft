package com.moakiee.pigmeecraft.integration.anvilcraft;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class FeedTranscendentPigmeeRecipe extends CustomRecipe {
    public FeedTranscendentPigmeeRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !findPigmeeToFeed(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack pigmee = findPigmeeToFeed(input);
        return pigmee.isEmpty() ? ItemStack.EMPTY : PigmeeStackData.feed(pigmee);
    }

    private static ItemStack findPigmeeToFeed(CraftingInput input) {
        if (input.ingredientCount() != 2) return ItemStack.EMPTY;
        ItemStack pigmee = ItemStack.EMPTY;
        boolean carrot = false;
        for (ItemStack stack : input.items()) {
            if (stack.is(AnvilPigmees.ENCHANTED_GOLDEN_CARROT.get())) carrot = true;
            else if (PigmeeStackData.is(stack, Variant.TRANSCENDENT)) pigmee = stack;
        }
        return carrot && PigmeeStackData.feedings(pigmee) < PigmeeStackData.MAX_FEEDINGS ? pigmee : ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return PigmeeRecipeTypes.FEED_TRANSCENDENT_PIGMEE.get();
    }
}

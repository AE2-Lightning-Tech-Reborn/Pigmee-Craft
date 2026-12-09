package com.moakiee.pigmeecraft.integration.anvilcraft;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class FeedTranscendentPigmeeRecipe extends CustomRecipe {
    public FeedTranscendentPigmeeRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        return !findPigmeeToFeed(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        ItemStack pigmee = findPigmeeToFeed(input);
        return pigmee.isEmpty() ? ItemStack.EMPTY : PigmeeStackData.feed(pigmee);
    }

    private static ItemStack findPigmeeToFeed(CraftingContainer input) {
        ItemStack pigmee = ItemStack.EMPTY;
        boolean carrot = false;
        for (int slot = 0; slot < input.getContainerSize(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) continue;
            if (!carrot && stack.is(AnvilPigmees.ENCHANTED_GOLDEN_CARROT.get())) carrot = true;
            else if (pigmee.isEmpty() && PigmeeStackData.is(stack, Variant.TRANSCENDENT)) pigmee = stack;
            else return ItemStack.EMPTY;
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

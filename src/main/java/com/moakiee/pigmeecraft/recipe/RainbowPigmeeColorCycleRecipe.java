package com.moakiee.pigmeecraft.recipe;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** One reusable Rainbow Pigmee advances one item through Minecraft's sixteen dye colors. */
public final class RainbowPigmeeColorCycleRecipe extends CustomRecipe {
    private RainbowPigmeeColoring coloring = RainbowPigmeeColoring.EMPTY;

    public RainbowPigmeeColorCycleRecipe(CraftingBookCategory category) {
        super(category);
    }

    void setColoring(RainbowPigmeeColoring coloring) {
        this.coloring = coloring;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !coloring.next(findTarget(input)).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return coloring.next(findTarget(input));
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return PigmeeRecipeTypes.RAINBOW_PIGMEE_COLOR_CYCLE_SERIALIZER.get();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return PigmeeRecipeInputs.returnCatalysts(input, PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(),
                NonNullList.withSize(input.size(), ItemStack.EMPTY));
    }

    private static ItemStack findTarget(CraftingInput input) {
        return PigmeeRecipeInputs.findTarget(input, PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get());
    }
}

package com.moakiee.pigmeecraft.recipe;

import com.moakiee.pigmeecraft.integration.lt.PigmeeConversionLogic;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;


import net.minecraft.core.RegistryAccess;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * One Creative Pigmee copies an item into a stack of 64 while preserving all components. With
 * Lightning Tech installed, eligible progression items are converted instead. The Pigmee is returned as a catalyst and cannot copy
 * another Creative Pigmee.
 */
public final class CreativePigmeeDuplicationRecipe extends CustomRecipe {
    private static final int OUTPUT_COUNT = 64;

    public CreativePigmeeDuplicationRecipe(net.minecraft.resources.ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        return !findTarget(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        ItemStack target = findTarget(input);
        if (target.isEmpty()) {
            return ItemStack.EMPTY;
        }

        ItemStack conversion = com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()
                ? PigmeeConversionLogic.createResult(target) : ItemStack.EMPTY;
        if (!conversion.isEmpty()) {
            return conversion;
        }

        return target.copyWithCount(OUTPUT_COUNT);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
        return PigmeeRecipeInputs.returnCatalysts(input, PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get(),
                NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY));
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return PigmeeRecipeTypes.CREATIVE_PIGMEE_DUPLICATION_SERIALIZER.get();
    }

    private static ItemStack findTarget(CraftingContainer input) {
        return PigmeeRecipeInputs.findTarget(input, PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get());
    }
}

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
 * Spends the Hyperdimensional Pigmee's remaining conversion and returns it as an ordinary Pigmee.
 * Unlike the Creative Pigmee recipe, this recipe has no arbitrary-item duplication fallback.
 */
public final class HyperdimensionalPigmeeConversionRecipe extends CustomRecipe {
    public HyperdimensionalPigmeeConversionRecipe(net.minecraft.resources.ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        return !findTarget(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        return PigmeeConversionLogic.createResult(findTarget(input));
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return PigmeeRecipeTypes.HYPERDIMENSIONAL_PIGMEE_CONVERSION_SERIALIZER.get();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY);
        for (int slot = 0; slot < input.getContainerSize(); slot++) {
            if (input.getItem(slot).is(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get())) {
                remaining.set(slot, new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get()));
                break;
            }
        }
        return remaining;
    }

    private static ItemStack findTarget(CraftingContainer input) {
        ItemStack target = PigmeeRecipeInputs.findTarget(input, PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get());
        return !target.isEmpty() && PigmeeConversionLogic.canConvert(target) ? target : ItemStack.EMPTY;
    }
}

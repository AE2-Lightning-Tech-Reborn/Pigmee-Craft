package com.moakiee.pigmeecraft.recipe;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;

import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import com.google.gson.JsonObject;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** A normal, visible shaped recipe whose Pigmee catalyst is returned with its components intact. */
public final class PigmeeBuildingRecipe extends ShapedRecipe {
    private PigmeeBuildingRecipe(ShapedRecipe recipe) {
        // Vanilla shaped recipes store a fixed result; getResultItem does not consult registries.
        super(recipe.getId(), recipe.getGroup(), recipe.category(), recipe.getRecipeWidth(),
                recipe.getRecipeHeight(), recipe.getIngredients(),
                recipe.getResultItem(RegistryAccess.EMPTY), recipe.showNotification());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return PigmeeRecipeTypes.PIGMEE_BUILDING_SERIALIZER.get();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
        return PigmeeRecipeInputs.returnCatalysts(input, PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(),
                super.getRemainingItems(input));
    }

    public static final class Serializer implements RecipeSerializer<PigmeeBuildingRecipe> {
        private final ShapedRecipe.Serializer shapedSerializer = new ShapedRecipe.Serializer();

        @Override
        public PigmeeBuildingRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new PigmeeBuildingRecipe(shapedSerializer.fromJson(id, json));
        }

        @Override
        public PigmeeBuildingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return new PigmeeBuildingRecipe(shapedSerializer.fromNetwork(id, buffer));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, PigmeeBuildingRecipe recipe) {
            shapedSerializer.toNetwork(buffer, recipe);
        }
    }
}

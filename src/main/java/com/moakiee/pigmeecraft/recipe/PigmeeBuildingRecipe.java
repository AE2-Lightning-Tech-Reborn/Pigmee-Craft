package com.moakiee.pigmeecraft.recipe;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** A normal, visible shaped recipe whose Pigmee catalyst is returned with its components intact. */
public final class PigmeeBuildingRecipe extends net.minecraft.world.item.crafting.NormalCraftingRecipe {
    private final ShapedRecipe shaped;

    private PigmeeBuildingRecipe(ShapedRecipe recipe) {
        super(new net.minecraft.world.item.crafting.Recipe.CommonInfo(recipe.showNotification()),
                new net.minecraft.world.item.crafting.CraftingRecipe.CraftingBookInfo(recipe.category(), recipe.group()));
        this.shaped = recipe;
    }

    @Override protected net.minecraft.world.item.crafting.PlacementInfo createPlacementInfo() { return shaped.placementInfo(); }

    public java.util.List<net.minecraft.world.item.crafting.display.RecipeDisplay> display() { return shaped.display(); }

    public int getWidth() { return shaped.getWidth(); }

    public int getHeight() { return shaped.getHeight(); }

    public java.util.List<java.util.Optional<net.minecraft.world.item.crafting.Ingredient>> getIngredients() { return shaped.getIngredients(); }

    @Override public boolean matches(CraftingInput input, net.minecraft.world.level.Level level) { return shaped.matches(input, level); }

    @Override public ItemStack assemble(CraftingInput input) { return shaped.assemble(input); }
    @Override
    public RecipeSerializer<PigmeeBuildingRecipe> getSerializer() {
        return PigmeeRecipeTypes.PIGMEE_BUILDING_SERIALIZER.get();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return PigmeeRecipeInputs.returnCatalysts(input, PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(),
                super.getRemainingItems(input));
    }

    public static final class Serializer {
        private static final MapCodec<PigmeeBuildingRecipe> CODEC =
                ShapedRecipe.MAP_CODEC.xmap(PigmeeBuildingRecipe::new, recipe -> recipe.shaped);
        private static final StreamCodec<RegistryFriendlyByteBuf, PigmeeBuildingRecipe> STREAM_CODEC =
                ShapedRecipe.STREAM_CODEC.map(PigmeeBuildingRecipe::new, recipe -> recipe.shaped);

        public static final RecipeSerializer<PigmeeBuildingRecipe> INSTANCE = new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }
}

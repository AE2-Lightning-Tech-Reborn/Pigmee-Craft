package com.moakiee.pigmeecraft.recipe;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/** The visible dye layouts also recolor four identical items, without mirroring or shifting. */
public final class RainbowPigmeeDyeRecipe extends net.minecraft.world.item.crafting.NormalCraftingRecipe {
    private RainbowPigmeeColoring coloring = RainbowPigmeeColoring.EMPTY;

    private final ShapedRecipe shaped;

    private RainbowPigmeeDyeRecipe(ShapedRecipe recipe) {
        super(new net.minecraft.world.item.crafting.Recipe.CommonInfo(recipe.showNotification()),
                new net.minecraft.world.item.crafting.CraftingRecipe.CraftingBookInfo(recipe.category(), recipe.group()));
        this.shaped = recipe;
    }

    void setColoring(RainbowPigmeeColoring coloring) {
        this.coloring = coloring;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return matchesDyeBases(input) || !recolorResult(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return matchesDyeBases(input) ? shaped.assemble(input) : recolorResult(input);
    }

    private boolean matchesDyeBases(CraftingInput input) {
        if (input.width() != 3 || input.height() != 3 || getWidth() != 3 || getHeight() != 3) {
            return false;
        }
        for (int slot = 0; slot < 9; slot++) {
            ItemStack ingredientStack = input.getItem(slot);
            if (!getIngredients().get(slot).map(ingredient -> ingredient.test(ingredientStack)).orElse(input.getItem(slot).isEmpty())) {
                return false;
            }
        }
        return true;
    }

    private ItemStack recolorResult(CraftingInput input) {
        if (input.width() != 3 || input.height() != 3 || getWidth() != 3 || getHeight() != 3
                || !input.getItem(4).is(PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get())
                || !(shaped.assemble(CraftingInput.EMPTY).getItem() instanceof DyeItem dye)) {
            return ItemStack.EMPTY;
        }
        ItemStack target = ItemStack.EMPTY;
        int count = 0;
        for (int slot = 0; slot < 9; slot++) {
            if (slot == 4) {
                continue;
            }
            var stack = input.getItem(slot);
            if (getIngredients().get(slot).isEmpty()) {
                if (!stack.isEmpty()) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (stack.isEmpty()) {
                    return ItemStack.EMPTY;
                }
                if (target.isEmpty()) {
                    target = stack;
                } else if (!ItemStack.isSameItemSameComponents(target, stack)) {
                    return ItemStack.EMPTY;
                }
                count++;
            }
        }
        return count == 4 ? coloring.color(target, shaped.assemble(CraftingInput.EMPTY).get(net.minecraft.core.component.DataComponents.DYE), count) : ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        // The input item's container/data moves into the result, so return only the catalyst.
        return PigmeeRecipeInputs.returnCatalysts(input, PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(),
                NonNullList.withSize(input.size(), ItemStack.EMPTY));
    }

    @Override protected net.minecraft.world.item.crafting.PlacementInfo createPlacementInfo() { return shaped.placementInfo(); }

    public java.util.List<net.minecraft.world.item.crafting.display.RecipeDisplay> display() { return shaped.display(); }

    public int getWidth() { return shaped.getWidth(); }

    public int getHeight() { return shaped.getHeight(); }

    public java.util.List<java.util.Optional<net.minecraft.world.item.crafting.Ingredient>> getIngredients() { return shaped.getIngredients(); }
    @Override
    public RecipeSerializer<RainbowPigmeeDyeRecipe> getSerializer() {
        return PigmeeRecipeTypes.RAINBOW_PIGMEE_DYE_SERIALIZER.get();
    }

    public static final class Serializer {
        private static final MapCodec<RainbowPigmeeDyeRecipe> CODEC =
                ShapedRecipe.MAP_CODEC.xmap(RainbowPigmeeDyeRecipe::new, recipe -> recipe.shaped);
        private static final StreamCodec<RegistryFriendlyByteBuf, RainbowPigmeeDyeRecipe> STREAM_CODEC =
                ShapedRecipe.STREAM_CODEC.map(RainbowPigmeeDyeRecipe::new, recipe -> recipe.shaped);

        public static final RecipeSerializer<RainbowPigmeeDyeRecipe> INSTANCE = new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }
}

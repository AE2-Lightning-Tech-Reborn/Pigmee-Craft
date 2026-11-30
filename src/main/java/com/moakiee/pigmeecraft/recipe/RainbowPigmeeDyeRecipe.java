package com.moakiee.pigmeecraft.recipe;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import com.google.gson.JsonObject;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/** The visible dye layouts also recolor four identical items, without mirroring or shifting. */
public final class RainbowPigmeeDyeRecipe extends ShapedRecipe {
    private RainbowPigmeeColoring coloring = RainbowPigmeeColoring.EMPTY;

    private RainbowPigmeeDyeRecipe(ShapedRecipe recipe) {
        super(recipe.getId(), recipe.getGroup(), recipe.category(), recipe.getRecipeWidth(),
                recipe.getRecipeHeight(), recipe.getIngredients(),
                recipe.getResultItem(RegistryAccess.EMPTY), recipe.showNotification());
    }

    void setColoring(RainbowPigmeeColoring coloring) {
        this.coloring = coloring;
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        coloring.bindRegistries(level.registryAccess());
        return matchesDyeBases(input) || !recolorResult(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        coloring.bindRegistries(registries);
        return matchesDyeBases(input) ? super.assemble(input, registries) : recolorResult(input);
    }

    private boolean matchesDyeBases(CraftingContainer input) {
        if (input.getWidth() != 3 || input.getHeight() != 3 || getRecipeWidth() != 3 || getRecipeHeight() != 3) {
            return false;
        }
        for (int slot = 0; slot < 9; slot++) {
            if (!getIngredients().get(slot).test(input.getItem(slot))) {
                return false;
            }
        }
        return true;
    }

    private ItemStack recolorResult(CraftingContainer input) {
        if (input.getWidth() != 3 || input.getHeight() != 3 || getRecipeWidth() != 3 || getRecipeHeight() != 3
                || !input.getItem(4).is(PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get())
                || !(getResultItem(RegistryAccess.EMPTY).getItem() instanceof DyeItem dye)) {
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
                } else if (!ItemStack.isSameItemSameTags(target, stack)) {
                    return ItemStack.EMPTY;
                }
                count++;
            }
        }
        return count == 4 ? coloring.color(target, dye.getDyeColor(), count) : ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
        // The input item's container/data moves into the result, so return only the catalyst.
        return PigmeeRecipeInputs.returnCatalysts(input, PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(),
                NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY));
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return PigmeeRecipeTypes.RAINBOW_PIGMEE_DYE_SERIALIZER.get();
    }

    public static final class Serializer implements RecipeSerializer<RainbowPigmeeDyeRecipe> {
        private final ShapedRecipe.Serializer shapedSerializer = new ShapedRecipe.Serializer();

        @Override
        public RainbowPigmeeDyeRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new RainbowPigmeeDyeRecipe(shapedSerializer.fromJson(id, json));
        }

        @Override
        public RainbowPigmeeDyeRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return new RainbowPigmeeDyeRecipe(shapedSerializer.fromNetwork(id, buffer));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, RainbowPigmeeDyeRecipe recipe) {
            shapedSerializer.toNetwork(buffer, recipe);
        }
    }
}

package com.moakiee.pigmeecraft.integration.ae2;

import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.NormalCraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;

/** Seeds the cell after registry components are bound, when its output is requested. */
public final class AdvancedPigmeeCellRecipe extends NormalCraftingRecipe {
    private final ShapelessRecipe recipe;
    private AdvancedPigmeeCellRecipe(ShapelessRecipe recipe) {
        super(new CommonInfo(recipe.showNotification()), new CraftingBookInfo(recipe.category(), recipe.group()));
        this.recipe = recipe;
    }

    @Override protected PlacementInfo createPlacementInfo() { return recipe.placementInfo(); }
    @Override public boolean matches(CraftingInput input, Level level) { return recipe.matches(input, level); }
    @Override public ItemStack assemble(CraftingInput input) { return feed(recipe.assemble(input)); }
    private static ItemStack feed(ItemStack output) {
        output.set(AEComponents.STORAGE_CELL_INV, List.of(new GenericStack(AEItemKey.of(Items.CARROT.getDefaultInstance()), 8)));
        return output;
    }

    @Override public List<RecipeDisplay> display() {
        var display = (ShapelessCraftingRecipeDisplay) recipe.display().getFirst();
        var result = new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromNonEmptyStack(feed(recipe.result().create())));
        return List.of(new ShapelessCraftingRecipeDisplay(display.ingredients(), result, display.craftingStation()));
    }

    @Override public RecipeSerializer<AdvancedPigmeeCellRecipe> getSerializer() { return PigmeeRecipeTypes.ADVANCED_PIGMEE_CELL.get(); }
    public static final RecipeSerializer<AdvancedPigmeeCellRecipe> SERIALIZER = new RecipeSerializer<>(
            ShapelessRecipe.MAP_CODEC.xmap(AdvancedPigmeeCellRecipe::new, value -> value.recipe),
            ShapelessRecipe.STREAM_CODEC.map(AdvancedPigmeeCellRecipe::new, value -> value.recipe));
}

package com.moakiee.pigmeecraft.recipe;

import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;
import java.math.BigInteger;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidUtil;

/** Do not consume stored payouts or fluid when upgrading the two empty containers. */
public final class PigmeeTankRecipe extends CustomRecipe {
    private static final ResourceLocation SKY_TANK = ResourceLocation.fromNamespaceAndPath("ae2", "sky_stone_tank");
    public PigmeeTankRecipe(CraftingBookCategory category) { super(category); }
    @Override public boolean matches(CraftingInput input, Level level) { return valid(input); }
    private boolean valid(CraftingInput input) {
        boolean bank = false, tank = false;
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) continue;
            if (stack.is(PigmeeBlocks.PIGMEE_BANK.get().asItem()) && !bank) bank = true;
            else if (isEmptyTankIngredient(stack) && !tank) tank = true;
            else return false;
            var tag = stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag();
            if (tag.contains("BigPayout") || !tag.getCompound("Input").isEmpty() || !tag.getCompound("tank").isEmpty()
                    || !tag.getList("Deposits", Tag.TAG_COMPOUND).isEmpty()) return false;
            try {
                String principal = tag.getCompound("Ledger").getString("Principal");
                if (!principal.isEmpty() && new BigInteger(principal).signum() > 0) return false;
                if (tag.contains("Payout", Tag.TAG_STRING) && new BigInteger(tag.getString("Payout")).signum() > 0
                        || tag.contains("Payout", Tag.TAG_INT) && tag.getInt("Payout") > 0) return false;
            } catch (NumberFormatException malformed) { return false; }
            if (FluidUtil.getFluidContained(stack).filter(f -> !f.isEmpty()).isPresent()) return false;
        }
        return bank && tank;
    }
    @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return valid(input) ? getResultItem(registries) : ItemStack.EMPTY;
    }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return new ItemStack(PigmeeBlocks.PIGMEE_TANK.get()); }
    @Override public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, Ingredient.of(PigmeeBlocks.PIGMEE_BANK.get()),
                tankIngredient());
    }
    private static boolean isEmptyTankIngredient(ItemStack stack) {
        return stack.is(net.minecraft.world.item.Items.CAULDRON)
                || (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()
                    && stack.is(BuiltInRegistries.ITEM.get(SKY_TANK)));
    }
    private static Ingredient tankIngredient() {
        var tanks = new java.util.ArrayList<ItemStack>();
        tanks.add(new ItemStack(net.minecraft.world.item.Items.CAULDRON));
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
            tanks.add(new ItemStack(BuiltInRegistries.ITEM.get(SKY_TANK)));
        return Ingredient.of(tanks.stream());
    }
    @Override public boolean isSpecial() { return false; }
    @Override public boolean canCraftInDimensions(int width, int height) { return width * height >= 2; }
    @Override public RecipeSerializer<?> getSerializer() { return PigmeeRecipeTypes.PIGMEE_TANK_SERIALIZER.get(); }
}

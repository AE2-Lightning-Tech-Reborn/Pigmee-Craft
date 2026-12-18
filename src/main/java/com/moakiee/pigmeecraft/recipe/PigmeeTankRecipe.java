package com.moakiee.pigmeecraft.recipe;

import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;
import java.math.BigInteger;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

/** Do not consume stored payouts or fluid when upgrading the two empty containers. */
public final class PigmeeTankRecipe extends CustomRecipe {
    private static final Identifier SKY_TANK = Identifier.fromNamespaceAndPath("ae2", "sky_stone_tank");
    public PigmeeTankRecipe() {}
    @Override public boolean matches(CraftingInput input, Level level) { return valid(input); }
    private boolean valid(CraftingInput input) {
        boolean bank = false, tank = false;
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) continue;
            if (stack.is(PigmeeBlocks.PIGMEE_BANK.get().asItem()) && !bank) bank = true;
            else if (isEmptyTankIngredient(stack) && !tank) tank = true;
            else return false;
            var blockData = stack.get(DataComponents.BLOCK_ENTITY_DATA);
            var tag = blockData == null ? new net.minecraft.nbt.CompoundTag() : blockData.copyTagWithoutId();
            if (tag.contains("BigPayout") || !tag.getCompoundOrEmpty("Input").isEmpty() || !tag.getCompoundOrEmpty("tank").isEmpty()
                    || !tag.getListOrEmpty("Deposits").isEmpty()) return false;
            try {
                String principal = tag.getCompoundOrEmpty("Ledger").getStringOr("Principal", "");
                if (!principal.isEmpty() && new BigInteger(principal).signum() > 0) return false;
                if (tag.getString("Payout").isPresent() && new BigInteger(tag.getStringOr("Payout", "")).signum() > 0
                        || tag.getInt("Payout").isPresent() && tag.getIntOr("Payout", 0) > 0) return false;
            } catch (NumberFormatException malformed) { return false; }
            if (!FluidUtil.getFirstStackContained(stack).isEmpty()) return false;
        }
        return bank && tank;
    }
    @Override public ItemStack assemble(CraftingInput input) {
        return valid(input) ? new ItemStack(PigmeeBlocks.PIGMEE_TANK.get()) : ItemStack.EMPTY;
    }
    @Override public net.minecraft.world.item.crafting.PlacementInfo placementInfo() {
        return net.minecraft.world.item.crafting.PlacementInfo.create(java.util.List.of(Ingredient.of(PigmeeBlocks.PIGMEE_BANK.get()),
                tankIngredient()));
    }
    private static boolean isEmptyTankIngredient(ItemStack stack) {
        return stack.is(net.minecraft.world.item.Items.CAULDRON)
                || (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()
                    && BuiltInRegistries.ITEM.get(SKY_TANK).filter(stack::is).isPresent());
    }
    private static Ingredient tankIngredient() {
        var tanks = new java.util.ArrayList<net.minecraft.world.item.Item>();
        tanks.add(net.minecraft.world.item.Items.CAULDRON);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
            BuiltInRegistries.ITEM.get(SKY_TANK).ifPresent(item -> tanks.add(item.value()));
        return Ingredient.of(tanks.stream());
    }
    @Override public boolean isSpecial() { return false; }
    public boolean canCraftInDimensions(int width, int height) { return width * height >= 2; }
    @Override public RecipeSerializer<PigmeeTankRecipe> getSerializer() { return PigmeeRecipeTypes.PIGMEE_TANK_SERIALIZER.get(); }
}

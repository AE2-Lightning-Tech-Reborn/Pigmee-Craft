package com.moakiee.pigmeecraft.mixin.core.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SmithingTrimRecipe.class)
abstract class PigmeeSmithingTrimMixin {
    @WrapOperation(method = {"matches(Lnet/minecraft/world/item/crafting/SmithingRecipeInput;Lnet/minecraft/world/level/Level;)Z",
            "isTemplateIngredient"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/Ingredient;test(Lnet/minecraft/world/item/ItemStack;)Z", ordinal = 0))
    private boolean pigmeecraft$matchesPigmee(Ingredient ingredient, ItemStack stack, Operation<Boolean> original) {
        return original.call(ingredient, PigmeeSmithing.boundTemplate(stack));
    }

    @WrapOperation(method = "assemble(Lnet/minecraft/world/item/crafting/SmithingRecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/SmithingRecipeInput;template()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack pigmeecraft$trimPattern(SmithingRecipeInput input, Operation<ItemStack> original) {
        return PigmeeSmithing.boundTemplate(original.call(input));
    }
}

package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SmithingRecipe.class)
interface PigmeeSmithingRecipeMixin {
    @WrapOperation(method = "matches(Lnet/minecraft/world/item/crafting/SmithingRecipeInput;Lnet/minecraft/world/level/Level;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/Ingredient;testOptionalIngredient(Ljava/util/Optional;Lnet/minecraft/world/item/ItemStack;)Z", ordinal = 0))
    private boolean pigmeecraft$matchesTemplate(Optional<Ingredient> ingredient, ItemStack stack, Operation<Boolean> original) {
        if ((Object) this instanceof SmithingTrimRecipe) return original.call(ingredient, PigmeeSmithing.boundTemplate(stack));
        return original.call(ingredient, stack) || (Object) this instanceof SmithingTransformRecipe
                && ingredient.isPresent() && PigmeeSmithing.matchesUpgradeTemplate(stack, ingredient.get()::test);
    }
}

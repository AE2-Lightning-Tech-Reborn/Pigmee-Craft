package com.moakiee.pigmeecraft.mixin.core.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.armortrim.TrimPattern;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SmithingTrimRecipe.class)
abstract class PigmeeSmithingTrimMixin {
    @WrapOperation(method = {"matches(Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;)Z",
            "isTemplateIngredient"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/Ingredient;test(Lnet/minecraft/world/item/ItemStack;)Z", ordinal = 0))
    private boolean pigmeecraft$matchesPigmee(Ingredient ingredient, ItemStack stack, Operation<Boolean> original) {
        return original.call(ingredient, PigmeeSmithing.boundTemplate(stack));
    }

    @WrapOperation(method = "assemble(Lnet/minecraft/world/Container;Lnet/minecraft/core/RegistryAccess;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/armortrim/TrimPatterns;getFromTemplate(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/item/ItemStack;)Ljava/util/Optional;"))
    private Optional<Holder.Reference<TrimPattern>> pigmeecraft$trimPattern(
            RegistryAccess registries, ItemStack template, Operation<Optional<Holder.Reference<TrimPattern>>> original) {
        return original.call(registries, PigmeeSmithing.boundTemplate(template));
    }
}

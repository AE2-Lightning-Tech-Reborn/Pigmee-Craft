package com.moakiee.pigmeecraft.mixin.core.recipe;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.firework.PigmeeFireworks;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.FireworkStarRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(FireworkStarRecipe.class)
abstract class FireworkStarRecipeMixin {
    @WrapOperation(method = {
            "matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z",
            "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"
    }, slice = @Slice(from = @At(value = "FIELD",
            target = "Lnet/minecraft/world/item/crafting/FireworkStarRecipe;SHAPE_INGREDIENT:Lnet/minecraft/world/item/crafting/Ingredient;")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/Ingredient;test(Lnet/minecraft/world/item/ItemStack;)Z",
                    ordinal = 0), require = 2, allow = 2)
    private boolean pigmeecraft$acceptPigmeeShape(Ingredient ingredient, ItemStack stack, Operation<Boolean> original) {
        return original.call(ingredient, stack) || stack.is(PigmeeFumos.PIGMEE_FUMO_ITEM.get());
    }

    @WrapOperation(
            method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"), allow = 1)
    private Object pigmeecraft$getPigmeeShape(Map<?, ?> shapes, Object item, Operation<Object> original) {
        Object shape = original.call(shapes, item);
        return shape == null && item == PigmeeFumos.PIGMEE_FUMO_ITEM.get() ? PigmeeFireworks.shape() : shape;
    }
}

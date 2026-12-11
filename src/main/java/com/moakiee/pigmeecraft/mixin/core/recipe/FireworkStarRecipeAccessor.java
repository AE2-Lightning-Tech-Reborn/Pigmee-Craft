package com.moakiee.pigmeecraft.mixin.core.recipe;

import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.crafting.FireworkStarRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FireworkStarRecipe.class)
public interface FireworkStarRecipeAccessor {
    @Accessor("SHAPE_BY_ITEM")
    static Map<Item, FireworkExplosion.Shape> pigmeecraft$getShapes() {
        throw new AssertionError();
    }

    @Accessor("SHAPE_INGREDIENT")
    static Ingredient pigmeecraft$getShapeIngredient() {
        throw new AssertionError();
    }

    @Mutable
    @Accessor("SHAPE_INGREDIENT")
    static void pigmeecraft$setShapeIngredient(Ingredient ingredient) {
        throw new AssertionError();
    }
}

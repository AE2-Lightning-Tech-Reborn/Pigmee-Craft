package com.moakiee.pigmeecraft.firework;

import com.moakiee.pigmeecraft.mixin.core.recipe.FireworkStarRecipeAccessor;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.stream.Stream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.crafting.Ingredient;

public final class PigmeeFireworks {
    private PigmeeFireworks() {}

    public static FireworkExplosion.Shape shape() {
        return FireworkExplosion.Shape.valueOf("PIGMEECRAFT_PIGMEE");
    }

    /** Extend the vanilla recipe so its dye, modifier and duplicate-shape rules remain shared. */
    public static void registerIngredient() {
        var pigmee = PigmeeFumos.PIGMEE_FUMO_ITEM.get();
        FireworkStarRecipeAccessor.pigmeecraft$getShapes().put(pigmee, shape());
        var ingredients = FireworkStarRecipeAccessor.pigmeecraft$getShapeIngredient();
        FireworkStarRecipeAccessor.pigmeecraft$setShapeIngredient(Ingredient.of(Stream.concat(
                Stream.of(ingredients.getItems()), Stream.of(new ItemStack(pigmee)))));
    }

    public static ItemStack displayStar() {
        var star = new ItemStack(Items.FIREWORK_STAR);
        star.set(DataComponents.FIREWORK_EXPLOSION, new FireworkExplosion(shape(),
                IntList.of(DyeColor.PINK.getFireworkColor()), IntList.of(), false, false));
        return star;
    }
}

package com.moakiee.pigmeecraft.firework;

import com.moakiee.pigmeecraft.mixin.FireworkStarRecipeAccessor;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

public final class PigmeeFireworks {
    private static final FireworkRocketItem.Shape PIGMEE_SHAPE =
            FireworkRocketItem.Shape.create("PIGMEECRAFT_PIGMEE", -1, "pigmeecraft:pigmee");

    private PigmeeFireworks() {}

    public static FireworkRocketItem.Shape shape() {
        return PIGMEE_SHAPE;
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
        var explosion = new CompoundTag();
        shape().save(explosion);
        explosion.putIntArray("Colors", new int[] {DyeColor.PINK.getFireworkColor()});
        explosion.putIntArray("FadeColors", new int[0]);
        explosion.putBoolean("Trail", false);
        explosion.putBoolean("Flicker", false);
        star.getOrCreateTag().put("Explosion", explosion);
        return star;
    }
}

package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.gametest.TestStacks;
import com.moakiee.pigmeecraft.firework.PigmeeFireworks;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.crafting.*;

public final class PigmeeFireworkGameTests {
    public static void vanillaRecipeAcceptsPigmeeAndAllModifiers(GameTestHelper h) {
        var input = input(PigmeeFumos.PIGMEE_FUMO_ITEM.get(), Items.GUNPOWDER,
                Items.DYE.pink(), Items.DYE.lightBlue(), Items.DIAMOND, Items.GLOWSTONE_DUST);
        var recipe = recipe(h, input);
        h.assertTrue(recipe.getSerializer() == FireworkStarRecipe.SERIALIZER, "Must use vanilla star recipe");
        var star = recipe.assemble(input);
        var explosion = star.get(DataComponents.FIREWORK_EXPLOSION);
        h.assertTrue(star.is(Items.FIREWORK_STAR) && star.getCount() == 1, "Expected one vanilla star");
        h.assertTrue(explosion.shape() == PigmeeFireworks.shape(), "Pigmee shape missing");
        h.assertTrue(explosion.colors().equals(it.unimi.dsi.fastutil.ints.IntList.of(
                DyeColor.PINK.getFireworkColor(), DyeColor.LIGHT_BLUE.getFireworkColor())), "Dyes lost");
        h.assertTrue(explosion.hasTrail() && explosion.hasTwinkle(), "Modifiers lost");
        h.assertTrue(recipe.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty), "Pigmee must be consumed");
        h.assertTrue(input.getItem(0).getCount() == 1, "Preview must not mutate input");
        h.succeed();
    }

    public static void fadeAndRocketKeepPigmeeShape(GameTestHelper h) {
        var basic = input(Items.GUNPOWDER, Items.DYE.red(), PigmeeFumos.PIGMEE_FUMO_ITEM.get());
        var star = recipe(h, basic).assemble(basic);
        var fadeInput = CraftingInput.of(2, 1, List.of(star, new ItemStack(Items.DYE.blue())));
        var faded = recipe(h, fadeInput).assemble(fadeInput);
        var explosion = faded.get(DataComponents.FIREWORK_EXPLOSION);
        h.assertTrue(explosion.shape() == PigmeeFireworks.shape(), "Fade reset shape");
        h.assertTrue(explosion.fadeColors().getInt(0) == DyeColor.BLUE.getFireworkColor(), "Fade color missing");
        for (int flight = 1; flight <= 3; flight++) {
            var ingredients = new ArrayList<ItemStack>();
            ingredients.add(new ItemStack(Items.PAPER)); ingredients.add(faded);
            for (int i = 0; i < flight; i++) ingredients.add(new ItemStack(Items.GUNPOWDER));
            var rocketInput = padded(ingredients);
            var rockets = recipe(h, rocketInput).assemble(rocketInput);
            var fireworks = rockets.get(DataComponents.FIREWORKS);
            h.assertTrue(rockets.is(Items.FIREWORK_ROCKET) && rockets.getCount() == 3, "Expected three rockets");
            h.assertTrue(fireworks.flightDuration() == flight && fireworks.explosions().equals(List.of(explosion)),
                    "Rocket lost flight or explosion data");
        }
        h.succeed();
    }

    public static void invalidIngredientsAndDuplicateShapesStayRejected(GameTestHelper h) {
        var pigmee = PigmeeFumos.PIGMEE_FUMO_ITEM.get();
        var vanilla = h.getLevel().recipeAccess().recipeMap().byType(RecipeType.CRAFTING).stream()
                .map(holder -> holder.value()).filter(FireworkStarRecipe.class::isInstance).findFirst().orElseThrow();
        for (var items : List.of(
                new Item[]{pigmee, Items.GUNPOWDER}, new Item[]{pigmee, Items.DYE.red()},
                new Item[]{pigmee, pigmee, Items.GUNPOWDER, Items.DYE.red()},
                new Item[]{pigmee, Items.CREEPER_HEAD, Items.GUNPOWDER, Items.DYE.red()},
                new Item[]{pigmee, Items.GOLD_NUGGET, Items.GUNPOWDER, Items.DYE.red()},
                new Item[]{pigmee, Items.GUNPOWDER, Items.GUNPOWDER, Items.DYE.red()},
                new Item[]{pigmee, Items.GUNPOWDER, Items.DYE.red(), Items.DIAMOND, Items.DIAMOND},
                new Item[]{pigmee, Items.GUNPOWDER, Items.DYE.red(), Items.GLOWSTONE_DUST, Items.GLOWSTONE_DUST},
                new Item[]{pigmee, Items.GUNPOWDER, Items.DYE.red(), Items.DIRT},
                new Item[]{PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(), Items.GUNPOWDER, Items.DYE.red()})) {
            h.assertTrue(!vanilla.matches(input(items), h.getLevel()), "Invalid star accepted: " + List.of(items));
        }
        h.succeed();
    }

    public static void vanillaShapesRemainAvailable(GameTestHelper h) {
        Item[] materials = {Items.FIRE_CHARGE, Items.FEATHER, Items.GOLD_NUGGET, Items.CREEPER_HEAD};
        FireworkExplosion.Shape[] shapes = {FireworkExplosion.Shape.LARGE_BALL, FireworkExplosion.Shape.BURST,
                FireworkExplosion.Shape.STAR, FireworkExplosion.Shape.CREEPER};
        for (int i = 0; i < materials.length; i++) {
            var input = input(materials[i], Items.GUNPOWDER, Items.DYE.white());
            h.assertTrue(recipe(h, input).assemble(input)
                    .get(DataComponents.FIREWORK_EXPLOSION).shape() == shapes[i], "Vanilla shape changed");
        }
        var input = input(Items.GUNPOWDER, Items.DYE.white());
        h.assertTrue(recipe(h, input).assemble(input)
                .get(DataComponents.FIREWORK_EXPLOSION).shape() == FireworkExplosion.Shape.SMALL_BALL,
                "Default shape changed");
        h.succeed();
    }

    public static void diskAndNetworkRoundTripsKeepCustomShape(GameTestHelper h) {
        var star = PigmeeFireworks.displayStar();
        var saved = TestStacks.save(h, star);
        var restored = TestStacks.load(h, saved);
        h.assertTrue(ItemStack.matches(star, restored), "Item save round trip changed shape");
        h.assertTrue(saved.toString().contains("pigmeecraft:pigmee"), "Save must use namespaced shape");
        var buffer = Unpooled.buffer();
        try {
            var explosion = star.get(DataComponents.FIREWORK_EXPLOSION);
            FireworkExplosion.STREAM_CODEC.encode(buffer, explosion);
            h.assertTrue(FireworkExplosion.STREAM_CODEC.decode(buffer).equals(explosion), "Network codec lost shape");
        } finally { buffer.release(); }
        h.succeed();
    }

    private static CraftingRecipe recipe(GameTestHelper h, CraftingInput input) {
        return h.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel())
                .orElseThrow(() -> new AssertionError("Missing recipe for " + input.items())).value();
    }

    private static CraftingInput input(Item... items) {
        return padded(java.util.Arrays.stream(items).map(ItemStack::new).toList());
    }

    private static CraftingInput padded(List<ItemStack> stacks) {
        var slots = new ArrayList<>(stacks);
        while (slots.size() < 9) slots.add(ItemStack.EMPTY);
        return CraftingInput.of(3, 3, slots);
    }
}

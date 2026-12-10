package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Comparator;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

final class PigmeeRecipeQueries {
    static JsonObject query(PigmeeServerPlayer actor, String operation, JsonObject request) {
        var recipes = actor.server.getRecipeManager();
        if (operation.equals("recipes.inspect")) {
            var recipe = recipes.byKey(ResourceLocation.parse(PigmeeCommandDispatcher.text(request, "recipe_id")));
            return recipe.isPresent() ? describe(actor, recipe.get()) : PigmeeCommandDispatcher.result("TARGET_CHANGED");
        }
        int offset = request.has("offset") ? PigmeeCommandDispatcher.integer(request, "offset", 0, 1_000_000) : 0;
        String filter = request.has("filter") ? PigmeeCommandDispatcher.text(request, "filter") : "";
        var entries = new JsonArray();
        int index = 0;
        var response = PigmeeCommandDispatcher.result("COMPLETED");
        for (var holder : recipes.getRecipes().stream().sorted(Comparator.comparing(recipe -> recipe.id().toString())).toList()) {
            var output = output(actor, holder);
            if (!holder.id().toString().contains(filter)
                    && (output.isEmpty() || !BuiltInRegistries.ITEM.getKey(output.getItem()).toString().contains(filter))) continue;
            if (index++ < offset) continue;
            if (entries.size() == 16) { response.addProperty("next_offset", index - 1); break; }
            var entry = new JsonObject(); entry.addProperty("recipe_id", holder.id().toString());
            entry.addProperty("type", BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType()).toString());
            entry.add("output", PigmeeCommandDispatcher.item(output));
            entry.addProperty("output_available", !output.isEmpty());
            entries.add(entry);
        }
        response.add("recipes", entries);
        response.addProperty("source", "server_runtime_recipe_manager");
        return response;
    }

    private static ItemStack output(PigmeeServerPlayer actor, RecipeHolder<?> holder) {
        try {
            return holder.value().getResultItem(actor.registryAccess());
        } catch (RuntimeException unavailable) {
            // Some machine recipes expose no vanilla item result.
            return ItemStack.EMPTY;
        }
    }

    private static JsonObject describe(PigmeeServerPlayer actor, RecipeHolder<?> holder) {
        var response = PigmeeCommandDispatcher.result("COMPLETED");
        response.addProperty("recipe_id", holder.id().toString());
        response.addProperty("type", BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType()).toString());
        var output = output(actor, holder);
        response.add("output", PigmeeCommandDispatcher.item(output));
        response.addProperty("output_available", !output.isEmpty());
        var ingredients = new JsonArray();
        try {
            for (var ingredient : holder.value().getIngredients()) {
                if (ingredients.size() == 32) { response.addProperty("ingredients_truncated", true); break; }
                var alternatives = new JsonArray();
                var stacks = ingredient.getItems();
                for (var stack : stacks) {
                    if (alternatives.size() == 16) break;
                    alternatives.add(PigmeeCommandDispatcher.item(stack));
                }
                var entry = new JsonObject();
                entry.add("alternatives", alternatives);
                entry.addProperty("alternative_count", stacks.length);
                ingredients.add(entry);
            }
            response.addProperty("ingredients_available", !ingredients.isEmpty());
        } catch (RuntimeException unavailable) {
            response.addProperty("ingredients_available", false);
        }
        response.add("ingredients", ingredients);
        response.addProperty("source", "server_runtime_recipe_manager");
        if (holder.value() instanceof AbstractCookingRecipe cooking) response.addProperty("cooking_ticks", cooking.getCookingTime());
        response.addProperty("special", holder.value().isSpecial());
        response.addProperty("machine_conditions", "Use the native machine and an actual production run to verify energy, fluids and structure requirements");
        return response;
    }
}

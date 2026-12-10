package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

final class PigmeeRecipeQueries {
    static JsonObject query(PigmeeServerPlayer actor, String operation, JsonObject request) {
        var recipes = actor.server.getRecipeManager();
        if (operation.equals("recipes.inspect")) {
            var recipe = recipes.byKey(ResourceLocation.parse(PigmeeCommandDispatcher.text(request, "recipe_id")));
            return recipe.isPresent() ? describe(actor, recipe.get()) : PigmeeCommandDispatcher.result("TARGET_CHANGED");
        }
        int offset = request.has("offset") ? PigmeeCommandDispatcher.integer(request, "offset", 0, 1_000_000) : 0;
        String filter = request.has("filter") ? PigmeeCommandDispatcher.text(request, "filter") : "";
        var entries = new JsonArray(); int index = 0;
        var response = PigmeeCommandDispatcher.result("COMPLETED");
        for (var holder : recipes.getRecipes().stream().sorted(java.util.Comparator.comparing(recipe -> recipe.id().toString())).toList()) {
            var output = holder.value().getResultItem(actor.registryAccess());
            if (!holder.id().toString().contains(filter) && !BuiltInRegistries.ITEM.getKey(output.getItem()).toString().contains(filter)) continue;
            if (index++ < offset) continue;
            if (entries.size() == 16) { response.addProperty("next_offset", index - 1); break; }
            var entry = new JsonObject(); entry.addProperty("recipe_id", holder.id().toString());
            entry.addProperty("type", BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType()).toString());
            entry.add("output", PigmeeCommandDispatcher.item(output)); entries.add(entry);
        }
        response.add("recipes", entries); response.addProperty("source", "server_runtime_recipe_manager"); return response;
    }
    private static JsonObject describe(PigmeeServerPlayer actor, net.minecraft.world.item.crafting.RecipeHolder<?> holder) {
        var response = PigmeeCommandDispatcher.result("COMPLETED");
        response.addProperty("recipe_id", holder.id().toString()); response.addProperty("type", BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType()).toString());
        response.add("output", PigmeeCommandDispatcher.item(holder.value().getResultItem(actor.registryAccess())));
        var ingredients = new JsonArray();
        for (var ingredient : holder.value().getIngredients()) {
            if (ingredients.size() == 32) { response.addProperty("ingredients_truncated", true); break; }
            var alternatives = new JsonArray();
            for (var stack : ingredient.getItems()) { if (alternatives.size() == 16) break; alternatives.add(PigmeeCommandDispatcher.item(stack)); }
            var entry = new JsonObject(); entry.add("alternatives", alternatives); entry.addProperty("alternative_count", ingredient.getItems().length); ingredients.add(entry);
        }
        response.add("ingredients", ingredients); response.addProperty("source", "server_runtime_recipe_manager");
        if (holder.value() instanceof net.minecraft.world.item.crafting.AbstractCookingRecipe cooking) response.addProperty("cooking_ticks", cooking.getCookingTime());
        response.addProperty("special", holder.value().isSpecial());
        response.addProperty("machine_conditions", "Use the native machine and an actual production run to verify energy, fluids and structure requirements");
        return response;
    }
}

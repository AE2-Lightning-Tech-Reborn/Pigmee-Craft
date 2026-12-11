package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;

final class PigmeeRecipeQueries {
    static JsonObject query(PigmeeServerPlayer actor, String operation, JsonObject request) {
        var recipes = actor.server.getRecipeManager();
        if (operation.equals("recipes.inspect")) {
            var id = ResourceLocation.tryParse(PigmeeCommandDispatcher.text(request, "recipe_id"));
            if (id == null) return PigmeeCommandDispatcher.result("INVALID_REQUEST");
            var recipe = recipes.byKey(id);
            return recipe.isPresent() ? describe(actor, recipe.get()) : PigmeeCommandDispatcher.result("TARGET_CHANGED");
        }
        int offset = request.has("offset") ? PigmeeCommandDispatcher.integer(request, "offset", 0, 1_000_000) : 0;
        String filter = request.has("filter") ? PigmeeCommandDispatcher.text(request, "filter") : "";
        var entries = new JsonArray();
        int index = 0;
        var response = PigmeeCommandDispatcher.result("COMPLETED");
        response.addProperty("recipe_generation", PigmeeWorkstationRuntime.manager(actor.server).commands().recipeGeneration());
        for (var recipe : recipes.getRecipes().stream().sorted(Comparator.comparing(r -> r.getId().toString())).toList()) {
            ItemStack output = null;
            if (!recipe.getId().toString().contains(filter)) {
                output = output(actor, recipe);
                if (output.isEmpty() || !BuiltInRegistries.ITEM.getKey(output.getItem()).toString().contains(filter)) continue;
            }
            if (index++ < offset) continue;
            if (entries.size() == 16) { response.addProperty("next_offset", index - 1); break; }
            if (output == null) output = output(actor, recipe);
            var entry = new JsonObject(); entry.addProperty("recipe_id", recipe.getId().toString());
            entry.addProperty("type", BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()).toString());
            entry.add("output", PigmeeCommandDispatcher.item(output));
            entry.addProperty("output_available", !output.isEmpty());
            entries.add(entry);
        }
        response.add("recipes", entries);
        response.addProperty("source", "server_runtime_recipe_manager");
        return response;
    }

    private static ItemStack output(PigmeeServerPlayer actor, Recipe<?> recipe) {
        try {
            return recipe.getResultItem(actor.level().registryAccess());
        } catch (RuntimeException unavailable) {
            // Some machine recipes expose no vanilla item result.
            return ItemStack.EMPTY;
        }
    }

    private static JsonObject describe(PigmeeServerPlayer actor, Recipe<?> recipe) {
        var response = PigmeeCommandDispatcher.result("COMPLETED");
        response.addProperty("recipe_generation", PigmeeWorkstationRuntime.manager(actor.server).commands().recipeGeneration());
        response.addProperty("recipe_id", recipe.getId().toString());
        response.addProperty("type", BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()).toString());
        var output = output(actor, recipe);
        response.add("output", PigmeeCommandDispatcher.item(output));
        response.addProperty("output_available", !output.isEmpty());
        var ingredients = new JsonArray();
        int ingredientCharacters = 0;
        try {
            for (var ingredient : recipe.getIngredients()) {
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
                if (ingredientCharacters + entry.toString().length() > 12000) { response.addProperty("ingredients_truncated", true); break; }
                ingredientCharacters += entry.toString().length();
                ingredients.add(entry);
            }
            response.addProperty("ingredients_available", !ingredients.isEmpty());
        } catch (RuntimeException unavailable) {
            response.addProperty("ingredients_available", false);
        }
        response.add("ingredients", ingredients);
        response.addProperty("source", "server_runtime_recipe_manager");
        if (recipe instanceof AbstractCookingRecipe cooking) response.addProperty("cooking_ticks", cooking.getCookingTime());
        response.addProperty("special", recipe.isSpecial());
        response.addProperty("serializer_id", BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer()).toString());
        var conditions = new JsonObject(); conditions.addProperty("source", "runtime_native_recipe_serializer"); var declared = new JsonObject();
        try {
            response.addProperty("recipe_hash", signature(actor, recipe));
            response.addProperty("hash_source", "native_serializer_and_available_item_candidates");
            response.addProperty("codec_available", false);
        } catch (RuntimeException unavailable) {
            response.addProperty("codec_available", false);
        }
        if (recipe instanceof AbstractCookingRecipe cooking) {
            declared.addProperty("cooking_ticks", cooking.getCookingTime());
            declared.addProperty("experience", cooking.getExperience());
        }
        conditions.add("declared", declared); var unverified = new JsonArray();
        for (String field : new String[]{"current_machine_energy_and_supply", "current_machine_structure_and_tooling", "actual_machine_acceptance"}) unverified.add(field);
        conditions.add("requires_native_verification", unverified); response.add("machine_conditions", conditions);
        return response;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Recipe<?>> byte[] serializeToNetwork(T recipe) {
        var raw = Unpooled.buffer(256);
        try {
            var buf = new FriendlyByteBuf(raw);
            ((RecipeSerializer<T>) recipe.getSerializer()).toNetwork(buf, recipe);
            byte[] out = new byte[raw.readableBytes()];
            raw.readBytes(out);
            return out;
        } finally {
            raw.release();
        }
    }

    static String signature(PigmeeServerPlayer actor, Recipe<?> recipe) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            digest.update(recipe.getId().toString().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer()).toString().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            try {
                digest.update(serializeToNetwork(recipe));
            } catch (RuntimeException unavailable) {
                digest.update("native_network_serializer_unavailable".getBytes(StandardCharsets.UTF_8));
            }
            try {
                for (var ingredient : recipe.getIngredients()) {
                    var choices = new java.util.ArrayList<String>();
                    for (var stack : ingredient.getItems()) {
                        var tag = stack.getTag();
                        String patch = tag == null ? "" : tag.toString();
                        choices.add(BuiltInRegistries.ITEM.getKey(stack.getItem()) + ":" + stack.getCount() + ":" + patch);
                    }
                    choices.sort(String::compareTo);
                    var resolved = new JsonArray();
                    for (String choice : choices) resolved.add(choice);
                    digest.update((byte) 0);
                    digest.update(resolved.toString().getBytes(StandardCharsets.UTF_8));
                }
            } catch (RuntimeException unavailable) {
                digest.update("native_ingredients_unavailable".getBytes(StandardCharsets.UTF_8));
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static boolean current(PigmeeServerPlayer actor, Recipe<?> recipe, JsonObject request) {
        var live = actor.server.getRecipeManager().byKey(recipe.getId()); if (live.isEmpty()) return false;
        if (live.get() != recipe && !signature(actor, live.get()).equals(signature(actor, recipe))) return false;
        if (!request.has("expected_recipe_hash")) return true;
        String expected = PigmeeCommandDispatcher.text(request, "expected_recipe_hash"); if (!expected.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("expected_recipe_hash");
        return signature(actor, live.get()).equals(expected);
    }
}

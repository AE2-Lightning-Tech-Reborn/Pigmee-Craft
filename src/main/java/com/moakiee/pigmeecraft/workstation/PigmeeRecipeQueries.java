package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import java.util.Comparator;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.Recipe;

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
        response.addProperty("recipe_generation", PigmeeWorkstationRuntime.manager(actor.server).commands().recipeGeneration());
        for (var holder : recipes.getRecipes().stream().sorted(Comparator.comparing(recipe -> recipe.id().toString())).toList()) {
            ItemStack output = null;
            if (!holder.id().toString().contains(filter)) { output = output(actor, holder); if (output.isEmpty() || !BuiltInRegistries.ITEM.getKey(output.getItem()).toString().contains(filter)) continue; }
            if (index++ < offset) continue;
            if (entries.size() == 16) { response.addProperty("next_offset", index - 1); break; }
            if (output == null) output = output(actor, holder);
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
        response.addProperty("recipe_generation", PigmeeWorkstationRuntime.manager(actor.server).commands().recipeGeneration());
        response.addProperty("recipe_id", holder.id().toString());
        response.addProperty("type", BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType()).toString());
        var output = output(actor, holder);
        response.add("output", PigmeeCommandDispatcher.item(output));
        response.addProperty("output_available", !output.isEmpty());
        var ingredients = new JsonArray();
        int ingredientCharacters = 0;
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
        if (holder.value() instanceof AbstractCookingRecipe cooking) response.addProperty("cooking_ticks", cooking.getCookingTime());
        response.addProperty("special", holder.value().isSpecial());
        response.addProperty("serializer_id", BuiltInRegistries.RECIPE_SERIALIZER.getKey(holder.value().getSerializer()).toString());
        var conditions = new JsonObject(); conditions.addProperty("source", "runtime_native_recipe_serializer"); var declared = new JsonObject();
        try {
            var encoded = encoding(actor, holder); response.addProperty("recipe_hash", hash(actor, holder, encoded)); response.addProperty("hash_source", "native_serializer_and_available_item_candidates"); response.addProperty("codec_available", true);
            if (encoded.toString().length() <= 8192 && shallow(encoded)) response.add("recipe_codec", encoded);
            else {
                response.addProperty("codec_truncated", true); var brief = new JsonObject();
                if (encoded.isJsonObject()) for (var entry : encoded.getAsJsonObject().entrySet()) { if (entry.getValue().isJsonPrimitive() && entry.getValue().toString().length() <= 256 && brief.toString().length() < 7000) brief.add(entry.getKey(), entry.getValue()); }
                response.add("recipe_codec", brief);
            }
            if (encoded.isJsonObject()) for (var entry : encoded.getAsJsonObject().entrySet()) {
                String key = entry.getKey().toLowerCase(java.util.Locale.ROOT);
                if (java.util.List.of("energy", "temperature", "fluid", "chemical", "pressure", "structure", "mold", "time", "duration", "ticks", "tool", "catalyst", "biome", "dimension", "condition", "heat").stream().anyMatch(key::contains)
                        && declared.toString().length() + entry.getValue().toString().length() < 4096 && shallow(entry.getValue())) declared.add(entry.getKey(), entry.getValue());
            }
        } catch (RuntimeException unavailable) { response.addProperty("codec_available", false); }
        if (holder.value() instanceof AbstractCookingRecipe cooking) { declared.addProperty("cooking_ticks", cooking.getCookingTime()); declared.addProperty("experience", cooking.getExperience()); }
        conditions.add("declared", declared); var unverified = new JsonArray();
        for (String field : new String[]{"current_machine_energy_and_supply", "current_machine_structure_and_tooling", "actual_machine_acceptance"}) unverified.add(field);
        conditions.add("requires_native_verification", unverified); response.add("machine_conditions", conditions);
        return response;
    }
    private static JsonElement encoding(PigmeeServerPlayer actor, RecipeHolder<?> holder) { return Recipe.CODEC.encodeStart(actor.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE), holder.value()).getOrThrow(); }
    private static boolean shallow(JsonElement encoded) {
        record Node(JsonElement value, int depth) {} var pending = new java.util.ArrayDeque<Node>(); pending.add(new Node(encoded, 0)); int count = 0;
        while (!pending.isEmpty()) { var node = pending.removeFirst(); if (++count > 2048 || node.depth > 10) return false;
            if (node.value.isJsonObject()) for (var value : node.value.getAsJsonObject().entrySet()) pending.add(new Node(value.getValue(), node.depth + 1));
            else if (node.value.isJsonArray()) for (var value : node.value.getAsJsonArray()) pending.add(new Node(value, node.depth + 1));
        } return true;
    }
    private static JsonElement canonical(JsonElement value) {
        if (value.isJsonObject()) { var result = new JsonObject(); value.getAsJsonObject().keySet().stream().sorted().forEach(key -> result.add(key, canonical(value.getAsJsonObject().get(key)))); return result; }
        if (value.isJsonArray()) { var result = new JsonArray(); for (var entry : value.getAsJsonArray()) result.add(canonical(entry)); return result; }
        return value.deepCopy();
    }
    private static String hash(PigmeeServerPlayer actor, RecipeHolder<?> holder, JsonElement encoded) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256"); digest.update(canonical(encoded).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            try { for (var ingredient : holder.value().getIngredients()) {
                var choices = new java.util.ArrayList<String>();
                for (var stack : ingredient.getItems()) { String patch = stack.getComponentsPatch().isEmpty() ? "" : canonical(net.minecraft.core.component.DataComponentPatch.CODEC.encodeStart(actor.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE), stack.getComponentsPatch()).getOrThrow()).toString(); choices.add(BuiltInRegistries.ITEM.getKey(stack.getItem()) + ":" + stack.getCount() + ":" + patch); }
                choices.sort(String::compareTo); var resolved = new JsonArray(); for (String choice : choices) resolved.add(choice); digest.update((byte) 0); digest.update(resolved.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } } catch (RuntimeException unavailable) { digest.update("native_ingredients_unavailable".getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
            return java.util.HexFormat.of().formatHex(digest.digest());
        }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    static String signature(PigmeeServerPlayer actor, RecipeHolder<?> holder) { return hash(actor, holder, encoding(actor, holder)); }
    static boolean current(PigmeeServerPlayer actor, RecipeHolder<?> holder, JsonObject request) {
        var live = actor.server.getRecipeManager().byKey(holder.id()); if (live.isEmpty()) return false;
        if (live.get().value() != holder.value() && !signature(actor, live.get()).equals(signature(actor, holder))) return false;
        if (!request.has("expected_recipe_hash")) return true;
        String expected = PigmeeCommandDispatcher.text(request, "expected_recipe_hash"); if (!expected.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("expected_recipe_hash");
        return signature(actor, live.get()).equals(expected);
    }
}

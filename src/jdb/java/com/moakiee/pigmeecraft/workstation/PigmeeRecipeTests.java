package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runtime manager replacement and the same native serializers used by data packs. */
@GameTestHolder("pigmeecraft_pigmee_recipes")
@PrefixGameTestTemplate(false)
public final class PigmeeRecipeTests {
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeCodecReportsConstraintsAndChangedRecipesInvalidateHashes(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var body = PigmeeCommandGameTests.actor(h, UUID.randomUUID(), 47500);
        var recipes = h.getLevel().getRecipeManager(); var original = List.copyOf(recipes.getRecipes());
        var originalTags = net.minecraft.core.registries.BuiltInRegistries.ITEM.getTags().collect(java.util.stream.Collectors.toMap(com.mojang.datafixers.util.Pair::getFirst, pair -> pair.getSecond().stream().toList()));
        try {
            var marked = DataComponentIngredient.of(true, DataComponents.CUSTOM_NAME, Component.literal("Marked stone"), Items.STONE);
            var id = ResourceLocation.parse("pigmeecraft:runtime_components");
            var first = new RecipeHolder<>(id, new ShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(Items.DIAMOND, 2), NonNullList.of(Ingredient.EMPTY, marked)));
            var cooking = new RecipeHolder<>(ResourceLocation.parse("pigmeecraft:runtime_cooking"), new SmeltingRecipe("", CookingBookCategory.MISC, Ingredient.of(Items.SAND), new ItemStack(Items.GLASS), .25F, 123));
            var entries = new ArrayList<RecipeHolder<?>>(original); entries.add(first); entries.add(cooking); recipes.replaceRecipes(entries);
            sync(h);
            var request = inspect(manager.commands(), body, id); var initial = manager.commands().execute(body.owner(), request); expect(h, initial, "COMPLETED");
            h.assertTrue(initial.get("codec_available").getAsBoolean() && initial.getAsJsonObject("output").get("count").getAsInt() == 2, "native result quantity");
            var codec = initial.getAsJsonObject("recipe_codec"); h.assertTrue(codec.toString().contains("minecraft:custom_name") && codec.toString().contains("strict"), "native component predicate and strict matching encoded");
            var stack = new ItemStack(Items.STONE); stack.set(DataComponents.CUSTOM_NAME, Component.literal("Marked stone"));
            h.assertTrue(marked.test(stack) && !marked.test(new ItemStack(Items.STONE)), "constraint has actual native matching behavior");
            h.assertTrue(initial.equals(manager.commands().execute(body.owner(), request)), "stable hash and source across reads");
            var detail = manager.commands().execute(body.owner(), inspect(manager.commands(), body, cooking.id())); expect(h, detail, "COMPLETED");
            h.assertTrue(detail.getAsJsonObject("machine_conditions").getAsJsonObject("declared").get("cooking_ticks").getAsInt() == 123 && detail.getAsJsonObject("machine_conditions").getAsJsonArray("requires_native_verification").size() == 3, "known cooking condition separated from current machine verification");
            var second = new RecipeHolder<>(id, new ShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(Items.DIAMOND, 3), NonNullList.of(Ingredient.EMPTY, marked)));
            entries.remove(first); entries.add(second); recipes.replaceRecipes(entries); sync(h);
            var changed = manager.commands().execute(body.owner(), request); expect(h, changed, "COMPLETED");
            h.assertTrue(!changed.get("recipe_hash").equals(initial.get("recipe_hash")) && changed.getAsJsonObject("output").get("count").getAsInt() == 3 && changed.get("recipe_generation").getAsInt() > initial.get("recipe_generation").getAsInt(), "runtime replacement updates quantity, hash and generation");
            var old = new JsonObject(); old.add("expected_recipe_hash", initial.get("recipe_hash")); h.assertTrue(!PigmeeRecipeQueries.current(body, second, old) && !PigmeeRecipeQueries.current(body, first, new JsonObject()), "old declared hash and stale native recipe rejected");
            entries.remove(second); recipes.replaceRecipes(entries); sync(h); expect(h, manager.commands().execute(body.owner(), request), "TARGET_CHANGED");
            var large = DataComponentIngredient.of(true, DataComponents.CUSTOM_NAME, Component.literal("x".repeat(12000)), Items.STONE);
            var huge = new RecipeHolder<>(id, new ShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(Items.DIAMOND), NonNullList.of(Ingredient.EMPTY, large))); entries.add(huge); recipes.replaceRecipes(entries); sync(h);
            var bounded = manager.commands().execute(body.owner(), request); expect(h, bounded, "COMPLETED"); h.assertTrue(bounded.get("codec_truncated").getAsBoolean() && bounded.has("recipe_hash") && bounded.toString().length() < 30000, "large component recipe has bounded payload and content hash");
            var tag = new net.minecraft.nbt.CompoundTag(); var cursor = tag; for (int i = 0; i < 20; i++) { var next = new net.minecraft.nbt.CompoundTag(); cursor.put("nested", next); cursor = next; }
            var nested = DataComponentIngredient.of(true, DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag), Items.STONE);
            entries.remove(huge); entries.add(new RecipeHolder<>(id, new ShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(Items.DIAMOND), NonNullList.of(Ingredient.EMPTY, nested)))); recipes.replaceRecipes(entries); sync(h);
            var deep = manager.commands().execute(body.owner(), request); expect(h, deep, "COMPLETED"); h.assertTrue(deep.equals(PigmeeHttpEndpoint.parse(deep.toString())) && deep.has("recipe_hash"), "deep recipe components fit the real client reply parser");
            var tagKey = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, ResourceLocation.parse("pigmeecraft:runtime_members")); var tags = new java.util.HashMap<>(originalTags);
            tags.put(tagKey, List.of(Items.STONE.builtInRegistryHolder())); net.minecraft.core.registries.BuiltInRegistries.ITEM.bindTags(tags);
            entries.removeIf(recipe -> recipe.id().equals(id)); var tagged = new RecipeHolder<>(id, new ShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(Items.GLASS), NonNullList.of(Ingredient.EMPTY, Ingredient.of(tagKey)))); entries.add(tagged); recipes.replaceRecipes(entries); sync(h);
            var beforeTag = manager.commands().execute(body.owner(), request); expect(h, beforeTag, "COMPLETED");
            tags.put(tagKey, List.of(Items.DIAMOND.builtInRegistryHolder())); net.minecraft.core.registries.BuiltInRegistries.ITEM.bindTags(tags);
            entries.remove(tagged); var rebound = new RecipeHolder<>(id, new ShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(Items.GLASS), NonNullList.of(Ingredient.EMPTY, Ingredient.of(tagKey)))); entries.add(rebound); recipes.replaceRecipes(entries); sync(h);
            var afterTag = manager.commands().execute(body.owner(), request); expect(h, afterTag, "COMPLETED"); h.assertTrue(beforeTag.get("recipe_codec").equals(afterTag.get("recipe_codec")) && !beforeTag.get("recipe_hash").equals(afterTag.get("recipe_hash")), "resolved tag membership changes hash even with identical recipe JSON");
            h.assertTrue(!PigmeeRecipeQueries.current(body, tagged, new JsonObject()), "cached old tag recipe invalidated");
            var special = original.stream().filter(recipe -> recipe.value().isSpecial()).findFirst().orElseThrow(); var nativeSpecial = manager.commands().execute(body.owner(), inspect(manager.commands(), body, special.id())); expect(h, nativeSpecial, "COMPLETED"); h.assertTrue(nativeSpecial.get("special").getAsBoolean() && nativeSpecial.has("output_available"), "special serializer preserves availability diagnostics");
        } finally { net.minecraft.core.registries.BuiltInRegistries.ITEM.bindTags(originalTags); recipes.replaceRecipes(original); sync(h); manager.deactivate(body.getUUID()); }
        h.succeed();
    }
    private static void sync(GameTestHelper h) { PigmeeWorkstationRuntime.syncDatapacks(new net.neoforged.neoforge.event.OnDatapackSyncEvent(h.getLevel().getServer().getPlayerList(), null)); }
    private static JsonObject inspect(PigmeeCommandDispatcher dispatcher, PigmeeServerPlayer body, ResourceLocation id) { var request = PigmeeCommandGameTests.request(dispatcher, "recipes.inspect", body.getUUID()); request.addProperty("recipe_id", id.toString()); return request; }
    private static void expect(GameTestHelper h, JsonObject response, String status) { h.assertTrue(response.get("status").getAsString().equals(status), "expected " + status + ": " + response); }
}

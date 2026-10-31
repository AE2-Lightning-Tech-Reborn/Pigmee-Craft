package com.moakiee.pigmeecraft.recipe;

import com.moakiee.pigmeecraft.recipe.HyperdimensionalPigmeeConversionRecipe;
import com.moakiee.pigmeecraft.integration.lt.PigmeeConversionLogic;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class HyperdimensionalPigmeeConversionRecipeContractTest {
    @Test
    void spendsItsConversionAndReturnsAsAnOrdinaryPigmee() throws Exception {
        String source = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/recipe/HyperdimensionalPigmeeConversionRecipe.java"));

        assertTrue(source.contains("stack.is(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get())"));
        assertTrue(source.contains("PigmeeConversionLogic.canConvert(target)"));
        assertTrue(source.contains("PigmeeConversionLogic.createResult(findTarget(input))"));
        assertFalse(source.contains("copyWithCount"));
        assertTrue(source.contains("getRemainingItems(CraftingInput input)"));
        assertTrue(source.contains("new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get())"));
    }

    @Test
    void registersTheItemBlockAndSpecialRecipe() throws Exception {
        String fumos = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/registry/PigmeeFumos.java"));
        String registry = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/registry/PigmeeRecipeTypes.java"));
        String blockEntities = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/registry/PigmeeBlockEntities.java"));
        String creativeTab = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/PigmeeCraft.java"));
        String renderers = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/client/render/PigmeeRenderers.java"));
        var recipe = JsonParser.parseString(Files.readString(Path.of(
                "src/main/resources/data/pigmeecraft/recipe/hyperdimensional_pigmee_conversion.json")))
                .getAsJsonObject();

        assertTrue(fumos.contains("\"hyperdimensional_pigmee_fumo\""));
        assertTrue(registry.contains("HYPERDIMENSIONAL_PIGMEE_CONVERSION_SERIALIZER"));
        assertTrue(registry.contains("HyperdimensionalPigmeeConversionRecipe::new"));
        assertTrue(blockEntities.contains("PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO.get()"));
        assertFalse(creativeTab.contains("output.accept(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get())"));
        assertTrue(renderers.contains("wrapFumoItemModel(event, \"hyperdimensional_pigmee_fumo\")"));
        assertEquals("pigmeecraft:hyperdimensional_pigmee_conversion", recipe.get("type").getAsString());
        assertTrue(Files.exists(Path.of(
                "src/main/resources/assets/pigmeecraft/blockstates/hyperdimensional_pigmee_fumo.json")));
        assertTrue(Files.exists(Path.of(
                "src/main/resources/assets/pigmeecraft/models/item/hyperdimensional_pigmee_fumo.json")));
        assertTrue(Files.exists(Path.of(
                "src/main/resources/data/pigmeecraft/loot_table/blocks/hyperdimensional_pigmee_fumo.json")));
    }

    @Test
    void describesItsOneUseConversionOnlyRole() throws Exception {
        String translations = Files.readString(Path.of(
                "src/main/resources/assets/pigmeecraft/lang/zh_cn.json"));

        assertTrue(translations.contains(
                "\"block.pigmeecraft.hyperdimensional_pigmee_fumo\": \"超维猪咪\""));
        assertTrue(translations.contains("一只猪咪在时空中走了一遭"));
        assertTrue(translations.contains("把复制万物的能力遗落在了彼端"));
        assertTrue(translations.contains("仅残余最后一次跨越界限的力量"));
        assertTrue(translations.contains("它会变回最初的猪咪"));
    }

    @Test
    void completingAConversionGrantsTheHiddenTruePigmeeCraftnologyAdvancement() throws Exception {
        String advancement = Files.readString(Path.of(
                "src/main/resources/data/pigmeecraft/advancement/main/true_pigmee_technology.json"));

        assertTrue(advancement.contains("\"parent\": \"pigmeecraft:main/pigmee_technology\""));
        assertTrue(advancement.contains("\"trigger\": \"minecraft:recipe_crafted\""));
        assertTrue(advancement.contains(
                "\"recipe_id\": \"pigmeecraft:hyperdimensional_pigmee_conversion\""));
        assertTrue(advancement.contains("\"hidden\": true"));
    }

}

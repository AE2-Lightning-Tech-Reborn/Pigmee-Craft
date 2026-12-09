package com.moakiee.pigmeecraft.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class PigmeeRecipeContractTest {
    private static final Path RECIPE_ROOT = Path.of("src/main/resources/data/pigmeecraft/recipe");
    private static final List<String> PIGMEE_TECH_RECIPES = List.of(
            "pigmee_pattern_provider.json",
            "pigmee_molecular_assembler.json",
            "pigmee_mentalmath_unit.json",
            "pigmee_item_cell_housing.json",
            "pigmee_storage_component.json",
            "pigmee_storage_cell_from_housing.json");

    @Test
    void pigmeeTechDependsOnlyOnPigmeesAndOrdinaryHelperTools() throws Exception {
        for (String filename : PIGMEE_TECH_RECIPES) {
            String recipe = Files.readString(RECIPE_ROOT.resolve(filename));
            assertFalse(recipe.contains("_processor\""), filename);
            assertFalse(recipe.contains("\"ae2:crafting_unit\""), filename);
            assertFalse(recipe.contains("\"ae2:crafting_accelerator\""), filename);
            assertFalse(recipe.contains("\"ae2:"), filename);
        }
    }

    @Test
    void functionalBlocksUseFullThreeByThreeWorkbenchLayouts() throws Exception {
        for (String filename : List.of(
                "pigmee_pattern_provider.json",
                "pigmee_molecular_assembler.json",
                "pigmee_mentalmath_unit.json",
                "pigmee_item_cell_housing.json",
                "pigmee_storage_component.json")) {
            JsonObject recipe = readRecipe(filename);
            assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString(), filename);
            assertEquals(3, recipe.getAsJsonArray("pattern").size(), filename);
            recipe.getAsJsonArray("pattern").forEach(
                    row -> assertEquals(3, row.getAsString().length(), filename));
        }
    }

    @Test
    void pigmeeStorageLooksLikeStorageAndTheHousingLooksLikeAHousing() throws Exception {
        JsonObject component = readRecipe("pigmee_storage_component.json");
        String componentJson = component.toString();
        assertTrue(componentJson.contains("pigmeecraft:pigmee_fumo"));
        assertTrue(componentJson.contains("minecraft:chest"));
        assertTrue(componentJson.contains("minecraft:stone_button"));

        JsonObject housing = readRecipe("pigmee_item_cell_housing.json");
        String housingJson = housing.toString();
        assertTrue(housingJson.contains("minecraft:pink_wool"));
        assertTrue(housingJson.contains("minecraft:glass_pane"));
        assertTrue(housingJson.contains("minecraft:iron_nugget"));
        assertFalse(housingJson.contains("pigmeecraft:pigmee_fumo"));
    }

    @Test
    void mentalmathUnitIsAFullPhysicalControlPanel() throws Exception {
        JsonObject recipe = readRecipe("pigmee_mentalmath_unit.json");
        String json = recipe.toString();
        assertTrue(json.contains("pigmeecraft:pigmee_storage_component"));
        assertTrue(json.contains("minecraft:stone_button"));
        assertTrue(json.contains("minecraft:lever"));
        assertTrue(json.contains("minecraft:stone_pressure_plate"));
        assertEquals("BBB", recipe.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("LCL", recipe.getAsJsonArray("pattern").get(1).getAsString());
        assertEquals("PPP", recipe.getAsJsonArray("pattern").get(2).getAsString());
    }

    @Test
    void pigmeeCoreAndBothPigmeeCraftnologyAdvancementsCoexist() throws Exception {
        String pigBrainOverload = Files.readString(Path.of(
                "src/main/resources/data/pigmeecraft/advancement/main/pig_brain_overload.json"));
        String pigmeeTechnology = Files.readString(Path.of(
                "src/main/resources/data/pigmeecraft/advancement/main/pigmee_technology.json"));
        String pigZip = Files.readString(Path.of(
                "src/main/resources/data/pigmeecraft/advancement/main/pig_zip.json"));
        String translations = Files.readString(Path.of(
                "src/main/resources/assets/pigmeecraft/lang/zh_cn.json"));

        assertTrue(pigBrainOverload.contains("\"parent\": \"pigmeecraft:main/pig_zip\""));
        assertTrue(pigBrainOverload.contains("\"trigger\": \"minecraft:recipe_crafted\""));
        assertTrue(pigBrainOverload.contains("\"recipe_id\": \"pigmeecraft:pigmee_mentalmath_unit\""));
        assertTrue(pigBrainOverload.contains("\"hidden\": false"));

        assertTrue(pigmeeTechnology.contains("\"parent\": \"pigmeecraft:main/pig_zip\""));
        assertTrue(pigmeeTechnology.contains("\"recipe_id\": \"pigmeecraft:pigmee_pattern_provider\""));
        assertTrue(pigmeeTechnology.contains("\"recipe_id\": \"pigmeecraft:pigmee_mentalmath_unit\""));
        assertTrue(pigmeeTechnology.contains("\"recipe_id\": \"pigmeecraft:pigmee_storage_cell_from_housing\""));

        assertTrue(pigZip.contains("\"id\": \"pigmeecraft:pigmee_core\""));
        assertTrue(pigZip.contains("\"trigger\": \"minecraft:inventory_changed\""));
        assertTrue(pigZip.contains("\"items\": \"pigmeecraft:pigmee_core\""));
        assertTrue(translations.contains("\"advancements.pigmeecraft.pig_zip.title\": \"猪.zip\""));
        assertFalse(JsonParser.parseString(translations).getAsJsonObject()
                .get("advancements.pigmeecraft.pig_zip.description").getAsString().isBlank());
        assertTrue(translations.contains("\"advancements.pigmeecraft.pig_brain_overload.title\": \"猪脑过载\""));
        assertTrue(translations.contains("\"advancements.pigmeecraft.pigmee_technology.title\": \"猪咪科技\""));
    }

    @Test
    void jeiExplainsHowToObtainThePigmeeCore() throws Exception {
        String jeiPlugin = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/integration/jei/PigmeeJeiPlugin.java"));
        String translations = Files.readString(Path.of(
                "src/main/resources/assets/pigmeecraft/lang/zh_cn.json"));

        assertTrue(jeiPlugin.contains("registration.addIngredientInfo("));
        assertTrue(jeiPlugin.contains("PigmeeItems.PIGMEE_CORE.get()"));
        assertTrue(jeiPlugin.contains("\"jei.pigmeecraft.pigmee_core.info\""));
        assertTrue(translations.contains("\"jei.pigmeecraft.pigmee_core.info\""));
        assertTrue(translations.contains("让成年猪站在铁块上"));
        assertTrue(translations.contains("下落的铁砧"));
    }

    @Test
    void honeyGlazedCarrotHakimiAndLowYieldPigBeeRecipesStayAligned() throws Exception {
        JsonObject carrot = readRecipe("honey_glazed_carrot.json");
        assertEquals("minecraft:crafting_shaped", carrot.get("type").getAsString());
        assertEquals("HHH", carrot.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("HCH", carrot.getAsJsonArray("pattern").get(1).getAsString());
        assertEquals("HHH", carrot.getAsJsonArray("pattern").get(2).getAsString());
        assertEquals("minecraft:honey_bottle",
                carrot.getAsJsonObject("key").getAsJsonObject("H").get("item").getAsString());
        assertEquals("minecraft:carrot",
                carrot.getAsJsonObject("key").getAsJsonObject("C").get("item").getAsString());
        assertEquals(1, carrot.getAsJsonObject("result").get("count").getAsInt());

        JsonObject hakimi = readRecipe("hakimi_fumo.json");
        String hakimiJson = hakimi.toString();
        assertTrue(hakimiJson.contains("pigmeecraft:honey_glazed_carrot"));
        assertTrue(hakimiJson.contains("pigmeecraft:pigmee_fumo"));
        assertFalse(hakimiJson.contains("minecraft:honey_bottle"));

        JsonObject pigBeeData = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/data/pigmeecraft/productivebees/pig_bee.json"))).getAsJsonObject();
        assertTrue(pigBeeData.get("createComb").getAsBoolean());
        assertEquals("pigmeecraft:honey_glazed_carrot", pigBeeData.get("breedingItem").getAsString());

        JsonObject produce = readRecipe("bee_produce/pig_bee.json");
        assertEquals("productivebees:advanced_beehive", produce.get("type").getAsString());
        assertEquals(0.02, produce.getAsJsonArray("results").get(0).getAsJsonObject().get("chance").getAsDouble(), 1e-6);

        JsonObject centrifuge = readRecipe("centrifuge/honeycomb_pig_bee.json");
        assertEquals("productivebees:centrifuge", centrifuge.get("type").getAsString());
        String centJson = centrifuge.toString();
        assertTrue(centJson.contains("minecraft:carrot"));
        assertTrue(centJson.contains("minecraft:pink_wool"));
        assertTrue(centJson.contains("pigmeecraft:dye_base"));
        assertTrue(centJson.contains("pigmeecraft:honey_glazed_carrot"));
        assertTrue(centJson.contains("pigmeecraft:pigmee_fumo"));
        assertEquals(10, centrifuge.getAsJsonObject("fluid").get("amount").getAsInt());
    }

    private static JsonObject readRecipe(String filename) throws Exception {
        return JsonParser.parseString(Files.readString(RECIPE_ROOT.resolve(filename))).getAsJsonObject();
    }

}

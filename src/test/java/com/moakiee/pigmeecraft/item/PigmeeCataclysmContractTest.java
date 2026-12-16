package com.moakiee.pigmeecraft.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

final class PigmeeCataclysmContractTest {
    private static final List<String> IDS = List.of(
            "ignis_pigmee_fumo",
            "monstrosity_pigmee_fumo",
            "scylla_pigmee_fumo",
            "maledictus_pigmee_fumo",
            "remnant_pigmee_fumo",
            "leviathan_pigmee_fumo",
            "harbinger_pigmee_fumo",
            "guardian_pigmee_fumo");

    private static final List<String> GUIDE_SLUGS = List.of(
            "ignis-pigmee",
            "monstrosity-pigmee",
            "scylla-pigmee",
            "maledictus-pigmee",
            "remnant-pigmee",
            "leviathan-pigmee",
            "harbinger-pigmee",
            "guardian-pigmee");

    @Test
    void allCataclysmPigmeesHaveBossModelsLootAndLang() throws Exception {
        JsonObject zh = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/pigmeecraft/lang/zh_cn.json"))).getAsJsonObject();
        JsonObject en = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/pigmeecraft/lang/en_us.json"))).getAsJsonObject();

        assertTrue(zh.has("pigmeecraft.guide.pack.cataclysm"));
        assertTrue(en.has("pigmeecraft.guide.pack.cataclysm"));
        assertTrue(zh.has("jei.pigmeecraft.cataclysm_pigmee.info"));
        assertTrue(en.has("jei.pigmeecraft.cataclysm_pigmee.info"));

        Path assets = Path.of("src/main/resources/assets/pigmeecraft");
        for (String id : IDS) {
            String model = "pigmeecraft:block/" + id;
            JsonObject variants = readJson(assets.resolve("blockstates/" + id + ".json")).getAsJsonObject("variants");
            for (String facing : List.of("north", "east", "south", "west")) {
                assertEquals(model, variants.getAsJsonObject("facing=" + facing).get("model").getAsString());
            }
            JsonObject item = readJson(assets.resolve("models/item/" + id + ".json"));
            assertEquals(model, item.get("parent").getAsString());
            JsonObject block = readJson(assets.resolve("models/block/" + id + ".json"));
            assertEquals(model, block.getAsJsonObject("textures").get("armor").getAsString());
            assertTrue(block.getAsJsonArray("elements").size() > 6, id);
            assertTrue(Files.isRegularFile(assets.resolve("textures/block/" + id + ".png")), id);

            String loot = Files.readString(Path.of("src/main/resources/data/pigmeecraft/loot_tables/blocks/" + id + ".json"));
            assertTrue(loot.contains("\"pigmeecraft:" + id + "\""), "Loot table missing item id: " + id);

            assertTrue(zh.has("block.pigmeecraft." + id), "Missing zh_cn name for " + id);
            assertTrue(en.has("block.pigmeecraft." + id), "Missing en_us name for " + id);
            assertTrue(zh.has("tooltip.pigmeecraft." + id), "Missing concise zh_cn tooltip for " + id);
            assertTrue(en.has("tooltip.pigmeecraft." + id), "Missing concise en_us tooltip for " + id);
        }
    }

    @Test
    void animatedPartsReassembleTheCompletePigmee() throws IOException {
        Path models = Path.of("src/main/resources/assets/pigmeecraft/models/block");
        for (String boss : List.of("scylla", "maledictus", "leviathan")) {
            String id = boss + "_pigmee_fumo";
            JsonObject whole = readJson(models.resolve(id + ".json"));
            List<JsonElement> remaining = new ArrayList<>();
            whole.getAsJsonArray("elements").forEach(remaining::add);
            List<String> parts = boss.equals("leviathan")
                    ? List.of("body", "tail") : List.of("body", "left", "right");
            for (String part : parts) {
                JsonObject piece = readJson(models.resolve(id).resolve(part + ".json"));
                assertEquals(whole.get("textures"), piece.get("textures"), id);
                assertTrue(piece.getAsJsonArray("elements").size() > 0, id + "/" + part);
                for (JsonElement element : piece.getAsJsonArray("elements")) {
                    assertTrue(remaining.remove(element), id + "/" + part);
                }
            }
            assertTrue(remaining.isEmpty(), id);
        }
    }

    @Test
    void allCataclysmPigmeesHaveBilingualGuideMePages() throws Exception {
        Path guideRoot = Path.of("src/main/resources/resourcepacks/guide_cataclysm");
        assertTrue(Files.exists(guideRoot.resolve("pack.mcmeta")));
        assertTrue(Files.exists(guideRoot.resolve("assets/pigmeecraft/guides/pigmeecraft/guide/integrations/cataclysm/index.md")));
        assertTrue(Files.exists(guideRoot.resolve("assets/pigmeecraft/guides/pigmeecraft/guide/_zh_cn/integrations/cataclysm/index.md")));

        assertEquals(IDS.size(), GUIDE_SLUGS.size());
        for (int i = 0; i < IDS.size(); i++) {
            String id = IDS.get(i);
            String slug = GUIDE_SLUGS.get(i);
            String enPage = Files.readString(guideRoot.resolve(
                    "assets/pigmeecraft/guides/pigmeecraft/guide/integrations/cataclysm/" + slug + ".md"));
            String zhPage = Files.readString(guideRoot.resolve(
                    "assets/pigmeecraft/guides/pigmeecraft/guide/_zh_cn/integrations/cataclysm/" + slug + ".md"));
            assertTrue(enPage.contains("pigmeecraft:" + id), "English guide page missing item id: " + slug);
            assertTrue(zhPage.contains("pigmeecraft:" + id), "Chinese guide page missing item id: " + slug);
        }
    }

    private static JsonObject readJson(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
}

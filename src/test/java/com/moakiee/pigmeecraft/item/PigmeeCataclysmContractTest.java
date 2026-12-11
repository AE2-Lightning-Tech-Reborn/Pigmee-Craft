package com.moakiee.pigmeecraft.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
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
    void allCataclysmPigmeesReuseStandardPigmeeModelsAndHaveLootAndLang() throws Exception {
        JsonObject zh = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/pigmeecraft/lang/zh_cn.json"))).getAsJsonObject();
        JsonObject en = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/pigmeecraft/lang/en_us.json"))).getAsJsonObject();

        assertTrue(zh.has("pigmeecraft.guide.pack.cataclysm"));
        assertTrue(en.has("pigmeecraft.guide.pack.cataclysm"));

        for (String id : IDS) {
            String blockstate = Files.readString(Path.of("src/main/resources/assets/pigmeecraft/blockstates/" + id + ".json"));
            assertTrue(blockstate.contains("pigmeecraft:block/pigmee_fumo"), "Blockstate must reuse pigmee_fumo: " + id);

            String itemModel = Files.readString(Path.of("src/main/resources/assets/pigmeecraft/models/item/" + id + ".json"));
            assertTrue(itemModel.contains("pigmeecraft:item/pigmee_fumo"), "Item model must reuse pigmee_fumo: " + id);

            String loot = Files.readString(Path.of("src/main/resources/data/pigmeecraft/loot_table/blocks/" + id + ".json"));
            assertTrue(loot.contains("\"pigmeecraft:" + id + "\""), "Loot table missing item id: " + id);

            assertTrue(zh.has("block.pigmeecraft." + id), "Missing zh_cn name for " + id);
            assertTrue(en.has("block.pigmeecraft." + id), "Missing en_us name for " + id);
            assertTrue(zh.has("tooltip.pigmeecraft." + id), "Missing concise zh_cn tooltip for " + id);
            assertTrue(en.has("tooltip.pigmeecraft." + id), "Missing concise en_us tooltip for " + id);
        }
    }

    @Test
    void allCataclysmPigmeesHaveBilingualGuideMePagesAndMixinGuard() throws Exception {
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

        String mixinPlugin = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/mixin/PigmeeMixinPlugin.java"));
        assertTrue(mixinPlugin.contains("mixinClassName.contains(\".cataclysm.\")"));
        assertTrue(mixinPlugin.contains("loaded(\"cataclysm\")"));
    }
}

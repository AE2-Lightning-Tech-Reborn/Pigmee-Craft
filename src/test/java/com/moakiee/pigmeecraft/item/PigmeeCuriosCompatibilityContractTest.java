package com.moakiee.pigmeecraft.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

final class PigmeeCuriosCompatibilityContractTest {
    private static final Path RESOURCE_ROOT = Path.of("src/main/resources/data");

    @Test
    void addonPigmeesShareTheStandardCuriosHeadSlot() throws Exception {
        JsonObject tag = readJson("curios/tags/items/head.json");
        Set<String> values = tag.getAsJsonArray("values").asList().stream()
                .map(element -> element.isJsonObject() ? element.getAsJsonObject().get("id").getAsString() : element.getAsString())
                .collect(Collectors.toSet());

        assertFalse(tag.get("replace").getAsBoolean());
        assertEquals(Set.of(
                "pigmeecraft:pigmee_fumo",
                "pigmeecraft:hakimi_fumo",
                "pigmeecraft:hyperdimensional_pigmee_fumo",
                "pigmeecraft:creative_pigmee_fumo",
                "pigmeecraft:flying_pigmee_fumo",
                "pigmeecraft:winged_pigmee_fumo",
                "pigmeecraft:rainbow_pigmee_fumo",
                "pigmeecraft:royal_pigmee_fumo",
                "pigmeecraft:ember_pigmee_fumo",
                "pigmeecraft:frost_pigmee_fumo",
                "pigmeecraft:transcendent_pigmee_fumo",
                "pigmeecraft:ignis_pigmee_fumo",
                "pigmeecraft:monstrosity_pigmee_fumo",
                "pigmeecraft:scylla_pigmee_fumo",
                "pigmeecraft:maledictus_pigmee_fumo",
                "pigmeecraft:remnant_pigmee_fumo",
                "pigmeecraft:leviathan_pigmee_fumo",
                "pigmeecraft:harbinger_pigmee_fumo",
                "pigmeecraft:guardian_pigmee_fumo"), values);
    }

    @Test
    void ae2ltEnablesOneStandardHeadSlotForPlayers() throws Exception {
        JsonObject entities = readJson("pigmeecraft/curios/entities/player_pigmee_head.json");

        assertEquals(1, entities.getAsJsonArray("entities").size());
        assertEquals("player", entities.getAsJsonArray("entities").get(0).getAsString());
        assertEquals(1, entities.getAsJsonArray("slots").size());
        assertEquals("head", entities.getAsJsonArray("slots").get(0).getAsString());

    }

    @Test
    void clientRenderingIsRegisteredOnlyBehindTheOptionalCuriosBoundary() throws Exception {
        String clientSetup = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/client/PigmeeClientSetup.java"));
        String bridge = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/client/equipment/PigmeeCuriosClientBridge.java"));

        assertTrue(clientSetup.contains("ModList.get().isLoaded(\"curios\")"));
        assertTrue(clientSetup.contains("PigmeeCuriosClientBridge.registerRenderers()"));
        assertEquals(9, countOccurrences(bridge, "CuriosRendererRegistry.register("));
        assertTrue(bridge.contains("CuriosRendererRegistry.register(AnvilPigmees.item(variant)"));
        assertTrue(bridge.contains("CuriosRendererRegistry.register(CataclysmPigmees.item(variant)"));
        assertTrue(bridge.contains("PigmeeFumos.HAKIMI_FUMO_ITEM.get()"));
        assertTrue(bridge.contains("PigmeeFumos.PIGMEE_FUMO_ITEM.get()"));
        assertTrue(bridge.contains("PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get()"));
        assertTrue(bridge.contains("PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get()"));
        assertTrue(bridge.contains("PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get()"));
        assertTrue(bridge.contains("PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get()"));
        assertTrue(bridge.contains("ItemDisplayContext.HEAD"));
        assertTrue(bridge.contains("CustomHeadLayer.translateToHead"));
    }

    private static JsonObject readJson(String relativePath) throws Exception {
        return JsonParser.parseString(Files.readString(RESOURCE_ROOT.resolve(relativePath))).getAsJsonObject();
    }

    private static int countOccurrences(String source, String needle) {
        return source.split(java.util.regex.Pattern.quote(needle), -1).length - 1;
    }
}

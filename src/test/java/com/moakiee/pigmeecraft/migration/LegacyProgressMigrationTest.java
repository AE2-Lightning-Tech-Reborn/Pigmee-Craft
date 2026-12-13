package com.moakiee.pigmeecraft.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class LegacyProgressMigrationTest {
    @Test
    void skipsFilesWithoutLegacyPigmeeProgress() {
        var input = JsonParser.parseString("""
                {"DataVersion":3955,"extra":1,"ae2lt:main/thunderstorm_generator":{},
                 "minecraft:recipes/building_blocks/stone_stairs":{},
                 "minecraft:recipes/building_blocks/cobblestone_stairs":{}}
                """);
        assertSame(input, LegacyProgressMigration.migrate(input));
    }

    @Test
    void mergesOnlyListedProgressAndPreservesMetadata() {
        var input = JsonParser.parseString("""
                {"DataVersion":3000,"extra":1,"other:main/pig_zip":{},"ae2lt:main/unknown":{},
                 "ae2lt:main/pig_zip":{"criteria":{"old":1,"shared":1},"done":true},
                 "pigmeecraft:main/pig_zip":{"criteria":{"current":2,"shared":2},"done":false}}
                """);
        var original = input.deepCopy();
        var migrated = LegacyProgressMigration.migrate(input);
        assertEquals(JsonParser.parseString("""
                {"DataVersion":3000,"extra":1,"other:main/pig_zip":{},"ae2lt:main/unknown":{},
                 "pigmeecraft:main/pig_zip":{"criteria":{"old":1,"current":2,"shared":2},"done":true}}
                """), migrated);
        assertEquals(original, input);
        assertSame(migrated, LegacyProgressMigration.migrate(migrated));
    }
}

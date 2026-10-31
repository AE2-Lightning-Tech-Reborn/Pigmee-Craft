package com.moakiee.pigmeecraft.config;

import static org.junit.jupiter.api.Assertions.*;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PigmeeConfigMigrationTest {
    @TempDir Path directory;

    @Test void copiesOnlyExtractedValuesAndPreservesUserConfig() throws Exception {
        String old = "configVersion=3\n[easterEgg]\neastereggweight=321\neastereggweights=['ae2lt:pigmee_core=40']\n[pigmeeFumo]\ngiftOnFirstJoin=false\n";
        Files.writeString(directory.resolve("ae2lt-common.toml"), old);
        PigmeeConfigMigration.migrate(directory);
        try (var migrated = CommentedFileConfig.builder(directory.resolve("pigmeecraft-common.toml")).build()) {
            migrated.load();
            assertEquals(321, (Integer) migrated.get("research.eastereggweight"));
            assertEquals(List.of("ae2lt:pigmee_core=40"), migrated.get("research.eastereggweights"));
            assertEquals(false, migrated.get("pigmeeFumo.giftOnFirstJoin"));
        }
        assertEquals(old, Files.readString(directory.resolve("ae2lt-common.toml")));
        Files.writeString(directory.resolve("pigmeecraft-common.toml"), "# user settings\n");
        PigmeeConfigMigration.migrate(directory);
        assertEquals("# user settings\n", Files.readString(directory.resolve("pigmeecraft-common.toml")));
    }
}

package com.moakiee.pigmeecraft.command;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class Ae2ltDevCommandsContractTest {
    @Test
    void forgeSourcesExcludeArchivedDevelopmentCommands() {
        assertFalse(Files.exists(Path.of(
                "src/jdb/java/com/moakiee/pigmeecraft/command/Ae2ltDevCommands.java")));
        assertFalse(Files.exists(Path.of("src/main/java/com/moakiee/pigmeecraft/command/Ae2ltDevCommands.java")));
    }
}

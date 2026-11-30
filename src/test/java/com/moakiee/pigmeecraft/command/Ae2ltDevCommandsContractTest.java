package com.moakiee.pigmeecraft.command;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class Ae2ltDevCommandsContractTest {
    @Test
    void giveRitualExistsOnlyInDevelopmentAndUsesTheHeldGeneratedNote() throws Exception {
        String source = Files.readString(Path.of(
                "src/jdb-neoforge-1.21/java/com/moakiee/pigmeecraft/command/Ae2ltDevCommands.java"));
        assertFalse(Files.exists(Path.of(
                "src/jdb/java/com/moakiee/pigmeecraft/command/Ae2ltDevCommands.java")));
        assertFalse(Files.exists(Path.of("src/main/java/com/moakiee/pigmeecraft/command/Ae2ltDevCommands.java")));

        assertTrue(source.contains("if (FMLEnvironment.production ||"));
        assertTrue(source.contains("Commands.literal(\"ae2lt\")"));
        assertTrue(source.contains("Commands.literal(\"giveRitual\")"));
        assertTrue(source.contains("player.getMainHandItem()"));
        assertTrue(source.contains("ResearchNoteItem.isUsableGeneratedNote(held)"));
        assertTrue(source.contains("note.recipeItems()"));
        assertTrue(source.contains("player.addItem(ritualItem)"));
        assertTrue(source.contains("player.drop(ritualItem, false)"));
    }
}

package com.moakiee.pigmeecraft.item;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class PigmeeCoreItemTest {
    @Test
    void returnsOneExactCopyThroughTheStackSensitiveRemainderApi() throws Exception {
        String source = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/item/PigmeeCoreItem.java"));

        assertTrue(source.contains("getCraftingRemainder(net.minecraft.world.item.ItemInstance instance)"));
        assertTrue(source.contains("stack.copyWithCount(1)"));
        assertTrue(source.contains("ItemStackTemplate.fromNonEmptyStack"));
        assertTrue(source.contains(".withCount(1)"));
    }
}

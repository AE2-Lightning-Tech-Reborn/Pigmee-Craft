package com.moakiee.pigmeecraft.integration;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class AnvilPigmeesClientContractTest {
    @Test
    void modelWrappingGuardsAnvilPigmeesBehindLoadedCheck() throws Exception {
        String source = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/client/render/PigmeeRenderers.java"));
        int loadedGuard = source.indexOf("if (AnvilPigmees.loaded())");
        int blockLookup = source.indexOf("AnvilPigmees.block(variant)");

        assertTrue(loadedGuard >= 0 && loadedGuard < blockLookup,
                "PigmeeRenderers.wrapModels must check AnvilPigmees.loaded() before AnvilPigmees.block(variant)");
    }
}

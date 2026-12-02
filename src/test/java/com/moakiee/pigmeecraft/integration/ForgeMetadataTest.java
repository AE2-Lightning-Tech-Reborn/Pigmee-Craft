package com.moakiee.pigmeecraft.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.nbt.NbtIo;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.apache.maven.artifact.versioning.VersionRange;
import org.junit.jupiter.api.Test;

class ForgeMetadataTest {
    @Test
    void productiveBeesRangeMatchesForgeVersionScheme() throws Exception {
        try (var input = getClass().getResourceAsStream("/META-INF/mods.toml")) {
            var metadata = new TomlParser().parse(new InputStreamReader(input, StandardCharsets.UTF_8));
            List<UnmodifiableConfig> dependencies = metadata.get("dependencies.pigmeecraft");
            var bees = dependencies.stream()
                    .filter(dependency -> "productivebees".equals(dependency.get("modId")))
                    .findFirst().orElseThrow();
            var range = VersionRange.createFromVersionSpec(bees.get("versionRange"));
            assertTrue(range.containsVersion(new DefaultArtifactVersion("1.20.1-12.6.0")));
            assertTrue(range.containsVersion(new DefaultArtifactVersion("1.20.1-12.6.1")));
            assertFalse(range.containsVersion(new DefaultArtifactVersion("1.20.1-12.5.0")));
            assertFalse(range.containsVersion(new DefaultArtifactVersion("1.20.1-13.0.0")));
            assertFalse(range.containsVersion(new DefaultArtifactVersion("1.21.1-12.6.0")));
        }
    }

    @Test
    void gameTestStructureUsesMinecraft1201DataVersion() throws Exception {
        var structure = Path.of("src/jdb/resources/data/pigmeecraft/structures/pigmee_station_empty.nbt");
        try (var input = Files.newInputStream(structure)) {
            assertEquals(3465, NbtIo.readCompressed(input).getInt("DataVersion"));
        }
    }
}

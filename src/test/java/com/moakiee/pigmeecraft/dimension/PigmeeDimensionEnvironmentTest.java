package com.moakiee.pigmeecraft.dimension;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class PigmeeDimensionEnvironmentTest {
    @Test
    void dimensionTypeResourceMatchesFixedBrightNoonAndSkylight() throws Exception {
        try (var stream = PigmeeDimensionEnvironmentTest.class.getResourceAsStream("/data/pigmeecraft/dimension_type/pigmee.json")) {
            assertNotNull(stream, "pigmee dimension_type resource must exist");
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(json.get("has_skylight").getAsBoolean());
            assertTrue(json.get("has_fixed_time").getAsBoolean());
            var attributes = json.getAsJsonObject("attributes");
            assertEquals(15.0F, attributes.get("minecraft:gameplay/sky_light_level").getAsFloat());
            assertEquals(6000L, PigmeeDimensions.FIXED_TIME);
        }
    }

    @Test
    void daytimeMixinIsRegisteredInMixinConfig() throws Exception {
        try (var stream = PigmeeDimensionEnvironmentTest.class.getResourceAsStream("/pigmeecraft.mixins.json")) {
            assertNotNull(stream, "pigmeecraft.mixins.json must exist");
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            var mixins = json.getAsJsonArray("mixins").asList().stream().map(e -> e.getAsString()).toList();
            assertTrue(mixins.contains("PigmeeDimensionDaytimeMixin"));
        }
    }
}

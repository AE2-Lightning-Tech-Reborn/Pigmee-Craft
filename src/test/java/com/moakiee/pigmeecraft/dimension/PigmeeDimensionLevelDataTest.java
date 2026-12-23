package com.moakiee.pigmeecraft.dimension;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import net.minecraft.world.level.storage.ServerLevelData;
import org.junit.jupiter.api.Test;

class PigmeeDimensionLevelDataTest {
    @Test
    void forcesClearNoonWhileDelegatingGameTime() {
        var wrapped = (ServerLevelData) Proxy.newProxyInstance(
                ServerLevelData.class.getClassLoader(),
                new Class<?>[] {ServerLevelData.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getGameTime" -> 98765L;
                    case "getDayTime" -> 18000L;
                    case "isRaining", "isThundering" -> true;
                    case "getRainTime", "getThunderTime", "getClearWeatherTime" -> 4200;
                    default -> throw new UnsupportedOperationException(method.getName());
                });

        var data = new PigmeeDimensionLevelData(null, wrapped);

        assertEquals(98765L, data.getGameTime());
        assertEquals(PigmeeDimensions.FIXED_TIME, data.getDayTime());
        assertFalse(data.isRaining());
        assertFalse(data.isThundering());
        assertEquals(0, data.getClearWeatherTime());
        assertEquals(0, data.getRainTime());
        assertEquals(0, data.getThunderTime());
    }

    @Test
    void dimensionTypeResourceMatchesFixedNoonAndSkylight() throws Exception {
        try (var stream = PigmeeDimensionLevelDataTest.class.getResourceAsStream("/data/pigmeecraft/dimension_type/pigmee.json")) {
            assertNotNull(stream, "pigmee dimension_type resource must exist");
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(json.get("has_skylight").getAsBoolean());
            assertEquals(PigmeeDimensions.FIXED_TIME, json.get("fixed_time").getAsLong());
        }
    }
}

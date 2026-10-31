package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class RunningWheelAbsentGameTests {
    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void createRemainsOptional(GameTestHelper h) {
        h.assertTrue(!PigmeeCompat.hasCreate(), "This test must run without Create");
        var id = PigmeeCraft.id("pigmee_running_wheel");
        h.assertTrue(!BuiltInRegistries.BLOCK.containsKey(id) && !BuiltInRegistries.ITEM.containsKey(id)
                && !BuiltInRegistries.BLOCK_ENTITY_TYPE.containsKey(id), "No Create registrations without Create");
        h.assertTrue(h.getLevel().getRecipeManager().byKey(id).isEmpty(), "No unresolved optional recipe");
        var pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, PigmeeFumos.PIGMEE_FUMO.get());
        h.assertTrue(h.getBlockEntity(pos) != null, "Ordinary Pigmee still works");
        h.succeed();
    }
}

package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigBeeAbsentGameTests {
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void standaloneStillLoadsWithoutProductiveBees(GameTestHelper h) {
        h.assertTrue(!ModList.get().isLoaded("productivebees"), "fixture must exclude PB");
        h.assertTrue(h.getLevel().getRecipeManager().byKey(PigmeeCraft.id("bee_conversion/pig_bee")).isEmpty(), "conversion must be conditionally excluded");
        h.assertTrue(h.getLevel().getRecipeManager().byKey(PigmeeCraft.id("bee_produce/pig_bee")).isEmpty(), "produce must be conditionally excluded");
        h.assertTrue(h.getLevel().getRecipeManager().byKey(PigmeeCraft.id("centrifuge/honeycomb_pig_bee")).isEmpty(), "centrifuge must be conditionally excluded");
        h.assertTrue(!PigmeeFumos.PIGMEE_FUMO_ITEM.toStack().isEmpty(), "ordinary Pigmee remains available");
        h.succeed();
    }
}

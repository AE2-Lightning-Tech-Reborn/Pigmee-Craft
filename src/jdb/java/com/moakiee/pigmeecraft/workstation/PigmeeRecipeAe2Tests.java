package com.moakiee.pigmeecraft.workstation;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_recipe_ae2")
@PrefixGameTestTemplate(false)
public final class PigmeeRecipeAe2Tests {
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void dataPackReloadInvalidatesOldPlanAndFreshOrderProducesItems(GameTestHelper h) { PigmeeAe2CommandTests.runRecipeReloadCrafting(h); }
}

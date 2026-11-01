package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class AdvancedPigmeeCellAbsentGameTests {
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void absentAe2RegistersNeitherCellNorRecipe(GameTestHelper h) {
        var id = PigmeeCraft.id("advanced_pigmee_storage_cell");
        h.assertTrue(!BuiltInRegistries.ITEM.containsKey(id), "AE2-absent cell must not register");
        h.assertTrue(h.getLevel().getRecipeManager().byKey(id).isEmpty(), "AE2-absent recipe must not load");
        h.succeed();
    }
}

package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;

public final class AdvancedPigmeeCellAbsentGameTests {
    public static void absentAe2RegistersNeitherCellNorRecipe(GameTestHelper h) {
        var id = PigmeeCraft.id("advanced_pigmee_storage_cell");
        h.assertTrue(!BuiltInRegistries.ITEM.containsKey(id), "AE2-absent cell must not register");
        h.assertTrue(h.getLevel().recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, id)).isEmpty(), "AE2-absent recipe must not load");
        h.succeed();
    }
}

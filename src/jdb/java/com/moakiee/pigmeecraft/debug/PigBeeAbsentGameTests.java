package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;

public final class PigBeeAbsentGameTests {
    public static void standaloneStillLoadsWithoutProductiveBees(GameTestHelper h) {
        h.assertTrue(!ModList.get().isLoaded("productivebees"), "fixture must exclude PB");
        h.assertTrue(h.getLevel().recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id("bee_conversion/pig_bee"))).isEmpty(), "conversion must be conditionally excluded");
        h.assertTrue(h.getLevel().recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id("bee_produce/pig_bee"))).isEmpty(), "produce must be conditionally excluded");
        h.assertTrue(h.getLevel().recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id("centrifuge/honeycomb_pig_bee"))).isEmpty(), "centrifuge must be conditionally excluded");
        h.assertTrue(!PigmeeFumos.PIGMEE_FUMO_ITEM.toStack().isEmpty(), "ordinary Pigmee remains available");
        h.succeed();
    }
}

package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.migration.LegacyPigmeeIds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PigmeeCraft.MODID)
@PrefixGameTestTemplate(false)
public final class PigmeeMigrationGameTests {
    @GameTest(template = "pigmee_station_empty")
    public static void legacyRegistryAdvancementAndRecipeIdsResolve(GameTestHelper helper) {
        var level = helper.getLevel();
        var legacyItemId = new ResourceLocation("ae2lt", "pigmee_fumo");
        var migratedItemId = LegacyPigmeeIds.registryId(legacyItemId);
        helper.assertTrue(migratedItemId.equals(PigmeeCraft.id("pigmee_fumo")),
                "legacy registry id maps to Pigmee Craft");

        var legacyAdvancementId = new ResourceLocation("ae2lt", "main/pig_zip");
        var migratedAdvancementId = LegacyPigmeeIds.advancementId(legacyAdvancementId);
        helper.assertTrue(level.getServer().getAdvancements().getAdvancement(migratedAdvancementId) != null,
                "legacy advancement id resolves to the current advancement");

        var currentRecipe = level.getRecipeManager().byKey(PigmeeCraft.id("pigmee_fumo"));
        var legacyRecipe = level.getRecipeManager().byKey(new ResourceLocation("ae2lt", "pigmee_fumo"));
        helper.assertTrue(currentRecipe.isPresent() && legacyRecipe.equals(currentRecipe),
                "legacy recipe id resolves to the current recipe");

        var unrelatedId = new ResourceLocation("ae2lt", "pigmee_running_wheel");
        helper.assertTrue(LegacyPigmeeIds.registryId(unrelatedId).equals(unrelatedId),
                "unlisted registry ids remain unchanged");
        helper.succeed();
    }
}

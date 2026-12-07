package com.moakiee.pigmeecraft.blockentity;

import com.moakiee.ae2lt.api.machine.CrystalCatalyzerSettings;
import com.moakiee.ae2lt.blockentity.CrystalCatalyzerBlockEntity;
import com.moakiee.ae2lt.machine.crystalcatalyzer.recipe.CrystalCatalyzerLockedRecipe;
import com.moakiee.pigmeecraft.integration.ae2.Ae2BlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

public final class PigmeeCrystalCatalyzerBlockEntity extends CrystalCatalyzerBlockEntity {
    private static final String TAG_BASE_YIELD = "PigmeeBaseYield";
    private static final CrystalCatalyzerSettings SETTINGS =
            new CrystalCatalyzerSettings(true, true, 64, 64, 64, 5 * 20, true, false, false);

    public PigmeeCrystalCatalyzerBlockEntity(BlockPos pos, BlockState state) {
        super(Ae2BlockEntities.PIGMEE_CRYSTAL_CATALYZER.get(), pos, state);
    }

    @Override
    public CrystalCatalyzerSettings getCatalyzerSettings() {
        return SETTINGS;
    }

    @Override
    public void saveAdditional(CompoundTag data) {
        super.saveAdditional(data);
        data.putBoolean(TAG_BASE_YIELD, true);
    }

    @Override
    protected CrystalCatalyzerLockedRecipe migrateLockedRecipe(CrystalCatalyzerLockedRecipe recipe, CompoundTag data) {
        var id = recipe.recipeId();
        String legacyPrefix = "crystal_catalyzer/pigmee_";
        boolean legacyId = id.getNamespace().equals("ae2lt") && id.getPath().startsWith(legacyPrefix);
        if (legacyId) {
            id = new ResourceLocation("ae2lt", "crystal_catalyzer/" + id.getPath().substring(legacyPrefix.length()));
        }
        if (legacyId || !data.getBoolean(TAG_BASE_YIELD)) {
            return new CrystalCatalyzerLockedRecipe(id, recipe.output().copyWithCount(1), recipe.energyPerCycle(),
                    1, recipe.lightningCost(), recipe.lightningTier(), recipe.fluidInput());
        }
        return recipe;
    }
}

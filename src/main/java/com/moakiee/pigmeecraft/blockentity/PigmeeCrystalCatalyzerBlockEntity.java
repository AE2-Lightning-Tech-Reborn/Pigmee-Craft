package com.moakiee.pigmeecraft.blockentity;

import com.moakiee.pigmeecraft.integration.ae2.Ae2BlockEntities;
import com.moakiee.ae2lt.api.machine.CrystalCatalyzerSettings;
import com.moakiee.ae2lt.blockentity.CrystalCatalyzerBlockEntity;
import com.moakiee.ae2lt.machine.crystalcatalyzer.recipe.CrystalCatalyzerLockedRecipe;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

public final class PigmeeCrystalCatalyzerBlockEntity extends CrystalCatalyzerBlockEntity {
    public static final int PROCESS_TICKS = 5 * 20;
    public static final int CATALYST_SLOT_LIMIT = 64;
    public static final int OUTPUT_SLOT_LIMIT = 64;
    private static final String TAG_PIGMEE_BASE_YIELD = "PigmeeBaseYield";
    private static final CrystalCatalyzerSettings SETTINGS =
            new CrystalCatalyzerSettings(
                    true,
                    true,
                    CATALYST_SLOT_LIMIT,
                    CATALYST_SLOT_LIMIT,
                    OUTPUT_SLOT_LIMIT,
                    PROCESS_TICKS,
                    true,
                    false,
                    false);

    public PigmeeCrystalCatalyzerBlockEntity(BlockPos pos, BlockState state) {
        super(Ae2BlockEntities.PIGMEE_CRYSTAL_CATALYZER.get(), pos, state);
    }

    @Override
    public CrystalCatalyzerSettings getCatalyzerSettings() {
        return SETTINGS;
    }

    @Override
    public void saveAdditional(CompoundTag data, HolderLookup.Provider registries) {
        super.saveAdditional(data, registries);
        data.putBoolean(TAG_PIGMEE_BASE_YIELD, true);
    }

    @Override
    protected CrystalCatalyzerLockedRecipe migrateLockedRecipe(
            CrystalCatalyzerLockedRecipe lockedRecipe, CompoundTag data) {

        // Earlier versions duplicated recipes under pigmee_* IDs. Keep an in-flight cycle
        // and its progress while resolving the retired fixed yield against the shared recipe.
        var id = lockedRecipe.recipeId();
        var oldPrefix = "crystal_catalyzer/pigmee_";
        if (id.getNamespace().equals("ae2lt") && id.getPath().startsWith(oldPrefix)) {
            var sharedId =
                    ResourceLocation.fromNamespaceAndPath(
                            "ae2lt",
                            "crystal_catalyzer/" + id.getPath().substring(oldPrefix.length()));
            // The retired pigmee_* recipes produced 16; retain their migration to one.
            lockedRecipe =
                    new CrystalCatalyzerLockedRecipe(
                            sharedId,
                            lockedRecipe.output().copyWithCount(1),
                            lockedRecipe.energyPerCycle(),
                            1,
                            lockedRecipe.lightningCost(),
                            lockedRecipe.lightningTier(),
                            lockedRecipe.fluidInput());
        }
        if (!data.getBoolean(TAG_PIGMEE_BASE_YIELD)) {
            // Already-migrated saves may have a shared ID but still store the old 16-item
            // template; previous versions always clamped it to one at completion.
            lockedRecipe =
                    new CrystalCatalyzerLockedRecipe(
                            lockedRecipe.recipeId(),
                            lockedRecipe.output().copyWithCount(1),
                            lockedRecipe.energyPerCycle(),
                            1,
                            lockedRecipe.lightningCost(),
                            lockedRecipe.lightningTier(),
                            lockedRecipe.fluidInput());
        }

        return lockedRecipe;
    }
}

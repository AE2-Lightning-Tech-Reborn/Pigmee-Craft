package com.moakiee.pigmeecraft.integration.lt;

import com.moakiee.ae2lt.item.FixedInfiniteCellItem;
import com.moakiee.ae2lt.registry.ModBlocks;
import com.moakiee.ae2lt.registry.ModItems;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

public final class PigmeeConversionLogic {
    private PigmeeConversionLogic() {
    }

    public static boolean canConvert(ItemStack target) {
        return identify(target) != null;
    }

    public static ItemStack createResult(ItemStack target) {
        Conversion conversion = identify(target);
        if (conversion == null) {
            return ItemStack.EMPTY;
        }

        return switch (conversion) {
            case HIGH_VOLTAGE -> FixedInfiniteCellItem.createDisplayedResultStack(
                    FixedInfiniteCellItem.CellOutcome.HIGH_VOLTAGE);
            case EXTREME_HIGH_VOLTAGE -> FixedInfiniteCellItem.createDisplayedResultStack(
                    FixedInfiniteCellItem.CellOutcome.EXTREME_HIGH_VOLTAGE);
            case LIGHTNING_COLLAPSE_MATRIX -> FixedInfiniteCellItem.createDisplayedResultStack(
                    FixedInfiniteCellItem.CellOutcome.LIGHTNING_COLLAPSE_MATRIX);
            case INFINITE_STORAGE -> new ItemStack(ModItems.INFINITE_STORAGE_CELL.get());
            case BIG_MENTALMATH -> new ItemStack(Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get());
            case MULTIDIMENSIONAL_SUPERCOMPUTER ->
                    new ItemStack(ModBlocks.MULTIDIMENSIONAL_SUPERCOMPUTING_UNIT.get().asItem());
            case MULTIDIMENSIONAL_MATRIX ->
                    new ItemStack(ModBlocks.MATTER_WARPING_MATRIX_MULTIDIMENSIONAL_MAIN_CORE.get().asItem());
            case MULTIDIMENSIONAL_EXECUTION ->
                    new ItemStack(ModItems.RAILGUN_MODULE_MULTIDIMENSIONAL_EXECUTION.get());
            case MULTIDIMENSIONAL_PROTECTION ->
                    new ItemStack(ModItems.CELESTWEAVE_SUBMODULE_MULTIDIMENSIONAL_PROTECTION.get());
        };
    }

    @Nullable
    private static Conversion identify(ItemStack target) {
        if (Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT != null && target.is(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get().asItem())) {
            return Conversion.BIG_MENTALMATH;
        }
        if (target.is(Items.LIGHTNING_ROD)) {
            return Conversion.HIGH_VOLTAGE;
        }
        if (target.is(ModItems.THUNDERSTORM_CONDENSATE.get())) {
            return Conversion.EXTREME_HIGH_VOLTAGE;
        }
        if (target.is(ModItems.LIGHTNING_COLLAPSE_MATRIX.get())) {
            return Conversion.LIGHTNING_COLLAPSE_MATRIX;
        }
        if (target.is(ModItems.BULK_LIGHTNING_CELL_COMPONENT.get())) {
            return Conversion.INFINITE_STORAGE;
        }
        if (target.is(ModBlocks.OVERLOAD_SUPERCOMPUTING_UNIT.get().asItem())) {
            return Conversion.MULTIDIMENSIONAL_SUPERCOMPUTER;
        }
        if (target.is(ModBlocks.MATTER_WARPING_MATRIX_OVERLOAD_MAIN_CORE.get().asItem())) {
            return Conversion.MULTIDIMENSIONAL_MATRIX;
        }
        if (target.is(ModItems.RAILGUN_MODULE_OVERLOAD_EXECUTION.get())) {
            return Conversion.MULTIDIMENSIONAL_EXECUTION;
        }
        if (target.is(ModItems.CELESTWEAVE_SUBMODULE_OVERLOAD_PROTECTION.get())) {
            return Conversion.MULTIDIMENSIONAL_PROTECTION;
        }
        return null;
    }

    private enum Conversion {
        HIGH_VOLTAGE,
        EXTREME_HIGH_VOLTAGE,
        LIGHTNING_COLLAPSE_MATRIX,
        INFINITE_STORAGE,
        BIG_MENTALMATH,
        MULTIDIMENSIONAL_SUPERCOMPUTER,
        MULTIDIMENSIONAL_MATRIX,
        MULTIDIMENSIONAL_EXECUTION,
        MULTIDIMENSIONAL_PROTECTION
    }
}

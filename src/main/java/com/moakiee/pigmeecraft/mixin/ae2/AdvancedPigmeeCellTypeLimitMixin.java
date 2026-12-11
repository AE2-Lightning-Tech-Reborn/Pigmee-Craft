package com.moakiee.pigmeecraft.mixin.ae2;

import appeng.api.storage.cells.IBasicCellItem;
import appeng.me.cells.BasicCellInventory;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moakiee.pigmeecraft.item.AdvancedPigmeeStorageCellItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keep AE2's inventory, filtering, upgrades and byte accounting; lift only this cell's type ceiling. */
@Mixin(value = BasicCellInventory.class, remap = false)
public abstract class AdvancedPigmeeCellTypeLimitMixin {
    @ModifyExpressionValue(
            method = "<init>(Lappeng/api/storage/cells/IBasicCellItem;Lnet/minecraft/world/item/ItemStack;Lappeng/api/storage/cells/ISaveProvider;)V",
            at = @At(value = "CONSTANT", args = "intValue=63"), require = 2, allow = 2)
    private int pigmeecraft$advancedTypeLimit(int original, IBasicCellItem cellType) {
        return cellType instanceof AdvancedPigmeeStorageCellItem
                ? Math.max(original, AdvancedPigmeeStorageCellItem.TOTAL_TYPES)
                : original;
    }
}

package com.moakiee.pigmeecraft.mixin.ae2;

import appeng.api.storage.cells.IBasicCellItem;
import appeng.api.storage.cells.ISaveProvider;
import appeng.me.cells.BasicCellInventory;
import com.moakiee.pigmeecraft.item.AdvancedPigmeeStorageCellItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Keep AE2's inventory, filtering, upgrades and byte accounting; lift only this cell's type ceiling. */
@Mixin(value = BasicCellInventory.class, remap = false)
public abstract class AdvancedPigmeeCellTypeLimitMixin {
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 63), require = 2, allow = 2)
    private int pigmeecraft$advancedTypeLimit(int original, IBasicCellItem cellType,
            ItemStack stack, ISaveProvider saveProvider) {
        return cellType instanceof AdvancedPigmeeStorageCellItem ? AdvancedPigmeeStorageCellItem.TOTAL_TYPES : original;
    }
}

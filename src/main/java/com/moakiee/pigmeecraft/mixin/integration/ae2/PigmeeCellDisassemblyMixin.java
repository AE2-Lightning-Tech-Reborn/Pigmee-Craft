package com.moakiee.pigmeecraft.mixin.integration.ae2;

import appeng.items.storage.BasicStorageCell;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Items;
import com.moakiee.pigmeecraft.item.AdvancedPigmeeStorageCellItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BasicStorageCell.class, remap = false)
public abstract class PigmeeCellDisassemblyMixin {
    @Inject(method = "disassembleDrive", at = @At("RETURN"))
    private void pigmeecraft$returnAdvancedCellComponent(ItemStack stack, Level level, Player player,
            CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && stack.getItem() instanceof AdvancedPigmeeStorageCellItem) {
            player.getInventory().placeItemBackInInventory(new ItemStack(Ae2Items.PIGMEE_STORAGE_COMPONENT.get()));
        }
    }
}

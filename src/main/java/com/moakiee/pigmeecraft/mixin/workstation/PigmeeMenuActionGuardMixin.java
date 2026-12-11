package com.moakiee.pigmeecraft.mixin.workstation;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.moakiee.pigmeecraft.workstation.PigmeeServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Inventory event and item overrides can revoke control before vanilla transfers items. */
@Mixin(AbstractContainerMenu.class)
public abstract class PigmeeMenuActionGuardMixin {
    @ModifyReturnValue(method = "tryItemClickBehaviourOverride", at = @At("RETURN"))
    private boolean pigmeecraft$guardInventoryHook(boolean overridden, Player player, ClickAction action, Slot slot,
            ItemStack slotStack, ItemStack carried) {
        return overridden || (player instanceof PigmeeServerPlayer actor && !actor.nativeActionCurrent());
    }
}

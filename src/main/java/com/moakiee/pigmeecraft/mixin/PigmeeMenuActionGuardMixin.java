package com.moakiee.pigmeecraft.mixin;

import com.moakiee.pigmeecraft.workstation.PigmeeServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.ClickAction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Inventory event and item overrides can revoke control before vanilla transfers items. */
@Mixin(AbstractContainerMenu.class)
public abstract class PigmeeMenuActionGuardMixin {
    @Inject(method = "tryItemClickBehaviourOverride", at = @At("RETURN"), cancellable = true)
    private void pigmeecraft$guardInventoryHook(Player player, ClickAction action, Slot slot,
            ItemStack slotStack, ItemStack carried, CallbackInfoReturnable<Boolean> result) {
        if (player instanceof PigmeeServerPlayer actor && !actor.nativeActionCurrent()) result.setReturnValue(true);
    }
}

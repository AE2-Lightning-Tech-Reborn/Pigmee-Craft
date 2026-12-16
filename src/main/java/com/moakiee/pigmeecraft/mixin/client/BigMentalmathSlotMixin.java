package com.moakiee.pigmeecraft.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moakiee.pigmeecraft.client.machine.BigMentalmathScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Render the loop output while retaining the paid pattern in the menu slot. */
@Mixin(AbstractContainerScreen.class)
public abstract class BigMentalmathSlotMixin {
    @ModifyExpressionValue(method = "renderSlot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/Slot;getItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack pigmeecraft$displayLoopOutput(ItemStack stack, GuiGraphics graphics, Slot slot) {
        return (Object) this instanceof BigMentalmathScreen ? BigMentalmathScreen.displayStack(slot, stack) : stack;
    }
}

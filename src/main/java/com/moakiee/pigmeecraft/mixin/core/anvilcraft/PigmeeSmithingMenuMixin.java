package com.moakiee.pigmeecraft.mixin.core.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmithingRecipe;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SmithingMenu.class)
abstract class PigmeeSmithingMenuMixin {
    @Shadow @Nullable private RecipeHolder<SmithingRecipe> selectedRecipe;

    @WrapOperation(method = "onTake", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/SmithingMenu;shrinkStackInSlot(I)V"))
    private void pigmeecraft$usePigmeeTemplate(SmithingMenu menu, int slot, Operation<Void> original,
            Player player, ItemStack result) {
        if (slot != SmithingMenu.TEMPLATE_SLOT
                || PigmeeSmithing.consumesTemplate(player, menu.getSlot(slot).getItem(), selectedRecipe)) {
            original.call(menu, slot);
        }
    }
}

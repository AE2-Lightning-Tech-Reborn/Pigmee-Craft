package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import dev.dubhe.anvilcraft.inventory.RoyalSmithingMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmithingRecipe;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = RoyalSmithingMenu.class, remap = false)
abstract class AnvilRoyalMenuMixin {
    @Shadow @Nullable private RecipeHolder<SmithingRecipe> selectedRecipe;

    @WrapMethod(method = "onTake")
    private void pigmeecraft$usePigmeeTemplate(Player player, ItemStack result, Operation<Void> original) {
        Slot slot = ((RoyalSmithingMenu) (Object) this).getSlot(0);
        ItemStack template = slot.getItem();
        boolean consume = PigmeeStackData.is(template, Variant.TRANSCENDENT)
                && PigmeeSmithing.consumesTemplate(player, template, selectedRecipe);
        original.call(player, result);
        if (consume && slot.getItem() == template) slot.set(ItemStack.EMPTY);
    }
}

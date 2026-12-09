package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SmithingRecipe;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = {"dev.dubhe.anvilcraft.inventory.RoyalSmithingMenu",
        "dev.dubhe.anvilcraft.inventory.EmberSmithingMenu"}, remap = false)
abstract class AnvilSmithingMenuMixin {
    @Shadow(remap = false) @Nullable private SmithingRecipe selectedRecipe;

    // These overrides use Mojang names in development and SRG names in the published Forge jar.
    @WrapMethod(method = {"onTake", "m_142365_"}, remap = false)
    private void pigmeecraft$usePigmeeTemplate(Player player, ItemStack result, Operation<Void> original) {
        Slot slot = ((AbstractContainerMenu) (Object) this).getSlot(SmithingMenu.TEMPLATE_SLOT);
        ItemStack template = slot.getItem();
        boolean consume = PigmeeStackData.is(template, Variant.TRANSCENDENT)
                && PigmeeSmithing.consumesTemplate(player, template, selectedRecipe);
        original.call(player, result);
        if (consume && slot.getItem() == template) slot.set(ItemStack.EMPTY);
    }
}

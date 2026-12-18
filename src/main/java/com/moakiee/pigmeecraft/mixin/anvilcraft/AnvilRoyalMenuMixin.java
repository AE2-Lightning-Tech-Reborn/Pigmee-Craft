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
import net.minecraft.world.inventory.ResultContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

@Mixin(value = RoyalSmithingMenu.class, remap = false)
abstract class AnvilRoyalMenuMixin {
    @ModifyArg(method = "createInputSlotDefinitions", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/ItemCombinerMenuSlotDefinition$Builder;withSlot(IIILjava/util/function/Predicate;)Lnet/minecraft/world/inventory/ItemCombinerMenuSlotDefinition$Builder;", ordinal = 0), index = 3)
    private static java.util.function.Predicate<ItemStack> pigmeecraft$allowPigmeeTemplate(java.util.function.Predicate<ItemStack> original) {
        return stack -> original.test(stack) || PigmeeSmithing.matchesUpgradeTemplate(stack, original)
                || original.test(PigmeeSmithing.boundTemplate(stack));
    }

    @ModifyReturnValue(method = "isUsableTemplate", at = @At("RETURN"))
    private boolean pigmeecraft$usablePigmeeTemplate(boolean original, ItemStack stack) {
        return original || stack.getItem() instanceof com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeItem;
    }

    @WrapMethod(method = "onTake")
    private void pigmeecraft$usePigmeeTemplate(Player player, ItemStack result, Operation<Void> original) {
        var menu = (RoyalSmithingMenu) (Object) this;
        Slot slot = menu.getSlot(0);
        ItemStack template = slot.getItem();
        boolean consume = PigmeeStackData.is(template, Variant.TRANSCENDENT)
                && PigmeeSmithing.consumesTemplate(player, template,
                        ((ResultContainer) menu.getSlot(3).container).getRecipeUsed());
        original.call(player, result);
        if (consume && slot.getItem() == template) slot.set(ItemStack.EMPTY);
    }
}

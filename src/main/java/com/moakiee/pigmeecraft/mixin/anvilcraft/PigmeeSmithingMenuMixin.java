package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.ResultContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SmithingMenu.class)
abstract class PigmeeSmithingMenuMixin {
    @ModifyArg(method = "createInputSlotDefinitions", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/ItemCombinerMenuSlotDefinition$Builder;withSlot(IIILjava/util/function/Predicate;)Lnet/minecraft/world/inventory/ItemCombinerMenuSlotDefinition$Builder;", ordinal = 0), index = 3)
    private static java.util.function.Predicate<ItemStack> pigmeecraft$allowPigmeeTemplate(java.util.function.Predicate<ItemStack> original) {
        return stack -> original.test(stack) || PigmeeSmithing.matchesUpgradeTemplate(stack, original)
                || original.test(PigmeeSmithing.boundTemplate(stack));
    }

    @WrapOperation(method = "canMoveIntoInputSlots", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/RecipePropertySet;test(Lnet/minecraft/world/item/ItemStack;)Z", ordinal = 0))
    private boolean pigmeecraft$movePigmeeTemplate(net.minecraft.world.item.crafting.RecipePropertySet set, ItemStack stack, Operation<Boolean> original) {
        return original.call(set, stack) || PigmeeSmithing.matchesUpgradeTemplate(stack, set::test)
                || set.test(PigmeeSmithing.boundTemplate(stack));
    }

    @Unique private boolean pigmeecraft$consumesTemplate;

    @Inject(method = "onTake", at = @At("HEAD"))
    private void pigmeecraft$captureTemplateConsumption(Player player, ItemStack result, CallbackInfo ci) {
        var menu = (SmithingMenu) (Object) this;
        var container = (ResultContainer) menu.getSlot(SmithingMenu.RESULT_SLOT).container;
        pigmeecraft$consumesTemplate = PigmeeSmithing.consumesTemplate(player,
                menu.getSlot(SmithingMenu.TEMPLATE_SLOT).getItem(), container.getRecipeUsed());
    }

    @WrapOperation(method = "onTake", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/SmithingMenu;shrinkStackInSlot(I)V"))
    private void pigmeecraft$usePigmeeTemplate(SmithingMenu menu, int slot, Operation<Void> original,
            Player player, ItemStack result) {
        if (slot != SmithingMenu.TEMPLATE_SLOT
                || pigmeecraft$consumesTemplate) {
            original.call(menu, slot);
        }
    }
}

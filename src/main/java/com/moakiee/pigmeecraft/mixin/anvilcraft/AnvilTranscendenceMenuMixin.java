package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeItem;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import dev.dubhe.anvilcraft.inventory.TranscendenceSmithingMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmithingRecipe;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TranscendenceSmithingMenu.class, remap = false)
abstract class AnvilTranscendenceMenuMixin {
    @Shadow @Nullable private RecipeHolder<SmithingRecipe> selectedRoyalRecipe;

    @WrapOperation(method = "lambda$recipeTemplate$0", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/Ingredient;testOptionalIngredient(Ljava/util/Optional;Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean pigmeecraft$recognizeRoyalTemplate(java.util.Optional<net.minecraft.world.item.crafting.Ingredient> ingredient, ItemStack stack, Operation<Boolean> original) {
        return original.call(ingredient, PigmeeSmithing.boundTemplate(stack))
                || ingredient.isPresent() && PigmeeSmithing.matchesUpgradeTemplate(stack, ingredient.get()::test);
    }

    @Inject(method = "canAddTemplate", at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$requirePhysicalPigmee(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack.getItem() instanceof AnvilPigmeeItem) cir.setReturnValue(false);
    }

    @WrapOperation(method = {"getMode", "getEmberInputSize", "createFrostResult"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;"))
    private Item pigmeecraft$activeTemplateType(ItemStack stack, Operation<Item> original) {
        return original.call(PigmeeSmithing.boundTemplate(stack));
    }

    @WrapMethod(method = "takeRoyalFrostResult")
    private void pigmeecraft$usePigmeeTemplate(Player player, ItemStack result, Operation<Void> original) {
        Slot slot = ((TranscendenceSmithingMenu) (Object) this).getSlot(TranscendenceSmithingMenu.TEMPLATE_SLOT);
        ItemStack template = slot.getItem();
        boolean consume = PigmeeStackData.is(template, Variant.TRANSCENDENT)
                && PigmeeSmithing.consumesTemplate(player, template, selectedRoyalRecipe);
        original.call(player, result);
        if (consume && slot.getItem() == template) slot.set(ItemStack.EMPTY);
    }
}

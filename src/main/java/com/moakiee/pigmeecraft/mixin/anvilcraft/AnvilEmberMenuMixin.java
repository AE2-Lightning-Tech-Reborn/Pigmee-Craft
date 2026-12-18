package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import dev.dubhe.anvilcraft.inventory.AdjacentSmithingMenu;
import dev.dubhe.anvilcraft.inventory.EmberSmithingMenu;
import dev.dubhe.anvilcraft.recipe.multiple.BaseMultipleToOneSmithingRecipe;
import java.util.List;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EmberSmithingMenu.class, remap = false)
abstract class AnvilEmberMenuMixin extends AdjacentSmithingMenu {
    @Shadow @Final private List<RecipeHolder<BaseMultipleToOneSmithingRecipe>> recipes;
    @Shadow public abstract int getInputSize();

    protected AnvilEmberMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
        super(type, id, inventory, access, slots);
    }

    @WrapOperation(method = {"getInputSize", "canCreateResult"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;"))
    private Item pigmeecraft$activeTemplateType(ItemStack stack, Operation<Item> original) {
        return original.call(PigmeeSmithing.multipleTemplate(stack));
    }

    @ModifyReturnValue(method = "mayPlaceInput", at = @At("RETURN"))
    private boolean pigmeecraft$activeTemplateSlots(boolean original, int slot, ItemStack stack) {
        if (slot < 4 || slot > 9 || !PigmeeStackData.is(this.inputSlots.getItem(0), Variant.TRANSCENDENT)) return original;
        int input = slot - 2;
        return input < this.getInputSize() && this.hasMaterialForPlacement()
                && this.recipes.stream().anyMatch(recipe -> recipe.value().isInputIngredient(input, stack));
    }
}

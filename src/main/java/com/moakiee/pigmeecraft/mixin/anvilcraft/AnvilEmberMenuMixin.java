package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import dev.dubhe.anvilcraft.inventory.AdjacentSmithingMenu;
import dev.dubhe.anvilcraft.inventory.EmberSmithingMenu;
import dev.dubhe.anvilcraft.recipe.multiple.BaseMultipleToOneSmithingRecipe;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition.Builder;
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

    protected AnvilEmberMenuMixin(MenuType<?> type, int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(type, containerId, inventory, access);
    }

    @WrapOperation(method = {"getInputSize", "canCreateResult"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;"))
    private Item pigmeecraft$activeTemplateType(ItemStack stack, Operation<Item> original) {
        return original.call(PigmeeSmithing.multipleTemplate(stack));
    }

    @WrapOperation(method = "createInputSlotDefinitions", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/ItemCombinerMenuSlotDefinition$Builder;withSlot(IIILjava/util/function/Predicate;)Lnet/minecraft/world/inventory/ItemCombinerMenuSlotDefinition$Builder;"))
    private Builder pigmeecraft$activeTemplateSlots(Builder builder, int slot, int x, int y,
            Predicate<ItemStack> mayPlace, Operation<Builder> original) {
        if (slot < 4 || slot > 9) return original.call(builder, slot, x, y, mayPlace);

        int input = slot - 2;
        Predicate<ItemStack> withPigmee = stack -> {
            if (!PigmeeStackData.is(this.inputSlots.getItem(0), Variant.TRANSCENDENT)) {
                return mayPlace.test(stack);
            }
            return input < this.getInputSize() && this.hasMaterialForPlacement()
                    && this.recipes.stream().anyMatch(recipe -> recipe.value().isInputIngredient(input, stack));
        };
        return original.call(builder, slot, x, y, withPigmee);
    }
}

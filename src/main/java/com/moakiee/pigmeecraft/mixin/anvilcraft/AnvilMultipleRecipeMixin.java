package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import dev.dubhe.anvilcraft.recipe.multiple.BaseMultipleToOneSmithingRecipe;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = BaseMultipleToOneSmithingRecipe.class, remap = false)
abstract class AnvilMultipleRecipeMixin {
    @ModifyVariable(method = "isTemplateIngredient", at = @At("HEAD"), argsOnly = true)
    private ItemStack pigmeecraft$matchMultipleTemplate(ItemStack template) {
        return PigmeeSmithing.multipleTemplate(template);
    }
}

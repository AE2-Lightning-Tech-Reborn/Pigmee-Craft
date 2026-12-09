package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import dev.dubhe.anvilcraft.recipe.frost.DeformationRecipe;
import dev.dubhe.anvilcraft.recipe.frost.PermutationRecipe;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = {DeformationRecipe.class, PermutationRecipe.class}, remap = false)
abstract class AnvilFrostRecipeMixin {
    @ModifyVariable(method = "isTemplate", at = @At("HEAD"), argsOnly = true)
    private ItemStack pigmeecraft$matchFrostTemplate(ItemStack template) {
        return PigmeeSmithing.boundTemplate(template);
    }
}

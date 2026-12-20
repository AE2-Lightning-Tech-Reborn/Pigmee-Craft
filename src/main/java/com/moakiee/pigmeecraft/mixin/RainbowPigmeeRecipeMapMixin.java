package com.moakiee.pigmeecraft.mixin;

import com.moakiee.pigmeecraft.recipe.RainbowPigmeeColoring;
import net.minecraft.world.item.crafting.RecipeMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RecipeMap.class)
public abstract class RainbowPigmeeRecipeMapMixin {
    @Inject(method = {"create", "createClient"}, at = @At("RETURN"))
    private static void pigmeecraft$bindRainbowColoring(CallbackInfoReturnable<RecipeMap> callback) {
        RainbowPigmeeColoring.bindRecipes(callback.getReturnValue());
    }
}

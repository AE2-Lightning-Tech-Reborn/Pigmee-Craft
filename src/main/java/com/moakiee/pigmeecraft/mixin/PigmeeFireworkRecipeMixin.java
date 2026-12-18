package com.moakiee.pigmeecraft.mixin;

import com.moakiee.pigmeecraft.firework.PigmeeFireworks;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.crafting.FireworkStarRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(FireworkStarRecipe.class)
public abstract class PigmeeFireworkRecipeMixin {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
    private static Map<FireworkExplosion.Shape, Ingredient> pigmeecraft$addPigmeeShape(
            Map<FireworkExplosion.Shape, Ingredient> shapes) {
        var result = new HashMap<>(shapes);
        result.put(PigmeeFireworks.shape(), Ingredient.of(PigmeeFumos.PIGMEE_FUMO_ITEM.get()));
        return result;
    }
}

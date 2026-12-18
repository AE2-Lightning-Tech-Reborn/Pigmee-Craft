package com.moakiee.pigmeecraft.mixin;

import com.moakiee.pigmeecraft.migration.LegacyPigmeeIds;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Includes recipe-book entries and AE2 encoded crafting patterns saved with the old recipe IDs. */
@Mixin(RecipeManager.class)
public abstract class LegacyRecipeLookupMixin {
    @ModifyVariable(method = "byKey", at = @At("HEAD"), argsOnly = true)
    private ResourceKey<Recipe<?>> pigmeecraft$migrateRecipe(ResourceKey<Recipe<?>> id) {
        return ResourceKey.create(Registries.RECIPE, LegacyPigmeeIds.recipeId(id.identifier()));
    }
}

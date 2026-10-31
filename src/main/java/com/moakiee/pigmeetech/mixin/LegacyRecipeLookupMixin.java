package com.moakiee.pigmeetech.mixin;

import com.moakiee.pigmeetech.migration.LegacyPigmeeIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Includes recipe-book entries and AE2 encoded crafting patterns saved with the old recipe IDs. */
@Mixin(RecipeManager.class)
public abstract class LegacyRecipeLookupMixin {
    @ModifyVariable(method = "byKey", at = @At("HEAD"), argsOnly = true)
    private ResourceLocation pigmeetech$migrateRecipe(ResourceLocation id) {
        return LegacyPigmeeIds.recipeId(id);
    }
}

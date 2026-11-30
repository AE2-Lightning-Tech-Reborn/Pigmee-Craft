package com.moakiee.pigmeecraft.integration.jei;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;


@JeiPlugin
public final class PigmeeJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation("pigmeecraft", "jei");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addIngredientInfo(
                PigmeeItems.PIGMEE_CORE.get(),
                Component.translatable("jei.pigmeecraft.pigmee_core.info"));
        registration.addIngredientInfo(
                PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(),
                Component.translatable("jei.pigmeecraft.rainbow_pigmee.info"),
                Component.translatable("jei.pigmeecraft.rainbow_pigmee.coloring"));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech())
            com.moakiee.pigmeecraft.integration.lt.LightningTechJeiIntegration.recipeCatalysts(registration);
    }

}

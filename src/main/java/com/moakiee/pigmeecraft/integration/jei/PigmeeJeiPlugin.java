package com.moakiee.pigmeecraft.integration.jei;

import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.ae2lt.integration.jei.category.CrystalCatalyzerCategory;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;


@JeiPlugin
public final class PigmeeJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("pigmeecraft", "jei");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addIngredientInfo(
                PigmeeItems.PIGMEE_CORE.get(),
                Component.translatable(com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()
                        ? "jei.pigmeecraft.pigmee_core.info" : com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()
                                ? "jei.pigmeecraft.pigmee_core.standalone"
                                : "jei.pigmeecraft.pigmee_core.independent"));
        registration.addIngredientInfo(
                PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(),
                Component.translatable("jei.pigmeecraft.rainbow_pigmee.info"),
                Component.translatable("jei.pigmeecraft.rainbow_pigmee.coloring"),
                Component.translatable(com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()
                        ? "jei.pigmeecraft.rainbow_pigmee.acquisition.lt"
                        : "jei.pigmeecraft.rainbow_pigmee.acquisition.unavailable"));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()) registration.addRecipeCatalyst(
                Ae2Blocks.PIGMEE_CRYSTAL_CATALYZER.toStack(), CrystalCatalyzerCategory.TYPE);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()
                && ModList.get().isLoaded("ae2jeiintegration"))
            com.moakiee.pigmeecraft.integration.ae2.Ae2JeiIntegration.transferHandlers(registration);
    }
}

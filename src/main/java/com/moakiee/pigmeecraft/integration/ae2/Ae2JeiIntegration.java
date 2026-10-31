package com.moakiee.pigmeecraft.integration.ae2;

import com.moakiee.pigmeecraft.menu.PigmeeSynthesisStationMenu;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import tamaized.ae2jeiintegration.integration.modules.jei.transfer.UseCraftingRecipeTransfer;

public final class Ae2JeiIntegration {
    public static void transferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new UseCraftingRecipeTransfer<>(
                PigmeeSynthesisStationMenu.class, PigmeeSynthesisStationMenu.TYPE,
                registration.getTransferHelper()), mezz.jei.api.constants.RecipeTypes.CRAFTING);
    }
}

package com.moakiee.pigmeecraft.integration.ae2;

import appeng.integration.modules.emi.EmiUseCraftingRecipeHandler;
import com.moakiee.pigmeecraft.menu.PigmeeSynthesisStationMenu;
import dev.emi.emi.api.EmiRegistry;

public final class Ae2EmiIntegration {
    public static void transferHandlers(EmiRegistry registry) {
        registry.addRecipeHandler(PigmeeSynthesisStationMenu.TYPE,
                new EmiUseCraftingRecipeHandler<>(PigmeeSynthesisStationMenu.class));
    }
}

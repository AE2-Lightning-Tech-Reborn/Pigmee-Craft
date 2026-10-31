package com.moakiee.pigmeecraft.integration.emi;

import appeng.integration.modules.emi.EmiUseCraftingRecipeHandler;

import com.moakiee.pigmeecraft.menu.PigmeeSynthesisStationMenu;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.EmiStack;

@EmiEntrypoint
public final class PigmeeEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        registry.addRecipeHandler(
                PigmeeSynthesisStationMenu.TYPE,
                new EmiUseCraftingRecipeHandler<>(PigmeeSynthesisStationMenu.class));
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()) registry.addWorkstation(
                com.moakiee.ae2lt.integration.emi.AE2LTEmiCategories.CRYSTAL_CATALYZER,
                EmiStack.of(com.moakiee.pigmeecraft.registry.PigmeeBlocks.PIGMEE_CRYSTAL_CATALYZER));
    }
}

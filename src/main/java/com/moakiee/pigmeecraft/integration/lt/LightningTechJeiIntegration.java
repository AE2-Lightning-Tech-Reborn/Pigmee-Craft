package com.moakiee.pigmeecraft.integration.lt;

import com.moakiee.ae2lt.integration.jei.category.CrystalCatalyzerCategory;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Items;
import mezz.jei.api.registration.IRecipeCatalystRegistration;

/** Loaded only when both JEI and Lightning Tech are present. */
public final class LightningTechJeiIntegration {
    private LightningTechJeiIntegration() {}

    public static void recipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new net.minecraft.world.item.ItemStack(
                Ae2Items.PIGMEE_CRYSTAL_CATALYZER.get()), CrystalCatalyzerCategory.TYPE);
    }
}

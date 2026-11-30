package com.moakiee.pigmeecraft.integration.lt;

import com.moakiee.pigmeecraft.integration.ae2.Ae2Items;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;

/** Loaded only when both EMI and Lightning Tech are present. */
public final class LightningTechEmiIntegration {
    private LightningTechEmiIntegration() {}

    public static void workstations(EmiRegistry registry) {
        try {
            var categories = Class.forName("com.moakiee.ae2lt.integration.emi.AE2LTEmiCategories");
            var categoryField = categories.getDeclaredField("CRYSTAL_CATALYZER");
            categoryField.setAccessible(true);
            registry.addWorkstation((EmiRecipeCategory) categoryField.get(null),
                    EmiStack.of(new net.minecraft.world.item.ItemStack(Ae2Items.PIGMEE_CRYSTAL_CATALYZER.get())));
        } catch (ReflectiveOperationException exception) {
            return;
        }
    }
}

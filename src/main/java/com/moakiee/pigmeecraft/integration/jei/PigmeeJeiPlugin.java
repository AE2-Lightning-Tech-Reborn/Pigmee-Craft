package com.moakiee.pigmeecraft.integration.jei;

import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees;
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
                Component.translatable("jei.pigmeecraft.pigmee_core.info"));
        registration.addIngredientInfo(
                PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(),
                Component.translatable("jei.pigmeecraft.rainbow_pigmee.info"),
                Component.translatable("jei.pigmeecraft.rainbow_pigmee.coloring"));
        registration.addIngredientInfo(
                PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get(),
                Component.translatable("jei.pigmeecraft.winged_pigmee.info"));
        registration.addIngredientInfo(
                PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get(),
                Component.translatable("jei.pigmeecraft.flying_pigmee.info"));
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()) {
            registration.addIngredientInfo(
                    PigmeeItems.RESEARCH_NOTE.get(),
                    Component.translatable("jei.pigmeecraft.research_note.info"));
            registration.addIngredientInfo(
                    PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get(),
                    Component.translatable("jei.pigmeecraft.hyperdimensional_pigmee.info"));
            registration.addIngredientInfo(
                    PigmeeItems.CHARRED_RITUAL_FRAGMENT.get(),
                    Component.translatable("jei.pigmeecraft.charred_ritual_fragment.info"));
        }
        if (CataclysmPigmees.loaded()) {
            for (CataclysmPigmees.Variant variant : CataclysmPigmees.Variant.values()) {
                registration.addIngredientInfo(
                        CataclysmPigmees.item(variant),
                        Component.translatable("jei.pigmeecraft.cataclysm_pigmee.info"));
            }
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech())
            com.moakiee.pigmeecraft.integration.lt.LightningTechJeiIntegration.recipeCatalysts(registration);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()
                && ModList.get().isLoaded("ae2jeiintegration"))
            com.moakiee.pigmeecraft.integration.ae2.Ae2JeiIntegration.transferHandlers(registration);
    }
}

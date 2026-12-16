package com.moakiee.pigmeecraft.integration.emi;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.stack.EmiStack;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ItemLike;

@EmiEntrypoint
public final class PigmeeEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        addInfo(registry, PigmeeItems.PIGMEE_CORE.get(), "pigmee_core",
                Component.translatable("jei.pigmeecraft.pigmee_core.info"));
        addInfo(registry, PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(), "rainbow_pigmee",
                Component.translatable("jei.pigmeecraft.rainbow_pigmee.info"),
                Component.translatable("jei.pigmeecraft.rainbow_pigmee.coloring"));
        addInfo(registry, PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get(), "winged_pigmee",
                Component.translatable("jei.pigmeecraft.winged_pigmee.info"));
        addInfo(registry, PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get(), "flying_pigmee",
                Component.translatable("jei.pigmeecraft.flying_pigmee.info"));

        if (PigmeeCompat.hasAe2())
            com.moakiee.pigmeecraft.integration.ae2.Ae2EmiIntegration.transferHandlers(registry);
        if (PigmeeCompat.hasLightningTech()) {
            com.moakiee.pigmeecraft.integration.lt.LightningTechEmiIntegration.workstations(registry);
            addInfo(registry, PigmeeItems.RESEARCH_NOTE.get(), "research_note",
                    Component.translatable("jei.pigmeecraft.research_note.info"));
            addInfo(registry, PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get(), "hyperdimensional_pigmee",
                    Component.translatable("jei.pigmeecraft.hyperdimensional_pigmee.info"));
            addInfo(registry, PigmeeItems.CHARRED_RITUAL_FRAGMENT.get(), "charred_ritual_fragment",
                    Component.translatable("jei.pigmeecraft.charred_ritual_fragment.info"));
        }
        if (CataclysmPigmees.loaded()) {
            for (CataclysmPigmees.Variant variant : CataclysmPigmees.Variant.values()) {
                addInfo(registry, CataclysmPigmees.item(variant), variant.id,
                        Component.translatable("jei.pigmeecraft.cataclysm_pigmee.info"));
            }
        }
    }

    private static void addInfo(EmiRegistry registry, ItemLike item, String id, Component... lines) {
        registry.addRecipe(new EmiInfoRecipe(
                List.of(EmiStack.of(item)),
                List.of(lines),
                PigmeeCraft.id("/info/" + id)));
    }
}

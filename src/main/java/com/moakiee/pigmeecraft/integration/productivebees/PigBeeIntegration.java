package com.moakiee.pigmeecraft.integration.productivebees;

import com.moakiee.pigmeecraft.PigmeeCraft;
import cy.jdkdigital.productivebees.init.ModItems;
import cy.jdkdigital.productivebees.setup.BeeReloadListener;
import cy.jdkdigital.productivebees.util.BeeCreator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/** Enter only after checking Productive Bees is installed; bee behavior is defined by data. */
public final class PigBeeIntegration {
    public static final ResourceLocation BEE_TYPE = PigmeeCraft.id("pig_bee");
    public static final String RENDERER = "pigmeecraft_pig_bee";

    private PigBeeIntegration() {}

    public static ItemStack createCombStack() {
        var comb = new ItemStack(ModItems.CONFIGURABLE_HONEYCOMB.get());
        BeeCreator.setType(BEE_TYPE, comb);
        return comb;
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        // Respect datapacks that disable this bee, and PB's server-provided bee catalog.
        var data = BeeReloadListener.INSTANCE.getData(BEE_TYPE);
        if (data != null) {
            output.accept(BeeCreator.getSpawnEgg(BEE_TYPE));
            if (data.getBoolean("createComb")) {
                output.accept(createCombStack());
            }
        }
    }
}

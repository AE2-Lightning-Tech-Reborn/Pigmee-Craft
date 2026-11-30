package com.moakiee.pigmeecraft.integration.productivebees;

import com.moakiee.pigmeecraft.PigmeeCraft;
import cy.jdkdigital.productivebees.setup.BeeReloadListener;
import cy.jdkdigital.productivebees.util.BeeCreator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;

/** Enter only after checking Productive Bees is installed; bee behavior is defined by data. */
public final class PigBeeIntegration {
    public static final ResourceLocation BEE_TYPE = PigmeeCraft.id("pig_bee");
    public static final String RENDERER = "pigmeecraft_pig_bee";

    private PigBeeIntegration() {}

    public static void addCreativeItems(CreativeModeTab.Output output) {
        // Respect datapacks that disable this bee, and PB's server-provided bee catalog.
        if (BeeReloadListener.INSTANCE.getData(BEE_TYPE.toString()) != null) {
            output.accept(BeeCreator.getSpawnEgg(BEE_TYPE.toString()));
        }
    }
}

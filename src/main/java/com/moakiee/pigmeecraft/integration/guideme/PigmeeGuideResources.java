package com.moakiee.pigmeecraft.integration.guideme;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;

public final class PigmeeGuideResources {
    private PigmeeGuideResources() {}

    public static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES || !ModList.get().isLoaded("guideme")) return;
        boolean hasAe2 = PigmeeCompat.hasAe2();
        boolean hasAe2lt = PigmeeCompat.hasLightningTech();
        boolean hasCreate = PigmeeCompat.hasCreate();
        boolean hasProductiveBees = ModList.get().isLoaded("productivebees");
        boolean hasCurios = ModList.get().isLoaded("curios");

        if (hasAe2 || hasAe2lt || hasCreate || hasProductiveBees || hasCurios) {
            addPack(event, "integrations");
        }
        if (hasAe2) addPack(event, "ae2");
        if (hasAe2lt) addPack(event, "ae2lt");
        if (hasCreate) addPack(event, "create");
        if (hasProductiveBees) addPack(event, "productivebees");
        if (hasCurios) addPack(event, "curios");
    }

    private static void addPack(AddPackFindersEvent event, String name) {
        // Keep absent integrations out of navigation, full-text search and the item index.
        event.addPackFinders(PigmeeCraft.id("resourcepacks/guide_" + name),
                PackType.CLIENT_RESOURCES,
                Component.translatable("pigmeecraft.guide.pack." + name),
                PackSource.BUILT_IN, true, Pack.Position.TOP);
    }
}

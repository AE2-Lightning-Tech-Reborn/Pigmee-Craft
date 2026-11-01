package com.moakiee.pigmeecraft.integration.guideme;

import com.moakiee.pigmeecraft.PigmeeCraft;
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
        for (String modId : new String[] {"ae2", "ae2lt", "create", "productivebees", "curios"}) {
            if (ModList.get().isLoaded(modId)) {
                // Keep absent integrations out of navigation, full-text search and the item index.
                event.addPackFinders(PigmeeCraft.id("resourcepacks/guide_" + modId),
                        PackType.CLIENT_RESOURCES,
                        Component.translatable("pigmeecraft.guide.pack." + modId),
                        PackSource.BUILT_IN, true, Pack.Position.TOP);
            }
        }
    }
}

package com.moakiee.pigmeecraft.integration.guideme;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.KnownPack;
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
        boolean hasAnvilCraft = AnvilPigmees.loaded();
        boolean hasCataclysm = CataclysmPigmees.loaded();

        if (com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()) {
            addPack(event, "workstation");
        }
        if (hasAe2 || hasAe2lt || hasCreate || hasProductiveBees || hasCurios || hasAnvilCraft || hasCataclysm) {
            addPack(event, "integrations");
        }
        if (hasAe2) addPack(event, "ae2");
        if (hasAe2lt) addPack(event, "ae2lt");
        if (hasCreate) addPack(event, "create");
        if (hasProductiveBees) addPack(event, "productivebees");
        if (hasCurios) addPack(event, "curios");
        if (hasAnvilCraft) addPack(event, "anvilcraft");
        if (hasCataclysm) addPack(event, "cataclysm");
    }

    private static void addPack(AddPackFindersEvent event, String name) {
        var packLocation = PigmeeCraft.id("resourcepacks/guide_" + name);
        var modInfo = ModList.get().getModContainerById(PigmeeCraft.MODID).orElseThrow().getModInfo();
        var resourcePath = modInfo.getOwningFile().getFile().findResource(packLocation.getPath());
        var packId = "mod/" + packLocation;
        var pack = Pack.readMetaAndCreate(
                new PackLocationInfo(packId, Component.translatable("pigmeecraft.guide.pack." + name),
                        PackSource.BUILT_IN, Optional.of(new KnownPack("neoforge", packId, modInfo.getVersion().toString()))),
                BuiltInPackSource.fromName(location -> new PathPackResources(location, resourcePath)),
                PackType.CLIENT_RESOURCES,
                new PackSelectionConfig(true, Pack.Position.TOP, false));
        if (pack != null) {
            // Required packs still load when hidden from the resource pack selector.
            var hiddenPack = pack.hidden();
            event.addRepositorySource(consumer -> consumer.accept(hiddenPack));
        }
    }
}

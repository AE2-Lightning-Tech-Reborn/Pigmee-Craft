package com.moakiee.pigmeecraft.integration.guideme;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.forgespi.locating.IModFile;
import net.minecraftforge.resource.PathPackResources;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;

public final class PigmeeGuideResources {
    private PigmeeGuideResources() {}

    public static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES || !ModList.get().isLoaded("guideme")) return;
        var modFileInfo = ModList.get().getModFileById(PigmeeCraft.MODID);
        if (modFileInfo == null) return;
        IModFile modFile = modFileInfo.getFile();
        boolean hasAe2 = PigmeeCompat.hasAe2();
        boolean hasLt = PigmeeCompat.hasLightningTech();
        boolean hasCreate = PigmeeCompat.hasCreate();
        boolean hasBees = ModList.get().isLoaded("productivebees");
        boolean hasCurios = ModList.get().isLoaded("curios");

        boolean hasAnvilCraft = AnvilPigmees.loaded();
        boolean hasCataclysm = CataclysmPigmees.loaded();

        if (com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()) {
            addPack(event, modFile, "workstation");
        }
        if (hasAe2 || hasLt || hasCreate || hasBees || hasCurios || hasAnvilCraft || hasCataclysm) addPack(event, modFile, "integrations");
        if (hasAe2) addPack(event, modFile, "ae2");
        if (hasLt) addPack(event, modFile, "ae2lt");
        if (hasCreate) addPack(event, modFile, "create");
        if (hasBees) addPack(event, modFile, "productivebees");
        if (hasCurios) addPack(event, modFile, "curios");
        if (hasAnvilCraft) addPack(event, modFile, "anvilcraft");
        if (hasCataclysm) addPack(event, modFile, "cataclysm");
    }

    private static void addPack(AddPackFindersEvent event, IModFile modFile, String suffix) {
        String directory = "guide_" + suffix;
        if (!Files.exists(modFile.findResource("resourcepacks", directory, "pack.mcmeta"))) return;
        String packId = PigmeeCraft.MODID + ":" + directory;
        Pack.ResourcesSupplier resources = name -> new PathPackResources(name, true, modFile.getFilePath()) {
            @Override
            public boolean isHidden() {
                return true;
            }

            @Override
            protected Path resolve(String... paths) {
                String[] prefixed = Stream.concat(Stream.of("resourcepacks", directory), Arrays.stream(paths))
                        .toArray(String[]::new);
                return modFile.findResource(prefixed);
            }
        };
        event.addRepositorySource(packs -> {
            Pack pack = Pack.readMetaAndCreate(packId, Component.translatable("pigmeecraft.guide.pack." + suffix),
                    true, resources, PackType.CLIENT_RESOURCES, Pack.Position.TOP, PackSource.BUILT_IN);
            if (pack != null) packs.accept(pack);
        });
    }
}

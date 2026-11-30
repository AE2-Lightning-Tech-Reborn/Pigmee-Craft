package com.moakiee.pigmeecraft.integration.guideme;

import com.moakiee.pigmeecraft.PigmeeCraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.resource.PathPackResources;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;

public final class PigmeeGuideResources {
    private PigmeeGuideResources() {}

    public static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES || !ModList.get().isLoaded("guideme")) return;
        var modFile = ModList.get().getModFileById(PigmeeCraft.MODID);
        if (modFile == null) return;
        for (String modId : new String[] {"ae2", "ae2lt", "create", "productivebees", "curios"}) {
            if (ModList.get().isLoaded(modId)) {
                String directory = "guide_" + modId;
                Path metadata = modFile.getFile().findResource("resourcepacks", directory, "pack.mcmeta");
                if (!Files.exists(metadata)) continue;
                String packId = PigmeeCraft.MODID + ":" + directory;
                Pack.ResourcesSupplier resources = name -> new PathPackResources(
                        name, true, modFile.getFile().getFilePath()) {
                    @Override
                    protected Path resolve(String... paths) {
                        String[] prefixed = Stream.concat(
                                Stream.of("resourcepacks", directory), Arrays.stream(paths))
                                .toArray(String[]::new);
                        return modFile.getFile().findResource(prefixed);
                    }
                };
                event.addRepositorySource(packs -> {
                    Pack pack = Pack.readMetaAndCreate(packId,
                            Component.translatable("pigmeecraft.guide.pack." + modId), true,
                            resources, PackType.CLIENT_RESOURCES, Pack.Position.TOP, PackSource.BUILT_IN);
                    if (pack != null) packs.accept(pack);
                });
            }
        }
    }
}

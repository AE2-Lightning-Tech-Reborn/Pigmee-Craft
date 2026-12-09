package com.moakiee.pigmeecraft.client;

import com.moakiee.pigmeecraft.PigmeeCraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.resource.PathPackResources;

@EventBusSubscriber(modid = PigmeeCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PigmeeResourcePacks {
    private PigmeeResourcePacks() {}

    @SubscribeEvent
    public static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;

        String directory = "classic_building_textures";
        String packId = "mod/" + PigmeeCraft.MODID + ":resourcepacks/" + directory;
        var modFile = ModList.get().getModFileById(PigmeeCraft.MODID).getFile();
        var packPath = modFile.findResource("resourcepacks", directory);
        event.addRepositorySource(packs -> {
            Pack pack = Pack.readMetaAndCreate(packId, Component.translatable("pigmeecraft.pack.classic_building_textures"),
                    false, name -> new PathPackResources(name, true, packPath),
                    PackType.CLIENT_RESOURCES, Pack.Position.TOP, PackSource.BUILT_IN);
            if (pack != null) packs.accept(pack);
        });
    }
}

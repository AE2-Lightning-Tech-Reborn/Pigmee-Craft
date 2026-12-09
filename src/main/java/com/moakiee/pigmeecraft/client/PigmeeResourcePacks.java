package com.moakiee.pigmeecraft.client;

import com.moakiee.pigmeecraft.PigmeeCraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;

@EventBusSubscriber(modid = PigmeeCraft.MODID, value = Dist.CLIENT)
public final class PigmeeResourcePacks {
    private PigmeeResourcePacks() {}

    @SubscribeEvent
    public static void addPacks(AddPackFindersEvent event) {
        event.addPackFinders(
                PigmeeCraft.id("resourcepacks/classic_building_textures"),
                PackType.CLIENT_RESOURCES,
                Component.translatable("pigmeecraft.pack.classic_building_textures"),
                PackSource.BUILT_IN,
                false,
                Pack.Position.TOP);
    }
}

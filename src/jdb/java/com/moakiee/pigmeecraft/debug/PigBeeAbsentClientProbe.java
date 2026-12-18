package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Verifies optional client class loading without PB on the runtime classpath. */
@EventBusSubscriber(modid="pigmeecraft", value=Dist.CLIENT)
public final class PigBeeAbsentClientProbe {
    private static int ticks;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("pigmee.pigBeeClientProbe")) return;
        var mc=Minecraft.getInstance();
        mc.options.pauseOnLostFocus=false;
        if (mc.player==null || mc.getSingleplayerServer()==null || ++ticks!=60) return;
        String result="PASS: real standalone client loaded a world without Productive Bees; conditional conversion absent.";
        if (ModList.get().isLoaded("productivebees")
                || mc.level.recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id("bee_conversion/pig_bee"))).isPresent())
            result="FAIL: absent-PB fixture or recipe condition";
        Files.writeString(mc.gameDirectory.toPath().resolve("pig-bee-result.txt"),result);
        System.out.println("PIG_BEE_ABSENT_CLIENT_PROBE "+result);
        mc.stop();
    }
}

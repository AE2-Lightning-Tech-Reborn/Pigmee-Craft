package com.moakiee.pigmeecraft.workstation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Native experimental-world confirmation for the verifier's disposable world copies. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeClientStartupTests {
    private static int ticks;
    private static String key(Component component) {
        return component.getContents() instanceof TranslatableContents translated ? translated.getKey() : "";
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeDisposableFixture")) return;
        var mc = Minecraft.getInstance();
        if (mc.player != null) return;
        if (++ticks % 200 == 0) System.out.println("PIGMEE_CLIENT_STARTUP screen="
                + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName() + ":" + key(mc.screen.getTitle())));
        if (!(mc.screen instanceof BackupConfirmScreen screen)
                || !key(screen.getTitle()).equals("selectWorld.backupQuestion.experimental")) return;
        for (var child : screen.children()) if (child instanceof Button button
                && key(button.getMessage()).equals("selectWorld.backupJoinSkipButton")) {
            System.out.println("PIGMEE_CLIENT_FIXTURE_CONFIRM: native experimental warning accepted for disposable copy");
            button.onPress(); return;
        }
    }
}

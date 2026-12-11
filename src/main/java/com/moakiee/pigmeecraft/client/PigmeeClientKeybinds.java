package com.moakiee.pigmeecraft.client;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.config.PigmeeClientConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/** Client keybinds for Pigmee Craft. */
@EventBusSubscriber(modid = PigmeeCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PigmeeClientKeybinds {
    public static final String CATEGORY = "key.categories.pigmeecraft";
    public static final KeyMapping TOGGLE_HEAD_SPIN = new KeyMapping(
            "key.pigmeecraft.toggle_head_spin",
            KeyConflictContext.IN_GAME,
            InputConstants.UNKNOWN,
            CATEGORY);
    public static final KeyMapping EXIT_WORKSTATION_CONTROL = new KeyMapping(
            "key.pigmeecraft.exit_workstation_control",
            KeyConflictContext.GUI,
            InputConstants.UNKNOWN,
            CATEGORY);

    private PigmeeClientKeybinds() {
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_HEAD_SPIN);
        if (com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()) {
            event.register(EXIT_WORKSTATION_CONTROL);
        }
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        while (TOGGLE_HEAD_SPIN.consumeClick()) {
            boolean enabled = PigmeeClientConfig.toggleHeadPigmeeSpin();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.displayClientMessage(
                        Component.translatable(enabled
                                ? "message.pigmeecraft.head_spin.on"
                                : "message.pigmeecraft.head_spin.off"),
                        true);
            }
        }
    }
}

package com.moakiee.pigmeecraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

public final class PigFriendshipClientInput {
    private PigFriendshipClientInput() {
    }

    public static boolean isLocalRiderJumping(Player player) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == player && mc.gui.screen() == null && mc.options.keyJump.isDown();
    }
}

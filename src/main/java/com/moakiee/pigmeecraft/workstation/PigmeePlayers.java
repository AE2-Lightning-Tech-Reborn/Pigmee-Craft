package com.moakiee.pigmeecraft.workstation;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;

public final class PigmeePlayers {
    private PigmeePlayers() {
    }

    public static boolean isFake(ServerPlayer player) {
        return player instanceof FakePlayer;
    }
}

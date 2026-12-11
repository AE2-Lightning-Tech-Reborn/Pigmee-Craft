package com.moakiee.pigmeecraft.client.workstation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Only native renderer reads use this subject; Minecraft.player is never replaced. */
public final class PigmeeHandRenderScope {
    private static final ThreadLocal<PigmeeRenderPlayer> CURRENT = new ThreadLocal<>();
    public static PigmeeRenderPlayer current() { return CURRENT.get(); }
    public static LocalPlayer player(LocalPlayer original) { var current = CURRENT.get(); return current == null ? original : current; }
    public static void run(PigmeeRenderPlayer player, Runnable work) {
        var previous = CURRENT.get(); CURRENT.set(player);
        try { work.run(); } finally { if (previous == null) CURRENT.remove(); else CURRENT.set(previous); }
    }
    public static void clear() {
        var mc = Minecraft.getInstance();
        if (mc.gameRenderer != null && mc.gameRenderer.itemInHandRenderer instanceof PigmeeHandRenderAccess access) access.pigmeecraft$clearHands();
    }
}

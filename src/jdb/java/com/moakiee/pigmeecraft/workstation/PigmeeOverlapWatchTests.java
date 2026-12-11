package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;

/** The body and supplemental window share one native watch lifecycle for a distant chunk. */
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeOverlapWatchTests {
    private static UUID owner;
    private static ChunkPos target;
    private static int watches, unwatches;
    private static boolean duplicate;
    static void arm(UUID player, ChunkPos chunk) { owner = player; target = chunk; watches = unwatches = 0; duplicate = false; }
    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch event) {
        if (owner != null && event.getPlayer().getUUID().equals(owner) && event.getPos().equals(target)) {
            watches++; duplicate |= watches - unwatches > 1;
        }
    }
    @SubscribeEvent public static void unwatch(ChunkWatchEvent.UnWatch event) {
        if (owner != null && event.getPlayer().getUUID().equals(owner) && event.getPos().equals(target)) {
            unwatches++; duplicate |= unwatches > watches;
        }
    }
    static void verify() {
        if (duplicate || watches != 1 || unwatches != 1) throw new AssertionError("handoff watch lifecycle: watches=" + watches + ", unwatches=" + unwatches + ", duplicate=" + duplicate);
        owner = null;
    }
}

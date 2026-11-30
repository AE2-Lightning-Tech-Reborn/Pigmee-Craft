package com.moakiee.pigmeecraft.event;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.item.PigmeeEquipment;

import net.minecraft.server.level.ServerPlayer;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** One transient modifier for either functional head slot, regardless of how many are equipped. */
@EventBusSubscriber(modid = PigmeeCraft.MODID)
public final class FlyingPigmeeHandler {
    private static final Map<ServerPlayer, Boolean> PREVIOUS_MAY_FLY = new WeakHashMap<>();

    private FlyingPigmeeHandler() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;

        var abilities = player.getAbilities();
        boolean equipped = player.isAlive() && PigmeeEquipment.isWearingFlyingPigmee(player);
        if (equipped && !PREVIOUS_MAY_FLY.containsKey(player)) {
            PREVIOUS_MAY_FLY.put(player, abilities.mayfly);
            abilities.mayfly = true;
            player.onUpdateAbilities();
        } else if (!equipped && PREVIOUS_MAY_FLY.containsKey(player)) {
            abilities.mayfly = PREVIOUS_MAY_FLY.remove(player);
            if (!abilities.mayfly && abilities.flying) abilities.flying = false;
            player.onUpdateAbilities();
        }
    }
}

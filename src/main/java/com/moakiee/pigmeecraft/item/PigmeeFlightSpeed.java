package com.moakiee.pigmeecraft.item;

import com.moakiee.pigmeecraft.workstation.PigmeeServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Scale movement only; do not rewrite abilities or their saved/networked base speed. */
public final class PigmeeFlightSpeed {
    private PigmeeFlightSpeed() {}

    public static float scale(Player player, float speed) {
        if (com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()
                && player instanceof PigmeeServerPlayer actor
                && actor.hasIntrinsicPhaseFlight()) {
            return speed;
        }
        return player.getAbilities().flying && !player.getAbilities().mayfly
                && !player.isCreative() && !player.isSpectator()
                && PigmeeEquipment.isWearingFlyingPigmee(player) ? speed * 0.25F : speed;
    }
}

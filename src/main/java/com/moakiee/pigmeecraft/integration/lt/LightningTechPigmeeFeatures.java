package com.moakiee.pigmeecraft.integration.lt;

import com.moakiee.pigmeecraft.item.PigmeeEquipment;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;

/** Lightning rendering behavior enabled only by the Lightning Tech integration. */
public final class LightningTechPigmeeFeatures {
    private LightningTechPigmeeFeatures() {}

    public static boolean shouldTintLightning(Player player, LightningBolt bolt) {
        return PigmeeEquipment.isWearingPigmee(player) && LightningTechIntegration.isNaturalLightning(bolt);
    }
}

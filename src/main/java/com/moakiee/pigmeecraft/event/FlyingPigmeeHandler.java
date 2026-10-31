package com.moakiee.pigmeecraft.event;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.item.PigmeeEquipment;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** One transient modifier for either functional head slot, regardless of how many are equipped. */
@EventBusSubscriber(modid = PigmeeCraft.MODID)
public final class FlyingPigmeeHandler {
    private static final AttributeModifier FLIGHT = new AttributeModifier(
            PigmeeCraft.id("flying_pigmee"), 1, AttributeModifier.Operation.ADD_VALUE);

    private FlyingPigmeeHandler() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        var attribute = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (attribute == null) return;

        boolean equipped = player.isAlive() && PigmeeEquipment.isWearingFlyingPigmee(player);
        boolean granted = attribute.hasModifier(FLIGHT.id());
        if (equipped && !granted) {
            attribute.addTransientModifier(FLIGHT);
        } else if (!equipped && granted) {
            attribute.removeModifier(FLIGHT.id());
            // Leave game-mode flight and other mods' flight sources alone.
            if (!player.mayFly() && player.getAbilities().flying) {
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }
    }
}

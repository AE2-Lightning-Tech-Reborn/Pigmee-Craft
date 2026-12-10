package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

/** Stores the hyperdimensional body's flight intent independently of equipment and control leases. */
final class PigmeePhaseFlight {
    private static final String FLYING_TAG = "pigmeecraft.workstation.phase_flying";
    private static final AttributeModifier FLIGHT = new AttributeModifier(
            PigmeeCraft.id("workstation_phase_flight"), 1, AttributeModifier.Operation.ADD_VALUE);
    private static final double MAX_STEP_SQUARED = 16 * 16;

    private PigmeePhaseFlight() {}

    static boolean available(PigmeeServerPlayer actor) {
        return actor.variant() == PigmeeVariant.HYPERDIMENSIONAL
                && actor.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && actor.isAlive();
    }

    static boolean active(PigmeeServerPlayer actor) {
        return available(actor) && actor.getPersistentData().getBoolean(FLYING_TAG);
    }

    static String toggle(PigmeeServerPlayer actor) {
        if (!available(actor) || actor.isPassenger()) return "flight_unavailable";
        boolean flying = !active(actor);
        if (!flying && actor.level().getBlockCollisions(actor, actor.getBoundingBox()).iterator().hasNext()) {
            return "phase_inside_block";
        }
        if (flying && !allowsMove(actor, Vec3.ZERO)) return "flight_unavailable";
        if (flying) {
            actor.getPersistentData().putBoolean(FLYING_TAG, true);
            if (actor.isFallFlying()) actor.stopFallFlying();
            // Grounded players can retain a downward velocity while normal collision holds them up.
            actor.setDeltaMovement(actor.getDeltaMovement().multiply(1, 0, 1));
            actor.setOnGround(false);
        } else {
            actor.getPersistentData().remove(FLYING_TAG);
        }
        setFlying(actor, flying);
        return flying ? "flight_started" : "flight_stopped";
    }

    static void tick(PigmeeServerPlayer actor) {
        if (!actor.getPersistentData().getBoolean(FLYING_TAG)) return;
        boolean flying = available(actor);
        if (!flying) actor.getPersistentData().remove(FLYING_TAG);
        setFlying(actor, flying);
    }

    private static void setFlying(PigmeeServerPlayer actor, boolean flying) {
        var attribute = actor.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flying && !attribute.hasModifier(FLIGHT.id())) attribute.addTransientModifier(FLIGHT);
        if (!flying) attribute.removeModifier(FLIGHT.id());
        var abilities = actor.getAbilities();
        boolean changed = abilities.flying != flying;
        if (PigmeeCompat.hasLightningTech()) LightningTech.syncIntent(actor, flying);
        abilities.flying = flying;
        if (changed) actor.onUpdateAbilities();
    }

    static boolean allowsMove(PigmeeServerPlayer actor, Vec3 movement) {
        if (!(movement.lengthSqr() <= MAX_STEP_SQUARED)) return false;
        var level = actor.serverLevel();
        var bounds = actor.getBoundingBox().expandTowards(movement);
        var border = level.getWorldBorder();
        if (bounds.minY < level.getMinBuildHeight() || bounds.maxY > level.getMaxBuildHeight()
                || bounds.minX < border.getMinX() || bounds.maxX > border.getMaxX()
                || bounds.minZ < border.getMinZ() || bounds.maxZ > border.getMaxZ()) return false;
        var chunks = level.getChunkSource();
        int maxX = SectionPos.posToSectionCoord(bounds.maxX), maxZ = SectionPos.posToSectionCoord(bounds.maxZ);
        for (int x = SectionPos.posToSectionCoord(bounds.minX); x <= maxX; x++) {
            for (int z = SectionPos.posToSectionCoord(bounds.minZ); z <= maxZ; z++) {
                // Entity.setPosRaw would otherwise request the target chunk synchronously.
                if (chunks.getChunkNow(x, z) == null) return false;
            }
        }
        return true;
    }

    private static final class LightningTech {
        static void syncIntent(PigmeeServerPlayer actor, boolean flying) {
            // The armor's private flight state projects onto the same vanilla abilities.
            com.moakiee.ae2lt.celestweave.PhaseFlightPlayerState.applyFlightInput(actor, flying);
        }
    }
}

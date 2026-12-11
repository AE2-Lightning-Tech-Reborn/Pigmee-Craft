package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** The body's renewable reserve pays for intrinsic overload protection. */
@EventBusSubscriber(modid = PigmeeCraft.MODID)
public final class PigmeeOverloadProtection {
    private static final String TAG = "pigmeecraft.workstation.overload_protection";
    private static final String LAST_STAND = "LastStand";
    static final float CAPACITY = 32;
    static final float LAST_STAND_COST = 16;
    private static final double TICKS_PER_POINT = 20;

    private PigmeeOverloadProtection() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof PigmeeServerPlayer actor) || !protects(actor, event.getSource())) return;
        if (PigmeeCompat.hasLightningTech() && LightningTech.hasMultidimensionalProtection(actor)) return;
        if (spend(actor, event.getAmount())) {
            // Cancel before LT's staged armor mitigation can pay for the same hit.
            event.setAmount(0);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof PigmeeServerPlayer actor) || !protects(actor, event.getSource())) return;
        var data = actor.getPersistentData();
        var state = data.getCompound(TAG);
        long now = actor.level().getGameTime();
        if ((!state.contains(LAST_STAND) || state.getLong(LAST_STAND) != now) && !spend(actor, LAST_STAND_COST)) return;
        data.getCompound(TAG).putLong(LAST_STAND, now);
        actor.recoverFromPreventedDeath();
        event.setCanceled(true);
    }

    private static boolean protects(PigmeeServerPlayer actor, DamageSource source) {
        if (actor.variant() != PigmeeVariant.HYPERDIMENSIONAL || actor.gameMode.getGameModeForPlayer() != GameType.SURVIVAL
                || actor.isRemoved() || actor.deathSettled() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        var manager = PigmeeWorkstationRuntime.existingManager(actor.server);
        return manager != null && manager.active(actor.getUUID()) == actor;
    }

    static float reserve(PigmeeServerPlayer actor) {
        var state = actor.getPersistentData().getCompound(TAG);
        if (!state.contains("Reserve")) return CAPACITY;
        float saved = state.getFloat("Reserve");
        if (!Float.isFinite(saved)) saved = 0;
        long elapsed = Math.max(0, actor.level().getGameTime() - state.getLong("UpdatedAt"));
        return (float) Math.min(CAPACITY, Math.clamp(saved, 0, CAPACITY) + elapsed / TICKS_PER_POINT);
    }

    private static final class LightningTech {
        static boolean hasMultidimensionalProtection(PigmeeServerPlayer actor) {
            for (var armor : actor.getArmorSlots()) {
                if (com.moakiee.ae2lt.celestweave.CelestweaveArmorState.isSubmoduleRuntimeActive(
                        armor, "multidimensional_protection")) return true;
            }
            return false;
        }
    }

    private static boolean spend(PigmeeServerPlayer actor, float amount) {
        float available = reserve(actor);
        if (!(amount > 0 && amount <= available)) return false;
        var data = actor.getPersistentData();
        CompoundTag state = data.getCompound(TAG);
        state.putFloat("Reserve", available - amount);
        state.putLong("UpdatedAt", actor.level().getGameTime());
        data.put(TAG, state);
        return true;
    }
}

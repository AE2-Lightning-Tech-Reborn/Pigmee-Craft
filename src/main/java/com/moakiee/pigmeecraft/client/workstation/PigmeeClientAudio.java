package com.moakiee.pigmeecraft.client.workstation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

/** Isolates remote and cross-dimension audio to the active actor context without swapping Minecraft.player. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeClientAudio {
    private PigmeeClientAudio() { }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPositionSound(PlayLevelSoundEvent.AtPosition event) {
        if (!(event.getLevel() instanceof ClientLevel level)) return;
        var sound = event.getSound();
        var pos = event.getPosition();
        if (suppressPosition(level, pos.x, pos.y, pos.z, sound == null ? null : sound.value(), event.getNewVolume())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntitySound(PlayLevelSoundEvent.AtEntity event) {
        if (!(event.getLevel() instanceof ClientLevel level)) return;
        var sound = event.getSound();
        if (suppressEntity(level, event.getEntity(), sound == null ? null : sound.value(), event.getNewVolume())) {
            event.setCanceled(true);
        }
    }

    public static boolean suppressBodyAmbient() {
        return PigmeeControlScreen.renderState() != null;
    }

    public static boolean suppressLevelEvent(ClientLevel level) {
        var detached = PigmeeControlScreen.dimensionLevel();
        return detached != null && level != detached;
    }

    public static boolean suppressPosition(ClientLevel level, double x, double y, double z, SoundEvent sound, float volume) {
        if (PigmeeControlScreen.renderState() == null) return false;
        var detached = PigmeeControlScreen.dimensionLevel();
        if (detached != null) return level != detached;
        var mc = Minecraft.getInstance();
        var subject = PigmeeControlScreen.renderView(mc.player);
        if (subject == null || subject == mc.player) return false;
        double range = Math.max(sound == null ? 16.0 : sound.getRange(volume), 16.0) + 8.0;
        return subject.distanceToSqr(x, y, z) > range * range;
    }

    public static boolean suppressEntity(ClientLevel level, Entity entity, SoundEvent sound, float volume) {
        if (entity == null) return suppressLevelEvent(level);
        return suppressPosition(level, entity.getX(), entity.getY(), entity.getZ(), sound, volume);
    }
}

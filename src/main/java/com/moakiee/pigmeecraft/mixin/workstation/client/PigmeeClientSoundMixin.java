package com.moakiee.pigmeecraft.mixin.workstation.client;

import com.moakiee.pigmeecraft.client.workstation.PigmeeClientAudio;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Filters client-local sounds and level events that bypass PlayLevelSoundEvent. */
@Mixin(ClientLevel.class)
public abstract class PigmeeClientSoundMixin {
    @Inject(method = "playLocalSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V",
            at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$filterLocalPositionSound(double x, double y, double z, SoundEvent sound,
            SoundSource source, float volume, float pitch, boolean distanceDelay, CallbackInfo ci) {
        if (PigmeeClientAudio.suppressPosition((ClientLevel) (Object) this, x, y, z, sound, volume)) ci.cancel();
    }

    @Inject(method = "playLocalSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$filterLocalEntitySound(Entity entity, SoundEvent sound, SoundSource source,
            float volume, float pitch, CallbackInfo ci) {
        if (PigmeeClientAudio.suppressEntity((ClientLevel) (Object) this, entity, sound, volume)) ci.cancel();
    }

    @Inject(method = "levelEvent", at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$filterDetachedLevelEvent(@Nullable Player player, int type, BlockPos pos, int data, CallbackInfo ci) {
        if (PigmeeClientAudio.suppressLevelEvent((ClientLevel) (Object) this)) ci.cancel();
    }
}

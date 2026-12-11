package com.moakiee.pigmeecraft.mixin.workstation.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.client.workstation.PigmeeClientAudio;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AmbientSoundHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keep the operator body's underwater/biome ambient loops from overriding an active proxy view. */
@Mixin(LocalPlayer.class)
public abstract class PigmeeClientAmbientSoundMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/sounds/AmbientSoundHandler;tick()V"))
    private void pigmeecraft$pauseBodyAmbient(AmbientSoundHandler handler, Operation<Void> original) {
        if (!PigmeeClientAudio.suppressBodyAmbient()) original.call(handler);
    }
}

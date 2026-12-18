package com.moakiee.pigmeecraft.mixin.client;

import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class PigmeeRenderCameraMixin {
    @Inject(method = "update", at = @At("HEAD"))
    private void pigmeecraft$pigmeeRenderSubject(DeltaTracker deltaTracker, CallbackInfo ci) {
        var client = Minecraft.getInstance();
        var body = client.getCameraEntity();
        if (body == null) body = client.player;
        var subject = PigmeeControlScreen.renderView(body);
        var camera = (Camera) (Object) this;
        if (subject != null && camera.entity() != subject) camera.setEntity(subject);
    }
}

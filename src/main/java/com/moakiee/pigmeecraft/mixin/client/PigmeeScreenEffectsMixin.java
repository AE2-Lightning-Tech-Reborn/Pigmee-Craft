package com.moakiee.pigmeecraft.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ScreenEffectRenderer.class)
public abstract class PigmeeScreenEffectsMixin {
    @WrapOperation(method = {"renderScreenEffect", "renderFluid"},
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;player:Lnet/minecraft/client/player/LocalPlayer;"))
    private static LocalPlayer pigmeecraft$screenSubject(Minecraft mc, Operation<LocalPlayer> original) {
        var state = PigmeeControlScreen.renderState(); var view = ((PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer();
        if (state != null && view != null && view.level() == mc.level && view.getUUID().equals(state.actor())) { view.update(state); return view; }
        return original.call(mc);
    }
}

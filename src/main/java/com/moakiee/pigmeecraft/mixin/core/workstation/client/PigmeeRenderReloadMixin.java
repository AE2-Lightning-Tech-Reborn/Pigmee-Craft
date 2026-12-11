package com.moakiee.pigmeecraft.mixin.core.workstation.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Redirects render section rebuild origin to the remote Pigmee actor when viewing through it. */
@Mixin(LevelRenderer.class)
public abstract class PigmeeRenderReloadMixin {
    @WrapOperation(method = "allChanged", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getCameraEntity()Lnet/minecraft/world/entity/Entity;"))
    private Entity pigmeecraft$rebuildRenderOrigin(Minecraft client, Operation<Entity> original) {
        return PigmeeControlScreen.renderView(original.call(client));
    }
}

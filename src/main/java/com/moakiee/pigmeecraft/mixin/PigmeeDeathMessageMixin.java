package com.moakiee.pigmeecraft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.workstation.PigmeeServerPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only proxy deaths use the workstation reporter; real player messages keep native rules. */
@Mixin(ServerPlayer.class)
public abstract class PigmeeDeathMessageMixin {
    @WrapOperation(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
    private Object pigmeecraft$oneProxyDeathMessage(GameRules rules, net.minecraft.world.level.gamerules.GameRule<?> key, Operation<Object> original) {
        if ((Object) this instanceof PigmeeServerPlayer && key == GameRules.SHOW_DEATH_MESSAGES) return false;
        return original.call(rules, key);
    }
}

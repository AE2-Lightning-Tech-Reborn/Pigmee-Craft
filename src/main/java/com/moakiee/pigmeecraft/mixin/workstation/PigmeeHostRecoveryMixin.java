package com.moakiee.pigmeecraft.mixin.workstation;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.workstation.PigmeeDeathRecovery;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.storage.WorldData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerList.class)
abstract class PigmeeHostRecoveryMixin {
    @WrapOperation(method = "load", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/WorldData;getLoadedPlayerTag()Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag pigmeecraft$loadCommittedRecovery(WorldData world, Operation<CompoundTag> original,
            ServerPlayer player) {
        return PigmeeDeathRecovery.selectHostSnapshot(player, original.call(world));
    }
}

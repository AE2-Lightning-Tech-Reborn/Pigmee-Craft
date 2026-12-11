package com.moakiee.pigmeecraft.mixin.workstation;

import com.moakiee.pigmeecraft.workstation.PigmeeControlLeases;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forward distant and cross-dimension world audio broadcasts to ready workstation controllers. */
@Mixin(PlayerList.class)
public abstract class PigmeeRemoteSoundBroadcastMixin {
    @Shadow @Final private MinecraftServer server;

    @Inject(method = "broadcast", at = @At("TAIL"))
    private void pigmeecraft$forwardRemoteAudio(@Nullable Player except, double x, double y, double z,
            double radius, ResourceKey<Level> dimension, Packet<?> packet, CallbackInfo ci) {
        PigmeeControlLeases.forwardBroadcast(this.server, except, x, y, z, radius, dimension, packet);
    }
}

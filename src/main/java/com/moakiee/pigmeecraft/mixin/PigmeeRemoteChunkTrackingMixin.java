package com.moakiee.pigmeecraft.mixin;

import com.moakiee.pigmeecraft.workstation.PigmeeRemoteView;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkMap.class)
public abstract class PigmeeRemoteChunkTrackingMixin {
    @Inject(method = "isChunkTracked", at = @At("RETURN"), cancellable = true)
    private void pigmeecraft$remoteWatch(ServerPlayer viewer, int x, int z, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && (PigmeeRemoteView.watches(viewer, x, z)
                || com.moakiee.pigmeecraft.workstation.PigmeeCrossDimensionView.watches(viewer, x, z))) cir.setReturnValue(true);
    }
    @Inject(method = "dropChunk", at = @At("HEAD"), cancellable = true)
    private static void pigmeecraft$retainRemoteChunk(ServerPlayer viewer, ChunkPos pos, CallbackInfo ci) {
        if (PigmeeRemoteView.retains(viewer, pos.x, pos.z)) ci.cancel();
    }
    @Inject(method = "markChunkPendingToSend(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/chunk/LevelChunk;)V",
            at = @At("HEAD"), cancellable = true)
    private static void pigmeecraft$installNativeChunk(ServerPlayer viewer, LevelChunk chunk, CallbackInfo ci) {
        var pos = chunk.getPos();
        if (PigmeeRemoteView.watches(viewer, pos.x, pos.z)) {
            // Already delivered through the supplemental view. Install the native copy without
            // a pending-send interval that would temporarily unpair the rendered actor.
            viewer.connection.send(chunk.getAuxLightManager(pos).sendLightDataTo(new ClientboundLevelChunkWithLightPacket(
                    chunk, viewer.serverLevel().getLightEngine(), null, null)));
            ci.cancel();
        }
    }
    @WrapOperation(method = "markChunkPendingToSend(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/chunk/LevelChunk;)V",
            at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/event/EventHooks;fireChunkWatch(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/server/level/ServerLevel;)V", remap = false))
    private static void pigmeecraft$handoffWatch(ServerPlayer viewer, LevelChunk chunk, ServerLevel level, Operation<Void> original) {
        if (!PigmeeRemoteView.retains(viewer, chunk.getPos().x, chunk.getPos().z)) original.call(viewer, chunk, level);
    }
}

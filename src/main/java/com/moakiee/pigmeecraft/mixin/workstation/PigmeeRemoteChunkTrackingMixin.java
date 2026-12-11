package com.moakiee.pigmeecraft.mixin.workstation;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.workstation.PigmeeCrossDimensionView;
import com.moakiee.pigmeecraft.workstation.PigmeeRemoteView;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.PlayerMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkMap.class)
public abstract class PigmeeRemoteChunkTrackingMixin {
    @Shadow @Final private PlayerMap playerMap;

    @ModifyReturnValue(method = "getPlayers", at = @At("RETURN"))
    private List<ServerPlayer> pigmeecraft$remoteWatch(List<ServerPlayer> players, ChunkPos pos, boolean boundaryOnly) {
        if (boundaryOnly) return players;
        List<ServerPlayer> extra = null;
        for (ServerPlayer viewer : playerMap.getPlayers(pos.toLong())) {
            if (!players.contains(viewer)
                    && (PigmeeRemoteView.watches(viewer, pos.x, pos.z) || PigmeeCrossDimensionView.watches(viewer, pos.x, pos.z))) {
                if (extra == null) extra = new ArrayList<>(players);
                extra.add(viewer);
            }
        }
        return extra == null ? players : extra;
    }

    @WrapOperation(method = "updateChunkTracking", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;untrackChunk(Lnet/minecraft/world/level/ChunkPos;)V"))
    private void pigmeecraft$retainRemoteChunk(ServerPlayer viewer, ChunkPos pos, Operation<Void> original) {
        if (!PigmeeRemoteView.retains(viewer, pos.x, pos.z)) original.call(viewer, pos);
    }

    @WrapOperation(method = "updateChunkTracking", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/event/ForgeEventFactory;fireChunkUnWatch(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/server/level/ServerLevel;)V",
            remap = false))
    private void pigmeecraft$retainRemoteUnwatch(ServerPlayer viewer, ChunkPos pos, ServerLevel level, Operation<Void> original) {
        if (!PigmeeRemoteView.retains(viewer, pos.x, pos.z)) original.call(viewer, pos, level);
    }

    @WrapOperation(method = "playerLoadedChunk", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/event/ForgeEventFactory;fireChunkWatch(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/server/level/ServerLevel;)V",
            remap = false))
    private void pigmeecraft$handoffWatch(ServerPlayer viewer, LevelChunk chunk, ServerLevel level, Operation<Void> original) {
        if (!PigmeeRemoteView.retains(viewer, chunk.getPos().x, chunk.getPos().z)) original.call(viewer, chunk, level);
    }
}

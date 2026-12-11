package com.moakiee.pigmeecraft.mixin.workstation.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.moakiee.pigmeecraft.client.workstation.PigmeeRemoteChunkAccess;
import com.moakiee.pigmeecraft.client.workstation.PigmeeRemoteChunkCache;
import java.util.function.Consumer;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientChunkCache.class)
public abstract class PigmeeClientChunkCacheMixin implements PigmeeRemoteChunkAccess {
    @Unique private PigmeeRemoteChunkCache pigmeecraft$remote;
    @Unique private int pigmeecraft$bodyX, pigmeecraft$bodyZ, pigmeecraft$bodyRadius;
    @Unique private final ThreadLocal<Boolean> pigmeecraft$nativeLookup = ThreadLocal.withInitial(() -> false);
    @Override public PigmeeRemoteChunkCache pigmeecraft$remoteChunks() { return pigmeecraft$remote; }
    @Override public LevelChunk pigmeecraft$nativeChunk(int x, int z) {
        boolean previous = pigmeecraft$nativeLookup.get();
        pigmeecraft$nativeLookup.set(true);
        try { return ((ClientChunkCache) (Object) this).getChunk(x, z, ChunkStatus.FULL, false); }
        finally { pigmeecraft$nativeLookup.set(previous); }
    }
    @Inject(method = "<init>", at = @At("TAIL"))
    private void pigmeecraft$init(ClientLevel level, int radius, CallbackInfo ci) {
        pigmeecraft$remote = new PigmeeRemoteChunkCache(level); pigmeecraft$bodyRadius = Math.max(2, radius) + 3;
    }
    @Inject(method = "updateViewCenter", at = @At("TAIL"))
    private void pigmeecraft$bodyCenter(int x, int z, CallbackInfo ci) { pigmeecraft$bodyX = x; pigmeecraft$bodyZ = z; }
    @Inject(method = "updateViewRadius", at = @At("TAIL"))
    private void pigmeecraft$bodyRadius(int radius, CallbackInfo ci) { pigmeecraft$bodyRadius = Math.max(2, radius) + 3; }

    @ModifyReturnValue(method = "getChunk(IILnet/minecraft/world/level/chunk/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/LevelChunk;", at = @At("RETURN"))
    private LevelChunk pigmeecraft$remoteFallback(LevelChunk chunk, int x, int z, ChunkStatus status, boolean required) {
        if (!pigmeecraft$nativeLookup.get() && (chunk == null || chunk instanceof EmptyLevelChunk)) {
            var remote = pigmeecraft$remote.get(x, z);
            if (remote != null) return remote;
        }
        return chunk;
    }

    @Inject(method = "replaceWithPacketData", at = @At("RETURN"))
    private void pigmeecraft$retainNativeData(int x, int z, FriendlyByteBuf buffer, CompoundTag heightmaps,
            Consumer<ClientboundLevelChunkPacketData.BlockEntityTagOutput> entities, CallbackInfoReturnable<LevelChunk> cir) {
        var chunk = cir.getReturnValue();
        if (chunk != null && pigmeecraft$remote.accepts(x, z)) pigmeecraft$remote.retain(chunk);
    }
    @Inject(method = "replaceWithPacketData", at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$remoteData(int x, int z, FriendlyByteBuf buffer, CompoundTag heightmaps,
            Consumer<ClientboundLevelChunkPacketData.BlockEntityTagOutput> entities, CallbackInfoReturnable<LevelChunk> cir) {
        if ((Math.abs((long)x - pigmeecraft$bodyX) > pigmeecraft$bodyRadius || Math.abs((long)z - pigmeecraft$bodyZ) > pigmeecraft$bodyRadius) && pigmeecraft$remote.accepts(x, z)) {
            cir.setReturnValue(pigmeecraft$remote.replace(x, z, buffer, heightmaps, entities));
        }
    }
    @Inject(method = "replaceBiomes", at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$remoteBiomes(int x, int z, FriendlyByteBuf buffer, CallbackInfo ci) {
        var chunk = pigmeecraft$remote.get(x, z);
        if (chunk != null && (Math.abs((long)x - pigmeecraft$bodyX) > pigmeecraft$bodyRadius || Math.abs((long)z - pigmeecraft$bodyZ) > pigmeecraft$bodyRadius)) {
            chunk.replaceBiomes(buffer); ci.cancel();
        }
    }
    @Inject(method = "drop", at = @At("HEAD"))
    private void pigmeecraft$remoteDrop(int x, int z, CallbackInfo ci) { pigmeecraft$remote.drop(new ChunkPos(x, z)); }

    @ModifyReturnValue(method = "getLoadedChunksCount", at = @At("RETURN"))
    private int pigmeecraft$count(int count) {
        return count + pigmeecraft$remote.exclusiveCount();
    }
}

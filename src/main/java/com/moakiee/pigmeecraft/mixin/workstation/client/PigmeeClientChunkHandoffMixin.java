package com.moakiee.pigmeecraft.mixin.workstation.client;

import com.moakiee.pigmeecraft.client.workstation.PigmeeRemoteChunkAccess;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A native ring eviction cannot unload a chunk still retained by the remote view. */
@Mixin(value = ClientLevel.class, priority = 1100)
public abstract class PigmeeClientChunkHandoffMixin {
    @Inject(method = "unload", at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$retainViewChunk(LevelChunk chunk, CallbackInfo ci) {
        var source = ((ClientLevel) (Object) this).getChunkSource();
        var remote = ((PigmeeRemoteChunkAccess) source).pigmeecraft$remoteChunks();
        if (remote != null && remote.retains(chunk)) ci.cancel();
    }
}

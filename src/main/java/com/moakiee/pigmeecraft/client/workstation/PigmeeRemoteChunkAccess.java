package com.moakiee.pigmeecraft.client.workstation;

public interface PigmeeRemoteChunkAccess {
    PigmeeRemoteChunkCache pigmeecraft$remoteChunks();
    net.minecraft.world.level.chunk.LevelChunk pigmeecraft$nativeChunk(int x, int z);
}

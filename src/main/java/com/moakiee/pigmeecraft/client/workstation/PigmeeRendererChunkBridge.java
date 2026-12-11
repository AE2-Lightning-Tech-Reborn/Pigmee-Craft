package com.moakiee.pigmeecraft.client.workstation;

import java.lang.reflect.Method;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.fml.ModList;

/** Publish custom-cache chunk data to renderers whose native cache return hook is bypassed. */
final class PigmeeRendererChunkBridge {
    private record Access(Method tracker, Method loaded) {
        void publish(ClientLevel level, int x, int z) {
            try { loaded.invoke(tracker.invoke(null, level), x, z, 1); }
            catch (ReflectiveOperationException failure) { throw new IllegalStateException("Cannot notify workstation renderer of chunk data", failure); }
        }
    }
    private static final Access ACCESS = discover();
    private static Access discover() {
        String prefix;
        if (ModList.get().isLoaded("sodium")) prefix = "net.caffeinemc.mods.sodium.client.render.chunk.map.";
        else if (ModList.get().isLoaded("embeddium")) prefix = "org.embeddedt.embeddium.impl.render.chunk.map.";
        else return null;
        try {
            var holder = Class.forName(prefix + "ChunkTrackerHolder");
            var tracker = Class.forName(prefix + "ChunkTracker");
            return new Access(holder.getMethod("get", ClientLevel.class), tracker.getMethod("onChunkStatusAdded", int.class, int.class, int.class));
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException("Unsupported workstation renderer chunk tracker", failure); }
    }
    static void loaded(ClientLevel level, int x, int z) {
        if (ACCESS != null) ACCESS.publish(level, x, z);
    }
    private PigmeeRendererChunkBridge() { }
}

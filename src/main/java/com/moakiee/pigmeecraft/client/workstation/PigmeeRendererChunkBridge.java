package com.moakiee.pigmeecraft.client.workstation;

import java.lang.reflect.Method;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.fml.ModList;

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
        String[] prefixes;
        if (ModList.get().isLoaded("embeddium") || ModList.get().isLoaded("rubidium") || ModList.get().isLoaded("sodium")) {
            prefixes = new String[] {
                    "org.embeddedt.embeddium.impl.render.chunk.map.",
                    "me.jellysquid.mods.sodium.client.render.chunk.map.",
                    "net.caffeinemc.mods.sodium.client.render.chunk.map."
            };
        } else {
            return null;
        }
        for (String prefix : prefixes) {
            try {
                var holder = Class.forName(prefix + "ChunkTrackerHolder");
                var tracker = Class.forName(prefix + "ChunkTracker");
                return new Access(holder.getMethod("get", ClientLevel.class), tracker.getMethod("onChunkStatusAdded", int.class, int.class, int.class));
            } catch (ReflectiveOperationException ignored) { }
        }
        return null;
    }
    static void loaded(ClientLevel level, int x, int z) {
        if (ACCESS != null) ACCESS.publish(level, x, z);
    }
    private PigmeeRendererChunkBridge() { }
}

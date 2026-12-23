package com.moakiee.pigmeecraft.dimension;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.mixin.PigmeeDimensionServerAccessor;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(modid = PigmeeCraft.MODID)
public final class PigmeeDimensions {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath("pigmeecraft", "pigmee");
    public static final long FIXED_TIME = 6000L;
    public static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, PigmeeCraft.MODID);
    static { GENERATORS.register("pigmee", () -> PigmeeChunkGenerator.CODEC); }


    private PigmeeDimensions() {}

    public static ResourceKey<Level> key(int id) {
        return ResourceKey.create(Registries.DIMENSION,
                Identifier.fromNamespaceAndPath("pigmeecraft", "pigmee/" + id));
    }

    public static boolean isPigmee(Level level) {
        return level.dimension().identifier().getNamespace().equals("pigmeecraft")
                && level.dimension().identifier().getPath().startsWith("pigmee/");
    }

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        // Restore identities before players log in; no chunks are force-loaded.
        for (var entry : PigmeeDimensionData.get(event.getServer()).entries()) {
            if (entry.generated()) getOrCreate(event.getServer(), entry);
        }
    }

    @SuppressWarnings("deprecation")
    public static ServerLevel getOrCreate(MinecraftServer server, PigmeeDimensionData.Entry entry) {
        if (!server.isSameThread()) throw new IllegalStateException("Dimension creation must run on the server thread");
        var key = key(entry.id());
        var existing = server.getLevel(key);
        if (existing != null) return existing;
        var registries = server.registryAccess();
        var type = registries.lookupOrThrow(Registries.DIMENSION_TYPE)
                .getOrThrow(ResourceKey.create(Registries.DIMENSION_TYPE, TYPE));
        var biome = registries.lookupOrThrow(Registries.BIOME)
                .getOrThrow(ResourceKey.create(Registries.BIOME, TYPE));
        var generator = new PigmeeChunkGenerator(biome, entry.even(), entry.palette().frame(), entry.palette().center(), entry.palette().cells());
        var accessor = (PigmeeDimensionServerAccessor) server;
        var levelData = new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData());
        var level = new ServerLevel(server, accessor.pigmeecraft$pigmeeExecutor(), accessor.pigmeecraft$pigmeeStorageSource(),
                levelData, key, new LevelStem(type, generator), false,
                BiomeManager.obfuscateSeed(server.getWorldGenSettings().options().seed()), List.of(), false);
        level.getDataStorage().set(net.minecraft.world.level.border.WorldBorder.TYPE, server.overworld().getWorldBorder());
        server.forgeGetWorldMap().put(key, level);
        server.markWorldsDirty();
        PigmeeDimensionData.get(server).markGenerated(entry);
        NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
        return level;
    }
}

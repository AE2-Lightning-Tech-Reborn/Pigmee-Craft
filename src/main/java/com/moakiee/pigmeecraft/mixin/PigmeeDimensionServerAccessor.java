package com.moakiee.pigmeecraft.mixin;

import java.util.Map;
import java.util.concurrent.Executor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MinecraftServer.class)
public interface PigmeeDimensionServerAccessor {
    @Accessor("levels")
    Map<ResourceKey<Level>, ServerLevel> pigmeecraft$levels();

    @Accessor("storageSource") LevelStorageSource.LevelStorageAccess pigmeecraft$pigmeeStorageSource();
    @Accessor("executor") Executor pigmeecraft$pigmeeExecutor();
}

package com.moakiee.pigmeecraft.util;

import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Minimal bridges between Pigmee Craft's existing NBT/BE layout and Minecraft value I/O. */
public final class PigmeeValueIo {
    private PigmeeValueIo() {}

    public static <T extends BlockEntity> BlockEntityType<T> blockEntityType(
            BlockEntityType.BlockEntitySupplier<T> factory, Block... validBlocks) {
        return new BlockEntityType<>(factory, Set.of(validBlocks));
    }

    public static CompoundTag readableTag(ValueInput input) {
        return input.read(MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
    }

    public static CompoundTag writableTag(ValueOutput output) {
        if (output instanceof TagValueOutput tagOutput) {
            return tagOutput.buildResult();
        }
        throw new IllegalArgumentException("Unsupported ValueOutput: " + output.getClass().getName());
    }

    public static ValueInput input(CompoundTag tag, HolderLookup.Provider registries) {
        return TagValueInput.create(ProblemReporter.DISCARDING, registries, tag);
    }

    public static CompoundTag saveEntity(net.minecraft.world.entity.Entity entity) {
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        return output.buildResult();
    }

    public static <T extends net.minecraft.world.level.saveddata.SavedData> T loadLegacySavedData(
            net.minecraft.server.level.ServerLevel level, String name, java.util.function.Supplier<T> factory,
            java.util.function.BiFunction<CompoundTag, HolderLookup.Provider, T> loader) {
        var file = level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                .resolve("data").resolve(name + ".dat");
        if (!java.nio.file.Files.exists(file)) return factory.get();
        try {
            var tag = net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            var data = loader.apply(tag.getCompoundOrEmpty("data"), level.registryAccess());
            data.setDirty();
            return data;
        } catch (java.io.IOException failure) {
            throw new java.io.UncheckedIOException("Cannot migrate saved data " + name, failure);
        }
    }
}

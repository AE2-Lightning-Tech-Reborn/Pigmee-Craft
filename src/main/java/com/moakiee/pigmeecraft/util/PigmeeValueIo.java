package com.moakiee.pigmeecraft.util;

import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Minimal bridges between Pigmee Craft's existing NBT/BE layout and Minecraft 26.1 APIs. */
public final class PigmeeValueIo {
    private PigmeeValueIo() {}

    @SafeVarargs
    public static <T extends BlockEntity> BlockEntityType<T> blockEntityType(
            BlockEntityType.BlockEntitySupplier<T> factory, Block... validBlocks) {
        return new BlockEntityType<>(factory, Set.of(validBlocks));
    }

    public static CompoundTag readableTag(ValueInput input) {
        if (input instanceof TagValueInput tagInput) {
            return tagInput.input.copy();
        }
        throw new IllegalArgumentException("Unsupported ValueInput: " + input.getClass().getName());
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

    public static ValueOutput output(CompoundTag tag, HolderLookup.Provider registries) {
        return new TagValueOutput(ProblemReporter.DISCARDING,
                registries.createSerializationContext(NbtOps.INSTANCE), tag);
    }
}

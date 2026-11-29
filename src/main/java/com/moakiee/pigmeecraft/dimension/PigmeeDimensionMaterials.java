package com.moakiee.pigmeecraft.dimension;

import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class PigmeeDimensionMaterials {
    private static volatile List<Block> cachedAll;
    private static volatile Set<Block> cachedSet;

    private PigmeeDimensionMaterials() {}

    public static boolean accepts(Block block) {
        if (block == null) return false;
        var set = cachedSet;
        if (set == null) {
            set = Set.copyOf(all());
            cachedSet = set;
        }
        return set.contains(block);
    }

    public static List<Block> all() {
        var list = cachedAll;
        if (list != null) return list;
        var result = new ArrayList<Block>();
        result.add(PigmeeBlocks.PIGMEE_BUILDING_BLOCK.get());
        for (var color : DyeColor.values()) {
            result.add(PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(color).get());
            result.add(PigmeeBlocks.PIGMEE_FRAMED_BUILDING_PANELS.get(color).get());
        }
        list = List.copyOf(result);
        cachedAll = list;
        cachedSet = new HashSet<>(list);
        return list;
    }

    public static BlockState floor() {
        return PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.WHITE).get().defaultBlockState();
    }

    public static BlockState defaultFrame() {
        return PigmeeBlocks.PIGMEE_FRAMED_BUILDING_PANELS.get(DyeColor.CYAN).get().defaultBlockState();
    }

    public static BlockState defaultCenter() {
        return PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.PINK).get().defaultBlockState();
    }

    public static ResourceLocation id(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock());
    }

    public static BlockState resolve(String id, BlockState fallback) {
        var key = ResourceLocation.tryParse(id);
        var block = key == null ? null : BuiltInRegistries.BLOCK.get(key);
        return accepts(block) ? block.defaultBlockState() : fallback;
    }
}

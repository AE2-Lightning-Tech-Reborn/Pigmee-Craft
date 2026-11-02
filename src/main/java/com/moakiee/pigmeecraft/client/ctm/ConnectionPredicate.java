package com.moakiee.pigmeecraft.client.ctm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Decides whether neighbouring blocks share a connected-texture border. */
@FunctionalInterface
public interface ConnectionPredicate {

    /** Whether the neighbour in {@code dir} connects to this block. */
    default boolean connects(BlockAndTintGetter level, BlockPos pos, BlockState self, Direction dir) {
        return connects(level, pos, self, pos.relative(dir));
    }

    /** Whether the block at an arbitrary neighbour position connects to this block. */
    boolean connects(BlockAndTintGetter level, BlockPos pos, BlockState self, BlockPos neighbourPos);
}

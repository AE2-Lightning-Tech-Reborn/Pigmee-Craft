package com.moakiee.pigmeecraft.client.ctm;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Decides whether a neighbour joins a connected-texture surface. */
@FunctionalInterface
public interface ConnectionPredicate {
    boolean connects(BlockAndTintGetter level, BlockPos pos, BlockState self, BlockPos neighbourPos);

    default boolean connects(BlockAndTintGetter level, BlockPos pos, BlockState self, Direction dir) {
        return connects(level, pos, self, pos.relative(dir));
    }
}

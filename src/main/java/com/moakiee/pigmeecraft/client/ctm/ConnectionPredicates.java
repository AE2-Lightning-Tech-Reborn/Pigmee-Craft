package com.moakiee.pigmeecraft.client.ctm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

public final class ConnectionPredicates {
    /** Generic: always active, connects to any adjacent block of the same type. */
    public static final ConnectionPredicate SAME_BLOCK = new ConnectionPredicate() {
        @Override
        public boolean isActive(BlockAndTintGetter level, BlockPos pos, BlockState self) {
            return true;
        }

        @Override
        public boolean connects(BlockAndTintGetter level, BlockPos pos, BlockState self, Direction dir) {
            return level.getBlockState(pos.relative(dir)).is(self.getBlock());
        }

        @Override
        public boolean connects(BlockAndTintGetter level, BlockPos pos, BlockState self, BlockPos neighbourPos) {
            return level.getBlockState(neighbourPos).is(self.getBlock());
        }
    };

    /** Half-slabs only join coplanar neighbours; separated upper/lower surfaces keep their borders. */
    public static final ConnectionPredicate SAME_SLAB = new ConnectionPredicate() {
        @Override
        public boolean isActive(BlockAndTintGetter level, BlockPos pos, BlockState self) {
            return true;
        }

        @Override
        public boolean connects(BlockAndTintGetter level, BlockPos pos, BlockState self, Direction dir) {
            return connects(level, pos, self, pos.relative(dir));
        }

        @Override
        public boolean connects(BlockAndTintGetter level, BlockPos pos, BlockState self, BlockPos neighbourPos) {
            var type = self.getValue(SlabBlock.TYPE);
            if (type != SlabType.DOUBLE
                    && neighbourPos.getY() != pos.getY()) return false;
            var neighbour = level.getBlockState(neighbourPos);
            return neighbour.is(self.getBlock()) && neighbour.getValue(SlabBlock.TYPE) == type;
        }
    };


    private ConnectionPredicates() {}
    public static ConnectionPredicate get(ResourceLocation id) {
        if (id.equals(com.moakiee.pigmeecraft.PigmeeCraft.id("same_block"))) return SAME_BLOCK;
        throw new IllegalArgumentException("Unknown Pigmee connection predicate: " + id);
    }
}

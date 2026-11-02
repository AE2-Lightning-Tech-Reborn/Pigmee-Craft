package com.moakiee.pigmeecraft.client.ctm;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;

public final class ConnectionPredicates {
    public static final ConnectionPredicate SAME_BLOCK = (level, pos, self, neighbourPos) ->
            level.getBlockState(neighbourPos).is(self.getBlock());

    /** Half-slabs only join coplanar neighbours; separated upper/lower surfaces keep their borders. */
    public static final ConnectionPredicate SAME_SLAB = (level, pos, self, neighbourPos) -> {
        var type = self.getValue(SlabBlock.TYPE);
        if (type != SlabType.DOUBLE && neighbourPos.getY() != pos.getY()) return false;
        var neighbour = level.getBlockState(neighbourPos);
        return neighbour.is(self.getBlock()) && neighbour.getValue(SlabBlock.TYPE) == type;
    };

    private ConnectionPredicates() {}
    public static ConnectionPredicate get(ResourceLocation id) {
        if (id.equals(com.moakiee.pigmeecraft.PigmeeCraft.id("same_block"))) return SAME_BLOCK;
        throw new IllegalArgumentException("Unknown Pigmee connection predicate: " + id);
    }
}

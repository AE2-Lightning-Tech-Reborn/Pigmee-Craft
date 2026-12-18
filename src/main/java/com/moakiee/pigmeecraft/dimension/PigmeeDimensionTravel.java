package com.moakiee.pigmeecraft.dimension;

import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

public final class PigmeeDimensionTravel {
    private static final String RETURN = "pigmeecraft_pigmee_return";
    private PigmeeDimensionTravel() {}

    public static boolean enter(ServerPlayer player, int id) {
        var entry = PigmeeDimensionData.get(player.level().getServer()).find(id);
        if (entry == null || !entry.access().getPlayerAccess(player).canUse()) {
            message(player, "no_access");
            return false;
        }
        var target = PigmeeDimensions.getOrCreate(player.level().getServer(), entry);
        var feet = findSafe(target, new BlockPos(8, PigmeeDimensionLayout.SPAWN_Y, 8));
        if (feet == null || !ensureReturnBlock(target, feet)) {
            message(player, "no_space");
            return false;
        }
        CompoundTag origin = null;
        if (!PigmeeDimensions.isPigmee(player.level())) {
            origin = new CompoundTag();
            origin.putString("Dimension", player.level().dimension().identifier().toString());
            origin.putLong("Pos", player.blockPosition().asLong());
            origin.putFloat("Yaw", player.getYRot());
            origin.putFloat("Pitch", player.getXRot());
        }
        var expected = target.dimension();
        player.closeContainer();
        player.teleportTo(target, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, java.util.Set.of(), player.getYRot(), player.getXRot(), false);
        if (!player.level().dimension().equals(expected)) return false;
        if (origin != null) player.getPersistentData().put(RETURN, origin);
        player.fallDistance = 0;
        return true;
    }

    public static boolean leave(ServerPlayer player) {
        if (!PigmeeDimensions.isPigmee(player.level())) return false;
        var origin = player.getPersistentData().getCompoundOrEmpty(RETURN);
        var resource = Identifier.tryParse(origin.getStringOr("Dimension", ""));
        ServerLevel target = resource == null ? null : player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, resource));
        BlockPos desired;
        if (target == null || PigmeeDimensions.isPigmee(target)) {
            target = player.level().getServer().overworld();
            desired = target.getRespawnData().pos();
        } else desired = BlockPos.of(origin.getLongOr("Pos", 0L));
        var feet = findSafe(target, desired);
        if (feet == null) {
            message(player, "no_space");
            return false;
        }
        player.closeContainer();
        player.teleportTo(target, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5,
                java.util.Set.of(), origin.getFloatOr("Yaw", 0F), origin.getFloatOr("Pitch", 0F), false);
        if (player.level() != target) return false;
        player.getPersistentData().remove(RETURN);
        player.fallDistance = 0;
        return true;
    }

    public static BlockPos findSafe(ServerLevel level, BlockPos requested) {
        for (int radius = 0; radius <= 8; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = requested.getX() + dx, z = requested.getZ() + dz;
                    for (int dy : new int[] {0, 1, -1, 2, -2}) {
                        var feet = new BlockPos(x, requested.getY() + dy, z);
                        if (safe(level, feet)) return feet;
                    }
                    var feet = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                    if (safe(level, feet)) return feet;
                }
            }
        }
        return null;
    }

    private static boolean safe(ServerLevel level, BlockPos feet) {
        if (feet.getY() <= level.getMinY() || feet.getY() + 2 >= level.getMaxY() + 1
                || !level.getWorldBorder().isWithinBounds(feet)) return false;
        var below = level.getBlockState(feet.below());
        if (!below.isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                || below.is(Blocks.MAGMA_BLOCK) || below.is(Blocks.CAMPFIRE) || below.is(Blocks.SOUL_CAMPFIRE)
                || !below.getFluidState().isEmpty()) return false;
        var box = new AABB(feet.getX() + .2, feet.getY(), feet.getZ() + .2,
                feet.getX() + .8, feet.getY() + 1.8, feet.getZ() + .8);
        return level.noCollision(box) && level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir();
    }

    private static boolean ensureReturnBlock(ServerLevel level, BlockPos feet) {
        // Reuse an existing return point, never replace player construction.
        for (var pos : BlockPos.betweenClosed(feet.offset(-3, -1, -3), feet.offset(3, 1, 3))) {
            if (level.getBlockState(pos).is(PigmeeBlocks.PIGMEE_DIMENSION_RETURN.get())) return true;
        }
        for (var offset : new BlockPos[] {new BlockPos(2, 0, 0), new BlockPos(-2, 0, 0),
                new BlockPos(0, 0, 2), new BlockPos(0, 0, -2)}) {
            var pos = feet.offset(offset);
            if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                    && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)) {
                level.setBlockAndUpdate(pos, PigmeeBlocks.PIGMEE_DIMENSION_RETURN.get().defaultBlockState());
                return true;
            }
        }
        return false;
    }

    public static void message(ServerPlayer player, String key) {
        player.sendSystemMessage(Component.translatable("gui.pigmeecraft.pigmee_dimension." + key));
    }
}

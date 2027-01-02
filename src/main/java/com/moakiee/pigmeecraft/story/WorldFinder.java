package com.moakiee.pigmeecraft.story;

import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.config.PigmeeCommonConfig.WorldMode;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.story.StoryPackets.Search;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

public final class WorldFinder {
    private record Target(ResourceKey<Level> dimension, BlockPos pos, int expires, Search kind, ResourceLocation id) {}
    private static final Map<UUID, Target> TARGETS = new HashMap<>();
    private static final Map<UUID, Integer> NEXT_SEARCH = new HashMap<>();
    private WorldFinder() {}

    static void onLogout(UUID playerId) {
        TARGETS.remove(playerId);
    }

    static void onServerStopped() {
        TARGETS.clear();
        NEXT_SEARCH.clear();
    }

    // Keep the cooldown across reconnects to the same server. Its tick clock ends at shutdown.
    static boolean tryStartSearch(UUID playerId, int now) {
        if (now < NEXT_SEARCH.getOrDefault(playerId, 0)) return false;
        NEXT_SEARCH.put(playerId, now + 100);
        return true;
    }

    private static boolean holding(ServerPlayer p) {
        return !(p instanceof FakePlayer) && p.isAlive() && !p.isSpectator()
                && p.isHolding(PigmeeFumos.WORLD_PIGMEE_ITEM.get());
    }

    private static boolean hasValidTarget(ServerPlayer p, int now) {
        var target = TARGETS.get(p.getUUID());
        return target != null && target.expires >= now
                && target.dimension.equals(p.serverLevel().dimension())
                && p.serverLevel().getWorldBorder().isWithinBounds(target.pos);
    }

    private static Component targetLabel(Search kind, ResourceLocation id) {
        if (kind == Search.BIOME) {
            return Component.translatableWithFallback(id.toLanguageKey("biome"), id.toString());
        }
        if ("minecraft".equals(id.getNamespace())) {
            return Component.translatableWithFallback("story.pigmeecraft.structure." + id.getPath(), id.toString());
        }
        return Component.translatableWithFallback(id.toLanguageKey("structure"), id.toString());
    }

    public static void open(ServerPlayer p) {
        if (!holding(p)) return;
        TARGETS.remove(p.getUUID());
        var mode = PigmeeCommonConfig.worldMode();
        if (mode == WorldMode.DISABLED) {
            StoryPackets.send(p, StoryPackets.View.FIREWORK, new CompoundTag());
            p.displayClientMessage(Component.translatable("story.pigmeecraft.disabled"), true);
            return;
        }
        ServerLevel level = p.serverLevel();
        var chunks = level.getChunkSource();
        var biomes = new ListTag();
        var structures = new ListTag();
        chunks.getGenerator().getBiomeSource().possibleBiomes().forEach(
                biome -> biome.unwrapKey().ifPresent(key -> biomes.add(StringTag.valueOf(key.location().toString()))));
        if (level.getServer().getWorldData().worldGenOptions().generateStructures()) {
            var state = chunks.getGeneratorState();
            level.registryAccess().registryOrThrow(Registries.STRUCTURE).holders()
                    .filter(h -> !state.getPlacementsForStructure(h).isEmpty())
                    .forEach(h -> structures.add(StringTag.valueOf(h.key().location().toString())));
        }
        var tag = new CompoundTag();
        tag.put("Biomes", biomes);
        tag.put("Structures", structures);
        tag.putBoolean("Teleport", mode == WorldMode.FULL);
        StoryPackets.send(p, StoryPackets.View.FINDER, tag);
    }

    static void handle(ServerPlayer p, StoryPackets.Request req) {
        if (!holding(p)) return;
        UUID uid = p.getUUID();
        int now = p.server.getTickCount();
        var mode = PigmeeCommonConfig.worldMode();
        if (mode == WorldMode.DISABLED) {
            TARGETS.remove(uid);
            report(p, "disabled", null, -1, false);
            return;
        }
        ServerLevel level = p.serverLevel();
        if (req.search() == Search.TELEPORT) {
            var target = TARGETS.remove(uid);
            if (mode != WorldMode.FULL || target == null || target.expires < now
                    || !target.dimension.equals(level.dimension()) || !level.getWorldBorder().isWithinBounds(target.pos)
                    || p.isPassenger() || p.isSleeping()) {
                report(p, "expired", null, -1, false);
                return;
            }
            BlockPos feet = target.kind == Search.BIOME ? landing(level, target.pos, target.id)
                    : structureLanding(level, target.pos, target.id);
            if (feet == null) {
                report(p, "unsafe", null, -1, false);
                return;
            }
            p.teleportTo(level, feet.getX() + .5, feet.getY(), feet.getZ() + .5, p.getYRot(), p.getXRot());
            p.fallDistance = 0;
            level.playSound(null, feet, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.85F, 1.05F);
            p.displayClientMessage(Component.translatable("story.pigmeecraft.chatArrived",
                    targetLabel(target.kind, target.id), feet.getX(), feet.getY(), feet.getZ())
                    .withStyle(ChatFormatting.LIGHT_PURPLE), false);
            report(p, "arrived", feet, 0, false);
            return;
        }
        if (!tryStartSearch(uid, now)) {
            boolean keepTeleport = mode == WorldMode.FULL && hasValidTarget(p, now);
            report(p, "cooldown", null, -1, keepTeleport);
            return;
        }
        TARGETS.remove(uid);
        var id = ResourceLocation.tryParse(req.id());
        BlockPos result = id == null ? null : locate(level, p.blockPosition(), req.search(), id);
        if (result == null || !level.getWorldBorder().isWithinBounds(result)) {
            report(p, "missing", null, -1, false);
            return;
        }
        int dist = (int) Math.round(Math.hypot(result.getX() - p.getX(), result.getZ() - p.getZ()));
        if (mode == WorldMode.FULL) {
            TARGETS.put(uid, new Target(level.dimension(), result.immutable(), now + 1200, req.search(), id));
        }
        Component label = targetLabel(req.search(), id);
        Component chat = req.search() == Search.STRUCTURE
                ? Component.translatable("story.pigmeecraft.chatStructure", label, result.getX(), result.getZ(), dist)
                : Component.translatable("story.pigmeecraft.chatBiome", label, result.getX(), result.getY(), result.getZ(), dist);
        p.displayClientMessage(chat.copy().withStyle(ChatFormatting.AQUA), false);
        report(p, req.search() == Search.STRUCTURE ? "structureFound" : "found", result, dist, mode == WorldMode.FULL);
    }

    private static void report(ServerPlayer p, String key, @Nullable BlockPos position, int dist, boolean canTeleport) {
        var tag = new CompoundTag();
        tag.putString("Status", key);
        if (position != null) tag.putLong("Pos", position.asLong());
        if (dist >= 0) tag.putInt("Dist", dist);
        tag.putBoolean("Teleport", canTeleport);
        if (canTeleport) {
            var target = TARGETS.get(p.getUUID());
            if (target != null) tag.putString("TargetId", target.id.toString());
        }
        StoryPackets.send(p, StoryPackets.View.RESULT, tag);
    }

    @Nullable
    static BlockPos locate(ServerLevel level, BlockPos origin, Search type, ResourceLocation id) {
        var chunks = level.getChunkSource();
        if (type == Search.BIOME) {
            var key = ResourceKey.create(Registries.BIOME, id);
            if (chunks.getGenerator().getBiomeSource().possibleBiomes().stream().noneMatch(h -> h.is(key))) return null;
            if (level.getBiome(origin).is(key)) return origin;
            var found = level.findClosestBiome3d(h -> h.is(key), origin, 6400, 32, 64);
            return found == null ? null : found.getFirst();
        }
        if (type != Search.STRUCTURE || !level.getServer().getWorldData().worldGenOptions().generateStructures()) return null;
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(ResourceKey.create(Registries.STRUCTURE, id));
        if (structure.isEmpty() || chunks.getGeneratorState().getPlacementsForStructure(structure.get()).isEmpty()) return null;
        var found = chunks.getGenerator().findNearestMapStructure(level, HolderSet.direct(structure.get()), origin, 32, false);
        return found == null ? null : found.getFirst();
    }

    // Vanilla structure locate positions often have a placeholder Y. Try the first
    // generated piece so that a stronghold or ancient city leads underground.
    @Nullable
    private static BlockPos structureLanding(ServerLevel level, BlockPos target, ResourceLocation id) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
        if (structure == null) return null;
        var start = level.getChunkAt(target).getStartForStructure(structure);
        if (start != null && start.isValid() && !start.getPieces().isEmpty()) {
            var bounds = start.getPieces().get(0).getBoundingBox();
            var center = bounds.getCenter();
            if (level.getWorldBorder().isWithinBounds(center)) {
                var nearPiece = landing(level, center, null, bounds.minY() - 2, bounds.maxY() + 2);
                if (nearPiece != null) return nearPiece;
            }
        }
        return landing(level, target, null);
    }

    /** Prefer the matching cave for underground biomes. Never land on the Nether roof. */
    @Nullable
    static BlockPos landing(ServerLevel level, BlockPos target, @Nullable ResourceLocation biome) {
        if (biome == null) target = target.atY(level.getMaxBuildHeight() - 2);
        return landing(level, target, biome, level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 2);
    }

    private static boolean isSafeSpace(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir()) return true;
        if (!state.getFluidState().isEmpty()) return false;
        if (!state.getCollisionShape(level, pos).isEmpty()) return false;
        return !state.is(Blocks.FIRE) && !state.is(Blocks.SOUL_FIRE)
                && !state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.WITHER_ROSE)
                && !state.is(Blocks.COBWEB) && !state.is(Blocks.POWDER_SNOW)
                && !state.is(Blocks.POINTED_DRIPSTONE) && !state.is(Blocks.CACTUS)
                && !state.is(Blocks.NETHER_PORTAL) && !state.is(Blocks.END_PORTAL);
    }

    private static boolean isSafeFloor(ServerLevel level, BlockPos floor, BlockState block) {
        return block.isFaceSturdy(level, floor, Direction.UP) && block.getFluidState().isEmpty()
                && !block.is(Blocks.MAGMA_BLOCK) && !block.is(Blocks.CAMPFIRE) && !block.is(Blocks.SOUL_CAMPFIRE)
                && !block.is(Blocks.CACTUS) && !block.is(Blocks.POWDER_SNOW)
                && !block.is(Blocks.POINTED_DRIPSTONE) && !block.is(Blocks.WITHER_ROSE);
    }

    @Nullable
    private static BlockPos landing(ServerLevel level, BlockPos target, @Nullable ResourceLocation biome,
            int minY, int maxY) {
        int top = Math.min(level.getMaxBuildHeight() - 2, maxY);
        if (level.dimensionType().hasCeiling()) {
            top = Math.min(top, level.getMinBuildHeight() + level.dimensionType().logicalHeight() - 2);
        }
        var key = biome == null ? null : ResourceKey.create(Registries.BIOME, biome);
        BlockPos surfaceWater = null;
        for (BlockPos column : BlockPos.spiralAround(target, 6, Direction.EAST, Direction.SOUTH)) {
            if (!level.getWorldBorder().isWithinBounds(column)) continue;
            // Level.getHeight returns minBuildHeight for an unloaded chunk. Only the
            // confirmed travel path may generate the destination and its adjacent columns.
            var chunk = level.getChunkAt(column);
            int high = Math.min(top, 1 + chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    column.getX() & 15, column.getZ() & 15));
            int low = Math.max(level.getMinBuildHeight() + 1, minY);
            if (high < low) continue;
            int start = net.minecraft.util.Mth.clamp(target.getY(), low, high);
            for (int i = 0; i <= 2 * Math.max(high - start, start - low); i++) {
                int y = start + (i % 2 == 0 ? i / 2 : -(i + 1) / 2);
                if (y < low || y > high) continue;
                var feet = new BlockPos(column.getX(), y, column.getZ());
                var floor = feet.below();
                var block = chunk.getBlockState(floor);
                if (block.isAir()
                        || !isSafeSpace(level, feet, chunk.getBlockState(feet))
                        || !isSafeSpace(level, feet.above(), chunk.getBlockState(feet.above()))) continue;
                if (key != null && !level.getBiome(feet).is(key)) continue;
                var box = new AABB(feet.getX() + .2, y, feet.getZ() + .2, feet.getX() + .8, y + 1.8, feet.getZ() + .8);
                if (!level.noCollision(box)) continue;
                if (block.is(Blocks.WATER) && block.getFluidState().isSource() && y == high) {
                    if (surfaceWater == null) surfaceWater = feet;
                    break;
                }
                if (isSafeFloor(level, floor, block)) return feet;
            }
        }
        return surfaceWater;
    }
}

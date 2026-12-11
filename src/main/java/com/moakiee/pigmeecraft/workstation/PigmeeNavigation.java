package com.moakiee.pigmeecraft.workstation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/** Bounded ground A*: loaded collision geometry, one-block steps and native player movement. */
final class PigmeeNavigation {
    private record Node(BlockPos pos, int cost, int score) {}
    final UUID id = UUID.randomUUID();
    final BlockPos target;
    private PigmeeServerPlayer actor;
    private final int started;
    private PriorityQueue<Node> open = new PriorityQueue<>(java.util.Comparator.comparingInt(Node::score));
    private Map<BlockPos, Integer> costs = new HashMap<>();
    private Map<BlockPos, BlockPos> parents = new HashMap<>();
    private Set<BlockPos> visited = new HashSet<>();
    private List<BlockPos> route;
    private int next, stalled, elapsed;
    private double lastDistance = Double.POSITIVE_INFINITY;
    private String state = "PLANNING";
    private boolean unloaded;
    PigmeeNavigation(PigmeeServerPlayer actor, BlockPos target) {
        this.actor = actor; this.target = target.immutable(); started = actor.server.getTickCount();
        int availability = walkable(target);
        if (availability != 1) { finish(availability == 2 ? "UNLOADED_TARGET" : "NO_PATH"); return; }
        var start = actor.blockPosition(); costs.put(start, 0); open.add(new Node(start, 0, distance(start, target)));
    }
    String state() { return state; }
    int elapsed() { return elapsed; }
    boolean running() { return state.equals("PLANNING") || state.equals("RUNNING"); }
    void cancel() { if (running()) finish("CANCELED"); }
    void tick() {
        if (!running()) return;
        elapsed = actor.server.getTickCount() - started;
        if (elapsed > 1200) { finish("TIMEOUT"); return; }
        if (!actor.nativeActionCurrent()) { finish("CANCELED"); return; }
        if (state.equals("PLANNING")) {
            for (int budget = 0; budget < 16; budget++) {
                var node = open.poll();
                if (node == null) { finish(unloaded ? "UNLOADED_TARGET" : "NO_PATH"); return; }
                if (!visited.add(node.pos)) continue;
                if (node.pos.equals(target)) { buildRoute(node.pos); break; }
                if (visited.size() > 1024) { finish("PATH_BUDGET_EXCEEDED"); return; }
                for (var direction : Direction.Plane.HORIZONTAL) for (int dy : new int[] {0, 1, -1}) {
                    var adjacent = node.pos.relative(direction).offset(0, dy, 0);
                    if (Math.abs(adjacent.getX() - target.getX()) > 64 || Math.abs(adjacent.getZ() - target.getZ()) > 64
                            || Math.abs(adjacent.getY() - target.getY()) > 16) continue;
                    int availability = walkable(adjacent); if (availability == 2) unloaded = true;
                    if (availability != 1 || visited.contains(adjacent)) continue;
                    // Steps require the head and shoulder corridor above the lower cell to be clear.
                    if ((dy > 0 && walkableClearance(node.pos.above()) != 1) || (dy < 0 && walkableClearance(adjacent.above()) != 1)) continue;
                    int cost = node.cost + 1 + Math.abs(dy);
                    if (cost >= costs.getOrDefault(adjacent, Integer.MAX_VALUE)) continue;
                    costs.put(adjacent, cost); parents.put(adjacent, node.pos); open.add(new Node(adjacent, cost, cost + distance(adjacent, target)));
                }
            }
            if (state.equals("PLANNING")) return;
        }
        if (next >= route.size()) { finish("COMPLETED"); return; }
        var waypoint = route.get(next);
        int availability = walkable(waypoint);
        if (availability != 1) { finish(availability == 2 ? "UNLOADED_TARGET" : "TARGET_CHANGED"); return; }
        double dx = waypoint.getX() + .5 - actor.getX(), dz = waypoint.getZ() + .5 - actor.getZ();
        double distance = dx * dx + dz * dz;
        if (distance < .04 && Math.abs(actor.getY() - waypoint.getY()) < .55) {
            next++; stalled = 0; lastDistance = Double.POSITIVE_INFINITY; actor.clearControlInput();
            if (next == route.size()) finish("COMPLETED"); return;
        }
        if (distance >= lastDistance - .0001) stalled++; else stalled = 0;
        if (stalled > 60) { finish("TARGET_CHANGED"); return; }
        lastDistance = distance;
        actor.controlInput(1 | (waypoint.getY() > actor.getY() + .3 ? 16 : 0), (float) Math.toDegrees(Math.atan2(-dx, dz)), 0);
    }
    private static int distance(BlockPos from, BlockPos to) { return Math.abs(from.getX() - to.getX()) + Math.abs(from.getY() - to.getY()) + Math.abs(from.getZ() - to.getZ()); }
    private void buildRoute(BlockPos end) {
        var reverse = new ArrayList<BlockPos>(); var current = end;
        while (parents.containsKey(current)) { reverse.add(current); current = parents.get(current); }
        java.util.Collections.reverse(reverse); route = reverse; state = "RUNNING"; open = null; costs = null; parents = null; visited = null;
    }
    private int walkable(BlockPos pos) {
        int clearance = walkableClearance(pos); if (clearance != 1) return clearance;
        var floor = pos.below(); var level = actor.serverLevel();
        if (!level.getBlockState(pos).getFluidState().isEmpty()) return 0;
        var shape = level.getBlockState(floor).getCollisionShape(level, floor);
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) >= .999 ? 1 : 0;
    }
    private int walkableClearance(BlockPos pos) {
        var level = actor.serverLevel();
        if (level.isOutsideBuildHeight(pos) || level.isOutsideBuildHeight(pos.above()) || !level.getWorldBorder().isWithinBounds(pos)) return 0;
        var body = actor.getBoundingBox(); double width = body.getXsize() / 2;
        var box = new AABB(pos.getX() + .5 - width, pos.getY() + .01, pos.getZ() + .5 - width,
                pos.getX() + .5 + width, pos.getY() + body.getYsize(), pos.getZ() + .5 + width);
        for (int x = net.minecraft.util.Mth.floor(box.minX) >> 4; x <= net.minecraft.util.Mth.floor(box.maxX) >> 4; x++)
            for (int z = net.minecraft.util.Mth.floor(box.minZ) >> 4; z <= net.minecraft.util.Mth.floor(box.maxZ) >> 4; z++)
                if (level.getChunkSource().getChunkNow(x, z) == null) return 2;
        return level.noCollision(actor, box) ? 1 : 0;
    }
    private void finish(String state) {
        this.state = state; if (actor != null) actor.clearControlInput(); actor = null;
        open = null; costs = null; parents = null; visited = null; route = List.of();
    }
}

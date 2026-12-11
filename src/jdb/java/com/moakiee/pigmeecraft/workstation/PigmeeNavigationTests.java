package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_navigation")
@PrefixGameTestTemplate(false)
public final class PigmeeNavigationTests {
    private static int coordinate = 30608;
    private static final class Fixture {
        final GameTestHelper h;
        final PigmeeActorManager manager;
        final PigmeeCommandDispatcher dispatcher;
        final Principal owner;
        final PigmeeServerPlayer actor;
        final BlockPos pos;
        final JsonObject lease;
        Fixture(GameTestHelper h) { this(h, PigmeeVariant.NORMAL, coordinate); coordinate += 64; }
        Fixture(GameTestHelper h, PigmeeVariant variant, int coordinate) {
            this.h = h; manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); dispatcher = manager.commands(); owner = new Principal(h.getLevel());
            pos = new BlockPos(coordinate, 100, coordinate);
            for (int x = -8; x <= 24; x++) for (int z = -8; z <= 8; z++) {
                h.getLevel().setBlockAndUpdate(pos.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y <= 4; y++) h.getLevel().setBlockAndUpdate(pos.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            actor = manager.activate(manager.prepare(owner.getUUID(), h.getLevel(), Vec3.atBottomCenterOf(pos), 0, variant).id);
            owner.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() - 2, 0, 0);
            actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            lease = dispatcher.execute(owner.getUUID(), PigmeeCommandGameTests.request(dispatcher, "pigmee.acquire", actor.getUUID())); expect(lease, "COMPLETED");
        }
        JsonObject request(String operation) { return PigmeeCommandGameTests.controlled(dispatcher, operation, actor.getUUID(), lease); }
        JsonObject execute(JsonObject request) { return dispatcher.execute(owner.getUUID(), request); }
        void expect(JsonObject response, String status) { h.assertTrue(PigmeeCommandGameTests.status(response).equals(status), "expected " + status + ": " + response); }
        JsonObject move(int dx, int dy, int dz) {
            var request = request("pigmee.move_to"); request.addProperty("dimension", actor.level().dimension().location().toString());
            request.addProperty("x", pos.getX() + dx); request.addProperty("y", pos.getY() + dy); request.addProperty("z", pos.getZ() + dz); return request;
        }
        JsonObject status(String task) { var query = request("pigmee.task_status"); query.addProperty("task_id", task); return execute(query); }
        void finish() { manager.deactivate(actor.getUUID()); h.succeed(); }
    }
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void nativeMovementRoutesAroundWallAndCrossesChunk(GameTestHelper h) {
        var f = new Fixture(h); for (int z = -1; z <= 1; z++) for (int y = 0; y < 3; y++) h.getLevel().setBlockAndUpdate(f.pos.offset(3, y, z), Blocks.STONE.defaultBlockState());
        var request = f.move(20, 0, 0); var response = f.execute(request); f.expect(response, "ACCEPTED");
        h.assertTrue(f.execute(request).equals(response), "duplicate move creates one task"); String task = response.get("task_id").getAsString();
        poll(f, task, 0, 0);
    }
    private static void poll(Fixture f, String task, int attempts, double maximumZ) {
        f.h.runAfterDelay(5, () -> {
            f.expect(f.execute(f.request("pigmee.heartbeat")), "COMPLETED"); var response = f.status(task);
            double seen = Math.max(maximumZ, Math.abs(f.actor.getZ() - (f.pos.getZ() + .5)));
            if ((PigmeeCommandGameTests.status(response).equals("PLANNING") || PigmeeCommandGameTests.status(response).equals("RUNNING")) && attempts < 140) { poll(f, task, attempts + 1, seen); return; }
            f.expect(response, "COMPLETED");
            f.h.assertTrue(f.actor.getX() >= f.pos.getX() + 20.3 && seen > 1.3 && f.actor.chunkPosition().x != f.pos.getX() >> 4, "native actor walked around wall and updated chunk position");
            f.h.assertTrue(f.actor.getInventory().getItem(0).getCount() == 7 && !f.actor.hasControlInput(), "navigation preserves inventory and stops completed intent"); f.finish();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 90)
    public static void changedWorldAndManualTakeoverCancelMovement(GameTestHelper h) {
        var f = new Fixture(h); var response = f.execute(f.move(6, 0, 0)); f.expect(response, "ACCEPTED"); String first = response.get("task_id").getAsString();
        h.runAtTickTime(5, () -> { for (int y = 0; y < 3; y++) h.getLevel().setBlockAndUpdate(f.pos.offset(1, y, 0), Blocks.STONE.defaultBlockState()); });
        h.runAtTickTime(15, () -> {
            f.expect(f.status(first), "TARGET_CHANGED"); h.assertTrue(!f.actor.hasControlInput(), "changed route stops native input");
            for (int y = 0; y < 3; y++) h.getLevel().setBlockAndUpdate(f.pos.offset(1, y, 0), Blocks.AIR.defaultBlockState());
            f.owner.getInventory().setItem(0, new ItemStack(com.moakiee.pigmeecraft.registry.PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
            PigmeeRemoteControlItem.bind(f.owner, f.owner.getMainHandItem(), f.actor);
            var renewed = f.execute(f.move(6, 0, 0)); f.expect(renewed, "ACCEPTED");
            var manual = f.manager.controls().acquire(f.owner, f.actor.getUUID());
            f.expect(f.status(renewed.get("task_id").getAsString()), "CANCELED");
            h.assertTrue(f.manager.controls().isCurrent(f.owner, manual.token) && !f.actor.hasControlInput(), "manual controller preempts bounded movement");
            f.expect(f.execute(f.request("pigmee.stop")), "STALE_SESSION"); f.manager.controls().release(f.owner, manual.token); f.finish();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 90)
    public static void limitsNegativeCoordinatesAndFlightAuthority(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.CREATIVE, -30608);
        f.expect(f.execute(f.move(65, 0, 0)), "OUT_OF_REACH");
        h.runAtTickTime(5, () -> { var request = f.move(2, 0, 0); request.addProperty("dimension", "minecraft:the_nether"); f.expect(f.execute(request), "WRONG_DIMENSION"); });
        h.runAtTickTime(10, () -> f.expect(f.execute(f.request("pigmee.toggle_flight")), "COMPLETED"));
        h.runAtTickTime(15, () -> { h.assertTrue(f.actor.getAbilities().flying, "creative actor receives its own native flight"); f.expect(f.execute(f.move(2, 0, 0)), "GROUND_MODE_REQUIRED"); });
        h.runAtTickTime(20, () -> f.expect(f.execute(f.request("pigmee.toggle_flight")), "COMPLETED"));
        h.runAtTickTime(25, () -> {
            var response = f.execute(f.move(2, 0, 0)); f.expect(response, "ACCEPTED");
            h.runAfterDelay(5, () -> { var cancel = f.request("pigmee.cancel"); cancel.add("task_id", response.get("task_id")); f.expect(f.execute(cancel), "CANCELED"); f.expect(f.status(response.get("task_id").getAsString()), "CANCELED"); f.finish(); });
        });
    }
    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level) { super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "NavigationQA"), ClientInformation.createDefault()); }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}

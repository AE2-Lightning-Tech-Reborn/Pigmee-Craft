package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Isolated 64-body native tick run, actual command admission and queue pressure. */
@GameTestHolder("pigmeecraft_pigmee_performance")
@PrefixGameTestTemplate(false)
public final class PigmeePerformanceTests {
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void sixtyFourBodiesRetainNativeTicksAndBoundJobs(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var dispatcher = manager.commands();
        var bodies = new ArrayList<PigmeeServerPlayer>(); var leases = new ArrayList<JsonObject>();
        var base = new BlockPos(46000, 100, 46000);
        for (int x = -2; x <= 20; x++) for (int z = -2; z <= 26; z++) {
            h.getLevel().setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
            for (int y = 0; y < 4; y++) h.getLevel().setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
        }
        for (int ownerIndex = 0; ownerIndex < 8; ownerIndex++) {
            UUID owner = UUID.randomUUID();
            for (int index = 0; index < 8; index++) {
                var body = manager.create(owner, h.getLevel(), Vec3.atBottomCenterOf(base.offset(index * 2, 0, ownerIndex * 2)), 0);
                body.getInventory().setItem(0, new ItemStack(Items.DIAMOND, index + 1)); bodies.add(body);
                var lease = dispatcher.execute(owner, PigmeeCommandGameTests.request(dispatcher, "pigmee.acquire", body.getUUID())); expect(h, lease, "COMPLETED"); leases.add(lease);
            }
        }
        var tasks = new ArrayList<String>(); var paths = new ArrayList<String>();
        var admission = new JsonObject();
        h.runAfterDelay(2, () -> {
            for (int i = 0; i < 32; i++) { var request = controlled(dispatcher, bodies.get(i), leases.get(i), "pigmee.wait"); request.addProperty("ticks", 300); var response = dispatcher.execute(bodies.get(i).owner(), request); expect(h, response, "ACCEPTED"); tasks.add(response.get("task_id").getAsString()); }
            var overflow = controlled(dispatcher, bodies.get(32), leases.get(32), "pigmee.wait"); overflow.addProperty("ticks", 300); expect(h, dispatcher.execute(bodies.get(32).owner(), overflow), "QUEUE_FULL");
            for (int i = 32; i < 40; i++) { var response = dispatcher.execute(bodies.get(i).owner(), move(dispatcher, bodies.get(i), leases.get(i))); expect(h, response, "ACCEPTED"); paths.add(response.get("task_id").getAsString()); }
            expect(h, dispatcher.execute(bodies.get(40).owner(), move(dispatcher, bodies.get(40), leases.get(40))), "QUEUE_FULL");
            admission.addProperty("native_tasks", dispatcher.nativeTaskCount(null)); admission.addProperty("navigations", dispatcher.navigationCount(null));
        });
        h.runAfterDelay(5, () -> {
            var cancel = controlled(dispatcher, bodies.getFirst(), leases.getFirst(), "pigmee.cancel"); cancel.addProperty("task_id", tasks.getFirst()); expect(h, dispatcher.execute(bodies.getFirst().owner(), cancel), "CANCELED");
            var next = controlled(dispatcher, bodies.get(40), leases.get(40), "pigmee.wait"); next.addProperty("ticks", 300); expect(h, dispatcher.execute(bodies.get(40).owner(), next), "ACCEPTED");
            var body = bodies.get(32); cancel = controlled(dispatcher, body, leases.get(32), "pigmee.cancel"); cancel.addProperty("task_id", paths.getFirst()); expect(h, dispatcher.execute(body.owner(), cancel), "CANCELED");
            expect(h, dispatcher.execute(bodies.get(41).owner(), move(dispatcher, bodies.get(41), leases.get(41))), "ACCEPTED");
        });
        var queries = new ArrayList<java.util.concurrent.CompletableFuture<JsonObject>>();
        h.runAfterDelay(10, () -> {
            var body = bodies.getFirst(); for (int i = 0; i < 32; i++) queries.add(manager.commandQueue().submit(body.owner(), PigmeeCommandGameTests.request(dispatcher, "pigmee.status", body.getUUID())));
            expect(h, manager.commandQueue().submit(body.owner(), PigmeeCommandGameTests.request(dispatcher, "pigmee.status", body.getUUID())).join(), "QUEUE_FULL");
            h.assertTrue(manager.commandQueue().size() == 32 && manager.commandQueue().peak() == 32, "queue caps 32 requests");
        });
        h.onEachTick(() -> { if (h.getTick() % 50 == 0) for (int i = 0; i < bodies.size(); i++) dispatcher.execute(bodies.get(i).owner(), controlled(dispatcher, bodies.get(i), leases.get(i), "pigmee.heartbeat")); });
        h.runAfterDelay(220, () -> {
            var report = new JsonObject(); var samples = new com.google.gson.JsonArray();
            for (int i = 0; i < bodies.size(); i++) {
                var body = bodies.get(i); h.assertTrue(body.bodyTicks() >= 200 && body.getInventory().getItem(0).getCount() == i % 8 + 1, "native body ticks and independent diamonds");
                var status = dispatcher.execute(body.owner(), PigmeeCommandGameTests.request(dispatcher, "pigmee.status", body.getUUID())); expect(h, status, "COMPLETED");
                var performance = status.getAsJsonObject("performance"); h.assertTrue(performance.getAsJsonObject("tick").get("window_samples").getAsInt() <= 256 && performance.getAsJsonObject("tick").get("p95_ms").getAsDouble() >= 0, "bounded real tick quantiles");
                h.assertTrue(performance.get("loaded_chunks_in_radius_2").getAsInt() <= 25, "loaded chunk observation remains bounded"); samples.add(performance);
            }
            h.assertTrue(bodies.get(33).performance.navigation.snapshot().get("total_samples").getAsLong() > 0, "actual navigation timed");
            for (var query : queries) { h.assertTrue(query.isDone(), "bounded queue drained"); expect(h, query.join(), "COMPLETED"); }
            for (int i = 0; i < bodies.size(); i++) { var select = controlled(dispatcher, bodies.get(i), leases.get(i), "pigmee.select_slot"); select.addProperty("slot", 1); expect(h, dispatcher.execute(bodies.get(i).owner(), select), "COMPLETED"); }
            manager.deactivate(bodies.getFirst().getUUID());
            var replacement = manager.create(UUID.randomUUID(), h.getLevel(), Vec3.atBottomCenterOf(base), 0);
            var lease = dispatcher.execute(replacement.owner(), PigmeeCommandGameTests.request(dispatcher, "pigmee.acquire", replacement.getUUID())); expect(h, lease, "COMPLETED");
            var select = controlled(dispatcher, replacement, lease, "pigmee.select_slot"); select.addProperty("slot", 1); expect(h, dispatcher.execute(replacement.owner(), select), "BUSY");
            h.assertTrue(replacement.getInventory().selected == 0, "65th action body refused before mutation");
            report.add("bodies", samples); report.add("server", manager.performance.snapshot(manager)); report.add("admission", admission); report.addProperty("body_count", 64); report.addProperty("native_ticks_minimum", 200);
            try { String mode = ModList.get().isLoaded("ae2lt") ? "lt" : ModList.get().isLoaded("ae2") ? "ae2" : "core"; var path = Path.of(System.getProperty("pigmeecraft.pigmeeRepo"), "build/workstation-verification/stage53-performance/pressure-" + mode + ".json"); Files.createDirectories(path.getParent()); Files.writeString(path, report.toString()); } catch (java.io.IOException failure) { throw new AssertionError(failure); }
            for (var body : bodies) manager.deactivate(body.getUUID()); manager.deactivate(replacement.getUUID()); h.succeed();
        });
    }
    private static JsonObject controlled(PigmeeCommandDispatcher dispatcher, PigmeeServerPlayer body, JsonObject lease, String operation) { return PigmeeCommandGameTests.controlled(dispatcher, operation, body.getUUID(), lease); }
    private static JsonObject move(PigmeeCommandDispatcher dispatcher, PigmeeServerPlayer body, JsonObject lease) { var request = controlled(dispatcher, body, lease, "pigmee.move_to"); request.addProperty("dimension", body.level().dimension().location().toString()); request.addProperty("x", body.blockPosition().getX()); request.addProperty("y", body.blockPosition().getY()); request.addProperty("z", body.blockPosition().getZ() + 8); return request; }
    private static void expect(GameTestHelper h, JsonObject response, String status) { h.assertTrue(response.get("status").getAsString().equals(status), "expected " + status + ": " + response); }
}

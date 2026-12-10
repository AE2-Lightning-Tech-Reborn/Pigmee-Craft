package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_task_diagnostics")
@PrefixGameTestTemplate(false)
public final class PigmeeTaskDiagnosticTests {
    private static int coordinate = 48008;
    private static final class Fixture {
        final GameTestHelper h; final UUID owner = UUID.randomUUID(); final PigmeeActorManager manager; final PigmeeCommandDispatcher commands; final PigmeeServerPlayer actor; final JsonObject lease;
        Fixture(GameTestHelper h) { this.h = h; manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); commands = manager.commands(); actor = PigmeeCommandGameTests.actor(h, owner, coordinate); coordinate += 32; lease = commands.execute(owner, PigmeeCommandGameTests.request(commands, "pigmee.acquire", actor.getUUID())); }
        JsonObject request(String op) { return PigmeeCommandGameTests.controlled(commands, op, actor.getUUID(), lease); }
        JsonObject execute(JsonObject request) { return commands.execute(owner, request); }
        JsonObject task(JsonObject started) { var query = request("pigmee.task_status"); query.add("task_id", started.get("task_id")); return execute(query); }
        void expect(JsonObject response, String state) { h.assertTrue(response.get("status").getAsString().equals(state), state + ": " + response); }
        void finish() { manager.deactivate(actor.getUUID()); h.succeed(); }
    }
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void completedHistorySurvivesNewTaskAndCancellation(GameTestHelper h) {
        var f = new Fixture(h); var wait = f.request("pigmee.wait"); wait.addProperty("ticks", 2); var first = f.execute(wait); f.expect(first, "ACCEPTED"); var second = new JsonObject[1];
        h.runAtTickTime(5, () -> f.expect(f.task(first), "COMPLETED"));
        h.runAtTickTime(10, () -> { var next = f.request("pigmee.wait"); next.addProperty("ticks", 100); second[0] = f.execute(next); f.expect(second[0], "ACCEPTED"); });
        h.runAtTickTime(15, () -> { var cancel = f.request("pigmee.cancel"); cancel.add("task_id", second[0].get("task_id")); f.expect(f.execute(cancel), "CANCELED"); });
        h.runAtTickTime(20, () -> { f.expect(f.task(first), "COMPLETED"); f.expect(f.task(second[0]), "CANCELED"); var foreign = f.request("pigmee.task_status"); foreign.add("task_id", first.get("task_id")); f.expect(f.commands.execute(UUID.randomUUID(), foreign), "NO_CONTROL"); f.finish(); });
    }
    @GameTest(template = "empty", timeoutTicks = 65)
    public static void savedPartialTransferIsDiagnosticAndCannotSpendInventory(GameTestHelper h) {
        var f = new Fixture(h); var chest = new SimpleContainer(27); chest.setItem(0, new ItemStack(Items.DIAMOND, 7)); f.actor.containerMenu = ChestMenu.threeRows(1, f.actor.getInventory(), chest);
        var menu = f.execute(f.request("pigmee.menu")); var started = new JsonObject[1]; var restored = new PigmeeTaskStore[1]; var partial = new int[1];
        h.runAtTickTime(5, () -> { var transfer = f.request("pigmee.transfer"); transfer.add("menu_id", menu.get("menu_id")); transfer.add("window", menu.get("window")); transfer.add("revision", menu.get("revision")); transfer.addProperty("source_slot", 0); transfer.addProperty("destination_slot", 1); transfer.addProperty("amount", 3); started[0] = f.execute(transfer); f.expect(started[0], "ACCEPTED"); });
        h.runAtTickTime(8, () -> {
            var running = f.task(started[0]); f.expect(running, "RUNNING"); partial[0] = running.getAsJsonObject("details").get("transferred_amount").getAsInt(); h.assertTrue(partial[0] > 0 && partial[0] < 3, "real transfer is partially complete");
            var store = h.getLevel().getServer().overworld().getDataStorage().computeIfAbsent(PigmeeTaskStore.FACTORY, PigmeeTaskStore.KEY);
            restored[0] = PigmeeTaskStore.load(store.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
            var diagnostic = restored[0].query(f.actor.getUUID(), UUID.fromString(started[0].get("task_id").getAsString())); f.expect(diagnostic, "INTERRUPTED");
            h.assertTrue(diagnostic.get("saved_status").getAsString().equals("RUNNING") && diagnostic.getAsJsonObject("details").get("transferred_amount").getAsInt() == partial[0], "load retains actual completed amount without making a runnable job");
        });
        h.runAtTickTime(20, () -> {
            f.expect(f.task(started[0]), "COMPLETED"); h.assertTrue(chest.getItem(0).getCount() == 4 && chest.getItem(1).getCount() == 3 && f.actor.containerMenu.getCarried().isEmpty(), "only native live transfer spends the original seven diamonds");
            var id = UUID.fromString(started[0].get("task_id").getAsString()); var diagnostic = restored[0].query(f.actor.getUUID(), id); f.expect(diagnostic, "INTERRUPTED"); h.assertTrue(diagnostic.getAsJsonObject("details").get("transferred_amount").getAsInt() == partial[0] && restored[0].query(UUID.randomUUID(), id) == null, "saved diagnostic is isolated from live progress and another actor"); f.finish();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void boundedHistoryRetainsEightMostRecentJobs(GameTestHelper h) {
        var f = new Fixture(h); var tasks = new java.util.ArrayList<JsonObject>();
        for (int i = 0; i < 10; i++) h.runAtTickTime(5 + i * 3, () -> { var wait = f.request("pigmee.wait"); wait.addProperty("ticks", 1); var started = f.execute(wait); f.expect(started, "ACCEPTED"); tasks.add(started); });
        h.runAtTickTime(40, () -> { f.expect(f.task(tasks.getFirst()), "STALE_STATE"); f.expect(f.task(tasks.get(2)), "COMPLETED"); f.expect(f.task(tasks.getLast()), "COMPLETED"); var store = h.getLevel().getServer().overworld().getDataStorage().computeIfAbsent(PigmeeTaskStore.FACTORY, PigmeeTaskStore.KEY); var rows = store.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess()).getList("Tasks", 10); long count = rows.stream().map(value -> (net.minecraft.nbt.CompoundTag) value).filter(row -> row.getUUID("Actor").equals(f.actor.getUUID())).count(); h.assertTrue(count == 8, "diagnostic history has an explicit per-body bound"); f.finish(); });
    }
}

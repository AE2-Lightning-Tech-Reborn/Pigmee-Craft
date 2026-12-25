package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_authority")
@PrefixGameTestTemplate(false)
public final class PigmeeAuthorityTests {
    private static int coordinate = 47008;
    private static final class Fixture {
        final GameTestHelper h; final UUID owner = UUID.randomUUID();
        final PigmeeActorManager manager; final PigmeeCommandDispatcher commands; final PigmeeServerPlayer actor;
        final PigmeeCommandSource a, b; final JsonObject lease;
        Fixture(GameTestHelper h) {
            this.h = h; manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); commands = manager.commands();
            actor = PigmeeCommandGameTests.actor(h, owner, coordinate); coordinate += 32; actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            a = new PigmeeCommandSource(owner, UUID.randomUUID(), "client", Set.of(), Set.of(), false, () -> true);
            b = new PigmeeCommandSource(owner, UUID.randomUUID(), "client", Set.of(), Set.of(), false, () -> true);
            lease = commands.execute(a, request("pigmee.acquire", null)); expect(lease, "COMPLETED");
        }
        JsonObject request(String op, JsonObject lease) { return lease == null ? PigmeeCommandGameTests.request(commands, op, actor.getUUID()) : PigmeeCommandGameTests.controlled(commands, op, actor.getUUID(), lease); }
        void expect(JsonObject response, String state) { h.assertTrue(PigmeeCommandGameTests.status(response).equals(state), state + ": " + response); }
        void finish() { manager.deactivate(actor.getUUID()); h.succeed(); }
    }
    @GameTest(template = "empty", timeoutTicks = 70)
    public static void distinctControllersRequireExplicitTransfer(GameTestHelper h) {
        var f = new Fixture(h); var wait = f.request("pigmee.wait", f.lease); wait.addProperty("ticks", 100); var task = f.commands.execute(f.a, wait); f.expect(task, "ACCEPTED");
        h.runAtTickTime(5, () -> {
            var borrowed = f.request("pigmee.select_slot", f.lease); borrowed.addProperty("slot", 2); f.expect(f.commands.execute(f.b, borrowed), "STALE_SESSION");
            f.expect(f.commands.execute(f.b, f.request("pigmee.acquire", null)), "ALREADY_CONTROLLED");
        });
        var transferred = new JsonObject[1];
        h.runAtTickTime(10, () -> {
            var transfer = f.request("pigmee.transfer_control", f.lease); transfer.addProperty("previous_controller_id", f.a.controller().toString());
            transferred[0] = f.commands.execute(f.b, transfer); f.expect(transferred[0], "COMPLETED");
            h.assertTrue(!transferred[0].get("session_id").equals(f.lease.get("session_id")) && f.commands.execute(f.b, transfer).equals(transferred[0]), "transfer raises generation once");
            var query = f.request("pigmee.task_status", null); query.add("task_id", task.get("task_id")); f.expect(f.commands.execute(f.b, query), "CANCELED");
        });
        h.runAtTickTime(15, () -> { var stale = f.request("pigmee.select_slot", f.lease); stale.addProperty("slot", 2); f.expect(f.commands.execute(f.a, stale), "STALE_SESSION"); });
        h.runAtTickTime(20, () -> { var command = f.request("pigmee.select_slot", transferred[0]); command.addProperty("slot", 2); f.expect(f.commands.execute(f.b, command), "COMPLETED"); h.assertTrue(f.actor.getInventory().selected == 2 && f.actor.getInventory().getItem(0).getCount() == 7, "new source controls the same authoritative body"); f.finish(); });
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void authorityScopesFilterActorsOperationsAndDiscovery(GameTestHelper h) {
        var f = new Fixture(h); var other = PigmeeCommandGameTests.actor(h, f.owner, coordinate); coordinate += 32;
        var scoped = new PigmeeCommandSource(f.owner, UUID.randomUUID(), "client", Set.of(f.actor.getUUID()), Set.of("pigmee.list", "pigmee.status", "pigmee.receipt"), false, () -> true);
        var list = f.request("pigmee.list", null); list.remove("actor_id"); var listed = f.commands.execute(scoped, list); f.expect(listed, "COMPLETED"); h.assertTrue(listed.getAsJsonArray("actors").size() == 1, "scope filters owner list");
        var target = f.request("pigmee.status", null); target.addProperty("actor_id", other.getUUID().toString()); f.expect(f.commands.execute(scoped, target), "NO_CONTROL");
        f.expect(f.commands.execute(scoped, f.request("pigmee.acquire", null)), "NO_CONTROL");
        var capabilities = f.request("capabilities", null); capabilities.remove("actor_id"); var discovered = f.commands.execute(scoped, capabilities); f.expect(discovered, "COMPLETED");
        h.assertTrue(discovered.getAsJsonArray("supported_operations").size() == 3 && discovered.get("controller_id").getAsString().equals(scoped.controller().toString()), "discovery describes credential authority");
        f.manager.deactivate(other.getUUID()); f.finish();
    }
    @GameTest(template = "empty", timeoutTicks = 50)
    public static void disconnectStopsNativeTaskAndPreservesInventory(GameTestHelper h) {
        var f = new Fixture(h); var connected = new boolean[]{true};
        var source = new PigmeeCommandSource(f.owner, f.a.controller(), "client", Set.of(), Set.of(), false, () -> connected[0]);
        f.commands.revoke(f.actor.getUUID()); var lease = f.commands.execute(source, f.request("pigmee.acquire", null)); f.expect(lease, "COMPLETED");
        var wait = f.request("pigmee.wait", lease); wait.addProperty("ticks", 100); var task = f.commands.execute(source, wait); f.expect(task, "ACCEPTED"); connected[0] = false;
        h.runAtTickTime(10, () -> {
            h.assertTrue(!f.commands.controlsActor(f.actor.getUUID()), "disconnected source loses its lease");
            var query = f.request("pigmee.task_status", null); query.add("task_id", task.get("task_id")); f.expect(f.commands.execute(f.b, query), "CANCELED");
            f.expect(f.commands.execute(source, f.request("pigmee.acquire", null)), "SOURCE_DISCONNECTED"); h.assertTrue(f.actor.getInventory().getItem(0).getCount() == 7, "disconnect preserves seven real diamonds"); f.finish();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 50)
    public static void offlineServerPolicyRequiresBothServerAndCredentialPermission(GameTestHelper h) throws Exception {
        var f = new Fixture(h); f.commands.revoke(f.actor.getUUID());
        var enabled = new PigmeeCommandSource(f.owner, UUID.randomUUID(), "server", Set.of(), Set.of(), true, () -> true);
        var denied = new PigmeeCommandSource(f.owner, UUID.randomUUID(), "server", Set.of(), Set.of(), false, () -> true);
        var configField = com.moakiee.pigmeecraft.config.PigmeeCommonConfig.class.getDeclaredField("VALUES"); configField.setAccessible(true); var values = configField.get(null);
        var field = values.getClass().getDeclaredField("allowOfflineWorkstationTasks"); field.setAccessible(true); var setting = (net.neoforged.neoforge.common.ModConfigSpec.BooleanValue) field.get(values); boolean original = setting.get();
        try {
            setting.set(false); f.expect(f.commands.execute(enabled, f.request("pigmee.acquire", null)), "OWNER_OFFLINE");
            setting.set(true); f.expect(f.commands.execute(denied, f.request("pigmee.acquire", null)), "OWNER_OFFLINE");
            var lease = f.commands.execute(enabled, f.request("pigmee.acquire", null)); f.expect(lease, "COMPLETED");
            var wait = f.request("pigmee.wait", lease); wait.addProperty("ticks", 100); f.expect(f.commands.execute(enabled, wait), "ACCEPTED");
            h.assertTrue(f.commands.controlsActor(f.actor.getUUID()), "explicitly allowed offline source keeps loading and task control");
            setting.set(false); f.commands.tick(); h.assertTrue(!f.commands.controlsActor(f.actor.getUUID()), "revoked server policy cancels offline control");
        } finally { setting.set(original); }
        f.finish();
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void requestWindowsOnlyRevokeTheirOwnController(GameTestHelper h) {
        var f = new Fixture(h); var other = PigmeeCommandGameTests.actor(h, f.owner, coordinate); coordinate += 32;
        var acquire = f.request("pigmee.acquire", null); acquire.addProperty("actor_id", other.getUUID().toString()); f.expect(f.commands.execute(f.b, acquire), "COMPLETED");
        var window = f.request("pigmee.new_window", null); window.remove("actor_id"); f.expect(f.commands.execute(f.a, window), "COMPLETED");
        h.assertTrue(!f.commands.controlsActor(f.actor.getUUID()) && f.commands.controlsActor(other.getUUID()), "one controller's window preserves the other controller's lease");
        var command = f.request("pigmee.acquire", null); f.expect(f.commands.execute(f.a, command), "STALE_SERVER");
        f.manager.deactivate(other.getUUID()); f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void clientDisconnectRetiresWindowAndSequencedHeartbeatDoesNotFillIt(GameTestHelper h) {
        var f = new Fixture(h);
        f.commands.revoke(f.actor.getUUID());
        f.commands.openClient(f.b);
        var caps = f.commands.execute(f.b, f.request("capabilities", null));
        var request = f.request("pigmee.acquire", null);
        request.add("server_id", caps.get("server_id"));
        var lease = f.commands.execute(f.b, request);
        f.expect(lease, "COMPLETED");
        var heartbeat = f.request("pigmee.heartbeat", lease);
        heartbeat.add("server_id", caps.get("server_id"));
        heartbeat.remove("request_id");
        for (int i = 1; i <= 1050; i++) {
            heartbeat.addProperty("sequence", i);
            f.expect(f.commands.execute(f.b, heartbeat), "COMPLETED");
        }
        f.expect(f.commands.execute(f.b, heartbeat), "STALE_SEQUENCE");
        var menu = f.request("pigmee.menu", lease);
        menu.remove("request_id"); menu.remove("server_id");
        f.expect(f.commands.execute(f.b, menu), "COMPLETED");
        var after = f.commands.execute(f.b, f.request("capabilities", null));
        h.assertTrue(after.get("receipts_remaining").getAsInt() == 1023, "only acquisition consumes a receipt");
        f.commands.disconnectClient(f.owner, f.b.controller());
        h.assertTrue(!f.commands.controlsActor(f.actor.getUUID()), "logout revokes the client lease");
        var next = new PigmeeCommandSource(f.owner, UUID.randomUUID(), "client", Set.of(), Set.of(), false, () -> true);
        f.commands.openClient(next);
        f.expect(f.commands.execute(next, request), "STALE_SERVER");
        var receipt = f.request("pigmee.receipt", null);
        receipt.remove("server_id");
        receipt.add("original_request_id", request.get("request_id"));
        f.expect(f.commands.execute(next, receipt), "REQUEST_UNKNOWN");
        request.add("server_id", f.commands.execute(next, f.request("capabilities", null)).get("server_id"));
        f.expect(f.commands.execute(next, request), "COMPLETED");
        f.finish();
    }
}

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

@GameTestHolder("pigmeecraft_pigmee_commands")
@PrefixGameTestTemplate(false)
public final class PigmeeCommandGameTests {
    static JsonObject request(PigmeeCommandDispatcher dispatcher, String operation, UUID actor) {
        var request = new JsonObject(); request.addProperty("protocol_version", 1); request.addProperty("operation", operation);
        request.addProperty("server_id", dispatcher.epoch().toString()); request.addProperty("request_id", UUID.randomUUID().toString());
        if (actor != null) request.addProperty("actor_id", actor.toString()); return request;
    }
    static JsonObject controlled(PigmeeCommandDispatcher dispatcher, String operation, UUID actor, JsonObject lease) {
        var request = request(dispatcher, operation, actor); request.add("session_id", lease.get("session_id")); request.add("generation", lease.get("generation")); return request;
    }
    static String status(JsonObject response) { return response.get("status").getAsString(); }
    static PigmeeServerPlayer actor(GameTestHelper h, UUID owner, int coordinate) {
        var pos = new BlockPos(coordinate, 100, coordinate);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) h.getLevel().setBlockAndUpdate(pos.offset(x, -1, z), Blocks.STONE.defaultBlockState());
        var actor = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()).create(owner, h.getLevel(), Vec3.atBottomCenterOf(pos), 0);
        actor.setNoGravity(true); return actor;
    }
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void ownershipReplayEpochAndManualTakeover(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var dispatcher = manager.commands();
        var owner = new Principal(h.getLevel()); var actor = actor(h, owner.getUUID(), 26008);
        owner.moveTo(actor.getX(), actor.getY(), actor.getZ() - 3, 0, 0);
        var acquire = request(dispatcher, "pigmee.acquire", actor.getUUID()); var lease = dispatcher.execute(owner.getUUID(), acquire);
        h.assertTrue(status(lease).equals("COMPLETED") && dispatcher.execute(owner.getUUID(), acquire).equals(lease), "acquisition retry returns the same token");
        var select = controlled(dispatcher, "pigmee.select_slot", actor.getUUID(), lease); select.addProperty("slot", 2);
        h.assertTrue(status(dispatcher.execute(UUID.randomUUID(), select)).equals("NO_CONTROL"), "foreign principal rejected");
        h.assertTrue(status(dispatcher.execute(owner.getUUID(), select)).equals("COMPLETED") && actor.getInventory().selected == 2, "own inventory selected");
        h.assertTrue(status(dispatcher.execute(owner.getUUID(), select)).equals("COMPLETED"), "retry bypasses action budget without executing");
        var changed = select.deepCopy(); changed.addProperty("slot", 3);
        h.assertTrue(status(dispatcher.execute(owner.getUUID(), changed)).equals("REQUEST_CONFLICT") && actor.getInventory().selected == 2, "changed request content refused");
        var stale = controlled(dispatcher, "pigmee.stop", actor.getUUID(), lease); stale.addProperty("server_id", UUID.randomUUID().toString());
        h.assertTrue(status(dispatcher.execute(owner.getUUID(), stale)).equals("STALE_SERVER"), "old server epoch rejected");
        owner.getInventory().setItem(0, new ItemStack(com.moakiee.pigmeecraft.registry.PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
        PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
        var manual = manager.controls().acquire(owner, actor.getUUID());
        h.assertTrue(owner.notified, "manual takeover notifies the owner that AI control ended");
        h.assertTrue(!dispatcher.controlsActor(actor.getUUID()) && manager.controls().isCurrent(owner, manual.token), "manual control revokes AI");
        var stop = controlled(dispatcher, "pigmee.stop", actor.getUUID(), lease);
        h.assertTrue(status(dispatcher.execute(owner.getUUID(), stop)).equals("STALE_SESSION"), "late AI input cannot reclaim control");
        h.assertTrue(status(dispatcher.execute(owner.getUUID(), request(dispatcher, "pigmee.acquire", actor.getUUID()))).equals("MANUAL_CONTROL"), "AI cannot displace manual control");
        manager.controls().release(owner, manual.token); manager.deactivate(actor.getUUID()); h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeItemsMenusAndInputTimeout(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var dispatcher = manager.commands(); var owner = UUID.randomUUID();
        var actor = actor(h, owner, 26200); actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
        var lease = dispatcher.execute(owner, request(dispatcher, "pigmee.acquire", actor.getUUID()));
        var drop = controlled(dispatcher, "pigmee.interact", actor.getUUID(), lease); drop.addProperty("action", 11); drop.addProperty("yaw", 0); drop.addProperty("pitch", 0);
        var response = dispatcher.execute(owner, drop);
        h.assertTrue(status(response).equals("COMPLETED") && actor.getMainHandItem().isEmpty(), "native drop consumes actor stack");
        h.assertTrue(dispatcher.execute(owner, drop).equals(response) && actor.getMainHandItem().isEmpty(), "lost response does not repeat drop");
        h.runAtTickTime(5, () -> {
            var input = controlled(dispatcher, "pigmee.input", actor.getUUID(), lease); input.addProperty("flags", 1); input.addProperty("yaw", 0); input.addProperty("pitch", 0);
            h.assertTrue(status(dispatcher.execute(owner, input)).equals("ACCEPTED") && actor.hasControlInput(), "bounded native input accepted");
        });
        h.runAtTickTime(13, () -> h.assertTrue(!actor.hasControlInput(), "missing input stops motion after five ticks"));
        h.runAtTickTime(50, () -> {
            h.assertTrue(!dispatcher.controlsActor(actor.getUUID()), "expired input lease cleared");
            var newer = dispatcher.execute(owner, request(dispatcher, "pigmee.acquire", actor.getUUID()));
            h.assertTrue(status(newer).equals("COMPLETED") && !newer.get("session_id").equals(lease.get("session_id")), "reconnect gets fresh generation");
            manager.deactivate(actor.getUUID()); h.succeed();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 30)
    public static void invalidParametersAndReceiptCapacity(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var dispatcher = new PigmeeCommandDispatcher(h.getLevel().getServer(), manager);
        var owner = UUID.randomUUID(); var actor = actor(h, owner, 26400);
        var lease = dispatcher.execute(owner, request(dispatcher, "pigmee.acquire", actor.getUUID()));
        var invalid = controlled(dispatcher, "pigmee.select_slot", actor.getUUID(), lease); invalid.addProperty("slot", 1.5);
        h.assertTrue(status(dispatcher.execute(owner, invalid)).equals("INVALID_REQUEST") && actor.getInventory().selected == 0, "fractional slot rejected");
        for (int i = 0; i < 1022; i++) dispatcher.execute(owner, controlled(dispatcher, "pigmee.heartbeat", actor.getUUID(), lease));
        var blocked = controlled(dispatcher, "pigmee.select_slot", actor.getUUID(), lease);
        blocked.addProperty("slot", 2);
        h.assertTrue(status(dispatcher.execute(owner, blocked)).equals("QUEUE_FULL"), "full window refuses ordinary writes");
        h.assertTrue(status(dispatcher.execute(owner, controlled(dispatcher, "pigmee.stop", actor.getUUID(), lease))).equals("COMPLETED"), "stop uses the reserve");
        var release = controlled(dispatcher, "pigmee.release", actor.getUUID(), lease);
        var released = dispatcher.execute(owner, release);
        h.assertTrue(status(released).equals("COMPLETED") && released.equals(dispatcher.execute(owner, release)), "release remains idempotent at capacity");
        var other = UUID.randomUUID();
        var otherBody = actor(h, other, 26432);
        h.assertTrue(status(dispatcher.execute(other, request(dispatcher, "pigmee.acquire", otherBody.getUUID()))).equals("COMPLETED"), "another owner has a separate window");
        dispatcher.revoke(otherBody.getUUID());
        manager.deactivate(otherBody.getUUID());
        h.assertTrue(dispatcher.execute(owner, request(dispatcher, "pigmee.status", actor.getUUID())).get("state") != null, "status remains queryable at capacity");
        var rotate = request(dispatcher, "pigmee.new_window", null); var rotated = dispatcher.execute(owner, rotate);
        h.assertTrue(status(rotated).equals("COMPLETED") && !rotated.get("server_id").getAsString().equals(dispatcher.epoch().toString()), "owner can open a new bounded ledger window");
        h.assertTrue(status(dispatcher.execute(owner, invalid)).equals("STALE_SERVER"), "expired window requests never execute again");
        var fresh = request(dispatcher, "pigmee.acquire", actor.getUUID()); fresh.add("server_id", rotated.get("server_id"));
        h.assertTrue(status(dispatcher.execute(owner, fresh)).equals("COMPLETED"), "new window supports continued operation without server restart");
        dispatcher.shutdown(); manager.deactivate(actor.getUUID()); h.succeed();
    }
    private static final class Principal extends ServerPlayer {
        boolean notified;
        @Override public void displayClientMessage(net.minecraft.network.chat.Component message, boolean overlay) {
            notified = overlay && message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                    && text.getKey().equals("message.pigmeecraft.pigmee_preempted_ai");
        }
        Principal(ServerLevel level) { super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "CommandsQA"), ClientInformation.createDefault()); }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
    @GameTest(template = "empty", timeoutTicks = 50)
    public static void structuredStatusReadsActualModeAndParkedBody(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var dispatcher = manager.commands(); var owner = UUID.randomUUID(); var actor = actor(h, owner, 26720);
        actor.setCustomName(net.minecraft.network.chat.Component.literal("Engineer 01")); actor.setGameMode(net.minecraft.world.level.GameType.ADVENTURE);
        var response = dispatcher.execute(owner, request(dispatcher, "pigmee.status", actor.getUUID()));
        h.assertTrue(status(response).equals("COMPLETED") && response.get("state").getAsString().equals("ACTIVE") && response.get("variant").getAsString().equals("NORMAL")
                && response.get("game_mode").getAsString().equals("adventure") && response.get("name").getAsString().equals("Engineer 01") && response.getAsJsonObject("loading").get("active").getAsBoolean(), "status reads actual native mode and identity");
        var lease = dispatcher.execute(owner, request(dispatcher, "pigmee.acquire", actor.getUUID()));
        response = dispatcher.execute(owner, request(dispatcher, "pigmee.status", actor.getUUID()));
        h.assertTrue(response.get("control").getAsString().equals("AI") && response.has("controller_id"), "status identifies the control holder");
        manager.deactivate(actor.getUUID()); int count = manager.activeCount();
        response = dispatcher.execute(owner, request(dispatcher, "pigmee.status", actor.getUUID()));
        h.assertTrue(response.get("state").getAsString().equals("DORMANT") && response.get("name").getAsString().equals("Engineer 01") && response.get("game_mode").getAsString().equals("adventure")
                && response.get("control").getAsString().equals("IDLE") && !response.getAsJsonObject("loading").get("active").getAsBoolean() && manager.activeCount() == count, "parked status uses saved body without activating it");
        var list = dispatcher.execute(owner, request(dispatcher, "pigmee.list", null)).getAsJsonArray("actors");
        h.assertTrue(list.size() == 1 && list.get(0).getAsJsonObject().get("actor_id").getAsString().equals(actor.getUUID().toString()) && list.get(0).getAsJsonObject().has("abilities"), "list carries the same structured fields");
        h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 50)
    public static void structuredDeathKeepsTheAuthoritativeEventAndNegativeCoordinates(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var owner = UUID.randomUUID();
        var actor = manager.create(owner, h.getLevel(), new Vec3(-41000.25, 96.5, -41000.75), 0); actor.setNoGravity(true);
        actor.setCustomName(net.minecraft.network.chat.Component.literal("Lost engineer")); actor.setHealth(0); actor.die(actor.damageSources().genericKill());
        h.runAfterDelay(4, () -> {
            var response = manager.commands().execute(owner, request(manager.commands(), "pigmee.status", actor.getUUID())); var death = manager.death(actor.getUUID()); var event = response.getAsJsonObject("death");
            h.assertTrue(death != null && response.get("state").getAsString().equals("DEAD") && event.get("event_id").getAsString().equals(death.eventId().toString())
                    && event.get("x").getAsDouble() == -41000.25 && event.getAsJsonObject("block_position").get("x").getAsInt() == -41001 && event.getAsJsonObject("block_position").get("z").getAsInt() == -41001
                    && event.get("dimension").getAsString().equals(death.dimension().toString()) && event.get("game_time").getAsLong() == death.gameTime() && event.has("reason"), "same death event has exact and native negative block positions");
            h.assertTrue(manager.commands().execute(owner, request(manager.commands(), "pigmee.status", actor.getUUID())).getAsJsonObject("death").equals(event), "read-only queries preserve the event"); h.succeed();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 70)
    public static void menuSnapshotRejectsExternalChangesAndSettlesCursor(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var dispatcher = manager.commands(); var owner = UUID.randomUUID();
        var actor = actor(h, owner, 26600); var lease = dispatcher.execute(owner, request(dispatcher, "pigmee.acquire", actor.getUUID()));
        var chest = new net.minecraft.world.SimpleContainer(27); chest.setItem(0, new ItemStack(Items.DIAMOND, 7));
        actor.containerMenu = net.minecraft.world.inventory.ChestMenu.threeRows(1, actor.getInventory(), chest);
        var old = dispatcher.execute(owner, controlled(dispatcher, "pigmee.menu", actor.getUUID(), lease));
        h.assertTrue(status(old).equals("COMPLETED"), "menu snapshot available");
        var fresh = new JsonObject[1];
        h.runAtTickTime(5, () -> {
            chest.setItem(0, new ItemStack(Items.DIAMOND, 11));
            var click = controlled(dispatcher, "pigmee.menu_click", actor.getUUID(), lease); click.add("menu_id", old.get("menu_id")); click.add("window", old.get("window")); click.add("revision", old.get("revision")); click.addProperty("slot", 0); click.addProperty("button", 0);
            h.assertTrue(status(dispatcher.execute(owner, click)).equals("STALE_STATE") && actor.containerMenu.getCarried().isEmpty(), "external container changes invalidate independent revision");
        });
        h.runAtTickTime(10, () -> fresh[0] = dispatcher.execute(owner, controlled(dispatcher, "pigmee.menu", actor.getUUID(), lease)));
        h.runAtTickTime(15, () -> {
            var click = controlled(dispatcher, "pigmee.menu_click", actor.getUUID(), lease); click.add("menu_id", fresh[0].get("menu_id")); click.add("window", fresh[0].get("window")); click.add("revision", fresh[0].get("revision")); click.addProperty("slot", 0); click.addProperty("button", 0);
            var response = dispatcher.execute(owner, click);
            h.assertTrue(status(response).equals("COMPLETED") && actor.containerMenu.getCarried().getCount() == 11 && dispatcher.execute(owner, click).equals(response), "fresh click and duplicate receipt preserve one real cursor stack");
        });
        h.runAtTickTime(20, () -> {
            var rotated = dispatcher.execute(owner, request(dispatcher, "pigmee.new_window", null));
            h.assertTrue(status(rotated).equals("COMPLETED") && !dispatcher.controlsActor(actor.getUUID()) && actor.containerMenu.getCarried().isEmpty(), "new ledger window releases old control and settles cursor");
            int diamonds = 0; for (int i = 0; i < 36; i++) if (actor.getInventory().getItem(i).is(Items.DIAMOND)) diamonds += actor.getInventory().getItem(i).getCount();
            h.assertTrue(diamonds == 11 && chest.getItem(0).isEmpty(), "cursor returns once to actor inventory"); manager.deactivate(actor.getUUID()); h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void actorPagesFilterBeforeCountingAndRemainBounded(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer());
        var dispatcher = manager.commands();
        var owner = UUID.randomUUID();
        var body = actor(h, owner, 26480);
        var ids = new java.util.HashSet<UUID>();
        var data = body.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        for (int i = 0; i < 64; i++) {
            var id = UUID.randomUUID();
            ids.add(id);
            var copy = data.copy();
            copy.putUUID("UUID", id);
            manager.store.records.put(id, new PigmeeActorStore.Record(id, owner, PigmeeVariant.NORMAL, PigmeeActorStore.State.DORMANT, copy));
        }
        try {
            var list = request(dispatcher, "pigmee.list", null);
            list.addProperty("state", "DORMANT");
            var found = new java.util.HashSet<UUID>();
            for (int i = 0; i < 4; i++) {
                var page = dispatcher.execute(owner, list);
                h.assertTrue(status(page).equals("COMPLETED") && page.get("total").getAsInt() == 64, "filtered page");
                for (var row : page.getAsJsonArray("actors")) found.add(UUID.fromString(row.getAsJsonObject().get("actor_id").getAsString()));
                h.assertTrue(page.has("next_offset") == (i < 3), "last page has no cursor");
                if (page.has("next_offset")) list.add("offset", page.get("next_offset"));
            }
            h.assertTrue(found.equals(ids), "64 unique identities listed");
            list.addProperty("summary", true);
            list.addProperty("limit", 1);
            var small = dispatcher.execute(owner, list).getAsJsonArray("actors");
            h.assertTrue(small.size() == 1 && !small.get(0).getAsJsonObject().has("abilities"), "summary omits details");
        } finally {
            ids.forEach(manager.store.records::remove);
            manager.deactivate(body.getUUID());
        }
        h.succeed();
    }
}

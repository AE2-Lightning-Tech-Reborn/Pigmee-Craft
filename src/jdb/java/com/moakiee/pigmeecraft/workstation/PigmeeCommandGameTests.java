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
        h.assertTrue(status(dispatcher.execute(owner, controlled(dispatcher, "pigmee.stop", actor.getUUID(), lease))).equals("QUEUE_FULL"), "ledger full refuses new writes without evicting receipts");
        h.assertTrue(dispatcher.execute(owner, request(dispatcher, "pigmee.status", actor.getUUID())).get("state") != null, "status remains queryable at capacity");
        dispatcher.shutdown(); manager.deactivate(actor.getUUID()); h.succeed();
    }
    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level) { super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "CommandsQA"), ClientInformation.createDefault()); }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}

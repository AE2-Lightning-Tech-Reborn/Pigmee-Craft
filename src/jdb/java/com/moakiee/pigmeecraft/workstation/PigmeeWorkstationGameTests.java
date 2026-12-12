package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import com.moakiee.pigmeecraft.block.FumoBlock;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigmeeWorkstationGameTests {

    private static ServerPlayer realOwner(ServerLevel level, Vec3 pos) {
        UUID id = UUID.randomUUID();
        var player = new ServerPlayer(level.getServer(), level,
                new GameProfile(id, "Owner_" + id.toString().substring(0, 6)));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet) {}
            @Override public void send(Packet<?> packet, @Nullable PacketSendListener listener) {}
        }, player);
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    private static JsonObject baseRequest(String operation, UUID serverId, String requestId) {
        var req = new JsonObject();
        req.addProperty("protocol_version", 1);
        req.addProperty("operation", operation);
        if (serverId != null) req.addProperty("server_id", serverId.toString());
        if (requestId != null) req.addProperty("request_id", requestId);
        return req;
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 60)
    public static void repeatedOverviewRequestsKeepTargetState(GameTestHelper h) {
        var level = h.getLevel();
        var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        var pos = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 2)));
        h.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
        var owner = realOwner(level, pos.add(2, 0, 0));
        var mine = manager.create(owner.getUUID(), level, pos, 0.0F);
        try {
            // A second click may arrive after the state has already changed.
            for (int attempt = 0; attempt < 2; attempt++) {
                PigmeeWorkstationOverview.handleAction(owner, manager,
                        new PigmeeOverviewActionPacket(PigmeeOverviewActionPacket.PARK, mine.getUUID()));
                h.assertTrue(manager.active(mine.getUUID()) == null, "repeated park keeps Pigmee dormant");
            }
            for (int attempt = 0; attempt < 2; attempt++) {
                PigmeeWorkstationOverview.handleAction(owner, manager,
                        new PigmeeOverviewActionPacket(PigmeeOverviewActionPacket.WAKE, mine.getUUID()));
                h.assertTrue(manager.active(mine.getUUID()) != null, "repeated wake keeps Pigmee active");
            }
        } finally {
            manager.deactivate(mine.getUUID());
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 60)
    public static void lifecycleParkAndReactivatePreservesInventory(GameTestHelper h) {
        var level = h.getLevel();
        var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        UUID owner = UUID.randomUUID();
        var pos = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 2)));
        h.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);

        var actor = manager.create(owner, level, pos, 45.0F);
        UUID id = actor.getUUID();
        h.assertTrue(manager.active(id) == actor, "created actor must be active");
        h.assertTrue(manager.ownedBy(id, owner), "owner record must match");
        actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 12));

        manager.deactivate(id);
        h.assertTrue(manager.active(id) == null, "deactivated actor must leave live map");
        h.assertTrue(level.getEntity(id) == null, "deactivated actor must be removed from world");

        var resumed = manager.activate(id);
        h.assertTrue(resumed != null && resumed.getUUID().equals(id), "reactivated actor keeps UUID");
        h.assertTrue(resumed.getInventory().getItem(0).is(Items.DIAMOND)
                && resumed.getInventory().getItem(0).getCount() == 12,
                "reactivated actor preserves inventory");

        manager.deactivate(id);
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 60)
    public static void fumoControllerActivationAndCarrierRoundTrip(GameTestHelper h) {
        var level = h.getLevel();
        var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        var floorPos = h.absolutePos(new BlockPos(2, 1, 2));
        var fumoPos = h.absolutePos(new BlockPos(2, 2, 2));
        h.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
        h.setBlock(new BlockPos(2, 2, 2), PigmeeFumos.PIGMEE_FUMO.get().defaultBlockState()
                .setValue(FumoBlock.FACING, Direction.SOUTH));
        h.setBlock(new BlockPos(2, 3, 2), Blocks.AIR);
        h.setBlock(new BlockPos(2, 4, 2), Blocks.AIR);

        var owner = realOwner(level, Vec3.atBottomCenterOf(floorPos.above().east(2)));
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeItems.PIGMEE_CORE.get(), 2));

        var actor = PigmeeFumoActivation.activateWithController(owner, fumoPos, InteractionHand.MAIN_HAND);
        h.assertTrue(actor != null && actor.isAlive(), "controller activation creates live actor");
        h.assertTrue(owner.getMainHandItem().getCount() == 1, "survival activation consumes 1 controller");
        h.assertTrue(level.getBlockState(fumoPos).isAir(), "source fumo block removed after activation");

        var carrier = new ItemStack(PigmeeItems.PIGMEE_CARRIER.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, carrier);
        manager.pack(owner, InteractionHand.MAIN_HAND, actor);
        h.assertTrue(PigmeeCarrierItem.hasPackedPigmee(carrier), "carrier holds packed pigmee claim");
        h.assertTrue(manager.active(actor.getUUID()) == null, "packed actor is no longer active");

        var claim = PigmeeCarrierItem.claim(carrier);
        var deployTarget = h.absolutePos(new BlockPos(4, 1, 2));
        h.setBlock(new BlockPos(4, 1, 2), Blocks.STONE);
        h.setBlock(new BlockPos(4, 2, 2), Blocks.AIR);
        h.setBlock(new BlockPos(4, 3, 2), Blocks.AIR);
        var deployment = new PigmeeCarrierItem.Deployment(owner, InteractionHand.MAIN_HAND, carrier, claim,
                level, deployTarget, Direction.UP);
        manager.deploy(deployment);
        h.assertTrue(!PigmeeCarrierItem.hasPackedPigmee(carrier), "carrier cleared after deployment");
        h.assertTrue(manager.active(actor.getUUID()) != null, "deployed actor is active again");

        manager.deactivate(actor.getUUID());
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 120)
    public static void hyperdimensionalPhaseFlightAndOverloadProtection(GameTestHelper h) {
        var level = h.getLevel();
        var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        var floorPos = h.absolutePos(new BlockPos(2, 1, 2));
        var fumoPos = h.absolutePos(new BlockPos(2, 2, 2));
        h.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
        h.setBlock(new BlockPos(2, 2, 2), PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO.get().defaultBlockState()
                .setValue(FumoBlock.FACING, Direction.NORTH));
        h.setBlock(new BlockPos(2, 3, 2), Blocks.AIR);
        h.setBlock(new BlockPos(2, 4, 2), Blocks.AIR);

        var owner = realOwner(level, Vec3.atBottomCenterOf(floorPos.above().east(2)));
        owner.setGameMode(GameType.CREATIVE);
        var actor = PigmeeFumoActivation.activateCreative(owner, fumoPos);
        h.assertTrue(actor.variant() == PigmeeVariant.HYPERDIMENSIONAL, "variant is HYPERDIMENSIONAL");
        h.assertTrue(PigmeePhaseFlight.available(actor), "phase flight available on hyperdimensional actor");

        String started = PigmeePhaseFlight.toggle(actor);
        h.assertTrue("flight_started".equals(started), "phase flight toggles on");
        h.assertTrue(actor.hasIntrinsicPhaseFlight() && actor.getAbilities().flying, "flying enabled");

        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(actor.bodyTicks() >= 65, "native spawn protection expired"))
                .thenExecute(() -> {
                    float beforeReserve = PigmeeOverloadProtection.reserve(actor);
                    float beforeHealth = actor.getHealth();
                    boolean hurt = actor.hurt(level.damageSources().magic(), 6.0F);
                    h.assertTrue(!hurt && actor.getHealth() == beforeHealth,
                            "overload protection absorbs magic damage");
                    h.assertTrue(PigmeeOverloadProtection.reserve(actor) < beforeReserve,
                            "overload reserve spent");

                    String stopped = PigmeePhaseFlight.toggle(actor);
                    h.assertTrue("flight_stopped".equals(stopped), "phase flight toggles off");

                    manager.deactivate(actor.getUUID());
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 60)
    public static void commandDispatcherCapabilitiesObserveRecipesAndOverview(GameTestHelper h) {
        var level = h.getLevel();
        var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        var dispatcher = manager.commands();
        var pos = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 2)));
        h.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);

        var owner = realOwner(level, pos.add(2, 0, 0));
        var actor = manager.create(owner.getUUID(), level, pos, 0.0F);
        UUID actorId = actor.getUUID();

        var caps = dispatcher.execute(owner.getUUID(), baseRequest("capabilities", null, null));
        h.assertTrue("COMPLETED".equals(caps.get("status").getAsString()), "capabilities returns COMPLETED");
        h.assertTrue(manager.worldId().equals(caps.get("world_id").getAsString()), "capabilities includes world_id");

        UUID serverId = UUID.fromString(caps.get("server_id").getAsString());
        var acquireReq = baseRequest("pigmee.acquire", serverId, "req-acq-1");
        acquireReq.addProperty("actor_id", actorId.toString());
        var acquired = dispatcher.execute(owner.getUUID(), acquireReq);
        h.assertTrue("COMPLETED".equals(acquired.get("status").getAsString()), "acquire succeeds");
        String sessionId = acquired.get("session_id").getAsString();

        var observeReq = baseRequest("pigmee.observe", null, null);
        observeReq.addProperty("actor_id", actorId.toString());
        observeReq.addProperty("radius", 2);
        var observed = dispatcher.execute(owner.getUUID(), observeReq);
        h.assertTrue("COMPLETED".equals(observed.get("status").getAsString()), "observe succeeds");
        h.assertTrue(observed.has("blocks") && observed.has("inventory"), "observe returns blocks and inventory");

        var recipeReq = baseRequest("recipes.query", null, null);
        recipeReq.addProperty("actor_id", actorId.toString());
        recipeReq.addProperty("filter", "crafting_table");
        var recipes = dispatcher.execute(owner.getUUID(), recipeReq);
        h.assertTrue("COMPLETED".equals(recipes.get("status").getAsString()), "recipes.query succeeds");

        var overview = PigmeeWorkstationOverview.snapshot(owner, manager, true, Component.empty());
        h.assertTrue(overview.entries().stream().anyMatch(e -> e.actorId().equals(actorId)),
                "overview snapshot contains owned actor");

        if (ModList.get().isLoaded("mekanism")) {
            var hazardReq = baseRequest("pigmee.hazards", null, null);
            hazardReq.addProperty("actor_id", actorId.toString());
            var hazards = dispatcher.execute(owner.getUUID(), hazardReq);
            h.assertTrue("COMPLETED".equals(hazards.get("status").getAsString()),
                    "mekanism hazards query succeeds when mekanism is loaded");
        }

        var releaseReq = baseRequest("pigmee.release", serverId, "req-rel-1");
        releaseReq.addProperty("actor_id", actorId.toString());
        releaseReq.addProperty("session_id", sessionId);
        releaseReq.addProperty("generation", sessionId);
        var released = dispatcher.execute(owner.getUUID(), releaseReq);
        h.assertTrue("COMPLETED".equals(released.get("status").getAsString()), "release succeeds");

        manager.deactivate(actorId);
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 60)
    public static void startupChunkTicketLifecycleReleasesCleanly(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        UUID id = UUID.randomUUID();
        var chunk = new net.minecraft.world.level.ChunkPos(h.absolutePos(new BlockPos(2, 2, 2)));

        PigmeeChunkTickets.acquire(level, id, chunk);
        h.assertTrue(PigmeeChunkTickets.trackedCount(server, id) == 1, "chunk ticket tracked after acquire");
        PigmeeChunkTickets.release(level, id, chunk);
        h.assertTrue(PigmeeChunkTickets.trackedCount(server, id) == 0, "chunk ticket cleared after release");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 40)
    public static void badPortOverrideLeavesGameRunning(GameTestHelper h) {
        var prop = PigmeeGatewaySettings.SERVER_PORT_PROP;
        String previous = System.setProperty(prop, "invalid");
        try {
            var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer());
            manager.startGateway();
            h.assertTrue(manager.httpPort() == -1, "invalid port disables only the gateway");
            h.succeed();
        } finally {
            if (previous == null) System.clearProperty(prop);
            else System.setProperty(prop, previous);
        }
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 60)
    public static void manualTakeoverNotifiesAiEndedAndFailedOverviewRevertsBind(GameTestHelper h) {
        var level = h.getLevel();
        var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        var dispatcher = manager.commands();
        var pos = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 2)));
        h.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);

        final boolean[] preemptedNotified = {false};
        UUID ownerId = UUID.randomUUID();
        var owner = new ServerPlayer(level.getServer(), level,
                new GameProfile(ownerId, "Takeover_" + ownerId.toString().substring(0, 6))) {
            @Override
            public void displayClientMessage(Component message, boolean overlay) {
                if (overlay && message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                        && text.getKey().equals("message.pigmeecraft.pigmee_preempted_ai")) {
                    preemptedNotified[0] = true;
                }
            }
        };
        owner.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet) {}
            @Override public void send(Packet<?> packet, @Nullable PacketSendListener listener) {}
        }, owner);
        owner.setGameMode(GameType.SURVIVAL);
        owner.moveTo(pos.x + 2, pos.y, pos.z, 0, 0);

        var actor = manager.create(owner.getUUID(), level, pos, 0.0F);
        UUID actorId = actor.getUUID();
        var caps = dispatcher.execute(owner.getUUID(), baseRequest("capabilities", null, null));
        UUID serverId = UUID.fromString(caps.get("server_id").getAsString());
        var acquireReq = baseRequest("pigmee.acquire", serverId, "req-preempt-1");
        acquireReq.addProperty("actor_id", actorId.toString());
        var acquired = dispatcher.execute(owner.getUUID(), acquireReq);
        h.assertTrue("COMPLETED".equals(acquired.get("status").getAsString()), "AI acquire succeeds");

        // Out-of-range control via overview with an unbound remote must roll back binding.
        owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
        owner.moveTo(pos.x + 2000, pos.y, pos.z, 0, 0);
        PigmeeWorkstationOverview.handleAction(owner, manager,
                new PigmeeOverviewActionPacket(PigmeeOverviewActionPacket.CONTROL, actorId));
        h.assertTrue(PigmeeRemoteControlItem.bound(owner.getMainHandItem()) == null,
                "failed out-of-range control leaves the held remote unbound");

        // Move back in range, bind, and take over manually to preempt AI and trigger notification.
        owner.moveTo(pos.x + 2, pos.y, pos.z, 0, 0);
        PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
        var manual = manager.controls().acquire(owner, actorId);
        h.assertTrue(preemptedNotified[0], "manual takeover notifies owner that AI control ended");
        h.assertTrue(!dispatcher.controlsActor(actorId) && manager.controls().isCurrent(owner, manual.token),
                "manual control revokes AI");

        manager.controls().releaseOwner(owner);
        manager.deactivate(actorId);
        h.succeed();
    }
}

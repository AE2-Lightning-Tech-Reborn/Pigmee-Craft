package com.moakiee.pigmeecraft.workstation;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Workstation runtime, server lifecycle, and control-session coordination. */
public final class PigmeeWorkstationRuntime {
    private static final Map<MinecraftServer, PigmeeActorManager> MANAGERS = new IdentityHashMap<>();

    private PigmeeWorkstationRuntime() { }

    static PigmeeActorManager existingManager(MinecraftServer server) { return MANAGERS.get(server); }

    public static boolean enabled() {
        return com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled();
    }

    public static boolean ownsDeadActor(ServerPlayer owner, UUID actorId) {
        if (!enabled() || owner.isFakePlayer() || !owner.server.isSameThread()) return false;
        var manager = existingManager(owner.server);
        return manager != null && manager.ownedBy(actorId, owner.getUUID()) && manager.death(actorId) != null;
    }

    static PigmeeActorManager packetManager(ServerPlayer player) {
        // Native enqueueWork can execute inline on Netty after the server stops accepting tasks.
        if (!enabled() || player.isFakePlayer() || !player.server.isSameThread() || !player.server.isRunning()) return null;
        return MANAGERS.get(player.server);
    }

    public static PigmeeActorManager manager(MinecraftServer server) {
        if (!enabled() || !server.isSameThread()) throw new IllegalStateException("P0 disabled or not server thread");
        return MANAGERS.computeIfAbsent(server, PigmeeActorManager::new);
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (enabled()) { var manager = manager(event.getServer()); manager.restore(); manager.startGateway(); }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (enabled()) manager(event.getServer()).afterTick();
    }

    public static boolean drainingShutdown(MinecraftServer server) {
        var manager = MANAGERS.get(server);
        return manager != null && manager.drainingShutdown;
    }

    public static void noteShutdownYield(MinecraftServer server) {
        var manager = MANAGERS.get(server);
        if (manager != null && !manager.reportedShutdownYield) {
            manager.reportedShutdownYield = true;
            com.mojang.logging.LogUtils.getLogger().info("Pigmee shutdown yielded native unload queue to pending chunk tasks");
        }
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        var manager = MANAGERS.get(event.getServer());
        if (manager != null) manager.shutdown();
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        var manager = MANAGERS.remove(event.getServer());
        if (manager != null) manager.finishedStopping();
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer viewer && !viewer.isFakePlayer()) {
            manager(viewer.server).informViewer(viewer);
        }
    }

    @SubscribeEvent
    public static void syncDatapacks(net.neoforged.neoforge.event.OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            var manager = MANAGERS.get(event.getPlayerList().getServer());
            if (manager != null) { manager.creativeCatalog().invalidate(); manager.controls().closeReloadedMenus(); manager.commands().recipesReloaded(); }
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var manager = MANAGERS.get(player.server);
            if (manager != null) {
                manager.controls().releaseOwner(player);
                if (!player.isFakePlayer() && player.connection != null) {
                    manager.events().removeRelay(player.getUUID());
                    manager.commands().disconnectClient(player.getUUID(), PigmeeCommandSource.clientController(player.connection));
                }
            }
        }
    }

    @SubscribeEvent
    public static void beforeDimensionTravel(net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.getDimension().equals(player.level().dimension())) {
            var manager = MANAGERS.get(player.server);
            if (manager != null) manager.controls().releaseOwner(player);
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onOperatorDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isFakePlayer()) {
            var manager = MANAGERS.get(player.server);
            if (manager != null) manager.controls().releaseOwner(player);
        }
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        if (!enabled()) return;
        var root = Commands.literal("pigmee_workstation").requires(source -> source.hasPermission(2));
        root.then(Commands.literal("create").executes(context -> {
            var source = context.getSource();
            var owner = source.getPlayerOrException();
            if (owner.isFakePlayer()) return 0;
            var actor = manager(source.getServer()).create(owner.getUUID(), owner.serverLevel(),
                    owner.position().add(0, 0, 2), owner.getYRot());
            source.sendSuccess(() -> Component.literal("Survival Pigmee: " + actor.getUUID()), false);
            return 1;
        }));
        root.then(Commands.literal("activate_fumo").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .executes(context -> {
                    try {
                        var actor = PigmeeFumoActivation.activate(context.getSource().getPlayerOrException(),
                                BlockPosArgument.getLoadedBlockPos(context, "pos"));
                        context.getSource().sendSuccess(() -> Component.literal(
                                "Pigmee activated: " + actor.getUUID()), false);
                        return 1;
                    } catch (IllegalArgumentException | IllegalStateException failed) {
                        context.getSource().sendFailure(Component.literal(failed.getMessage()));
                        return 0;
                    }
                })));
        root.then(Commands.literal("list").executes(context -> {
            var manager = manager(context.getSource().getServer());
            for (UUID id : manager.ids()) {
                context.getSource().sendSuccess(() -> Component.literal(manager.status(id)), false);
            }
            return manager.ids().size();
        }));
        root.then(Commands.literal("reissue_carrier").then(Commands.argument("id", UuidArgument.uuid()).executes(context -> {
            try {
                var manager = manager(context.getSource().getServer());
                var id = UuidArgument.getUuid(context, "id");
                var owner = context.getSource().getServer().getPlayerList().getPlayers().stream()
                        .filter(player -> manager.ownedBy(id, player.getUUID())).findFirst().orElseThrow(
                                () -> new IllegalStateException("The Pigmee's owner must be online"));
                manager.reissueCarrier(owner, id);
                context.getSource().sendSuccess(() -> Component.literal("Reissued Pigmee carrier: " + id), false);
                return 1;
            } catch (IllegalArgumentException | IllegalStateException failure) {
                context.getSource().sendFailure(Component.literal(failure.getMessage()));
                return 0;
            }
        })));
        for (String operation : new String[] {"start", "stop"}) {
            root.then(Commands.literal(operation).then(Commands.argument("id", UuidArgument.uuid()).executes(context -> {
                try {
                    var manager = manager(context.getSource().getServer());
                    UUID id = UuidArgument.getUuid(context, "id");
                    if (operation.equals("start")) manager.activate(id);
                    else manager.deactivate(id);
                    context.getSource().sendSuccess(() -> Component.literal(manager.status(id)), false);
                    return 1;
                } catch (IllegalArgumentException | IllegalStateException failed) {
                    context.getSource().sendFailure(Component.literal(failed.getMessage()));
                    return 0;
                }
            })));
        }
        root.then(Commands.literal("walk").then(Commands.argument("id", UuidArgument.uuid())
                .then(Commands.argument("ticks", IntegerArgumentType.integer(0, 200)).executes(context -> {
                    var actor = manager(context.getSource().getServer()).active(UuidArgument.getUuid(context, "id"));
                    if (actor == null) return 0;
                    actor.walkFor(IntegerArgumentType.getInteger(context, "ticks"));
                    return 1;
                }))));
        var workstationCommand = event.getDispatcher().register(root);
        event.getDispatcher().register(Commands.literal("pigmee_p0")
                .requires(source -> source.hasPermission(2))
                .redirect(workstationCommand));
    }
}

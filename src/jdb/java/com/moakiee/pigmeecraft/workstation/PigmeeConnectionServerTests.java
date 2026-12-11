package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Loopback dedicated server fixture for two actual client connections and a reconnect. */
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeConnectionServerTests {
    static final BlockPos CROSS_DIMENSION_MARKER = new BlockPos(721, 99, 0);
    private static int ticks, phase, since, receivedAt;
    private static boolean done;
    private static UUID ownerId, actorId, intruderId, intruderActorId, initialToken, menuToken, beforeDisconnectToken;
    private static ListTag ownerInventory;
    private static java.util.List<ItemStack> largeOriginal;
    private static PigmeeLargeSnapshotTests.Traffic largeTraffic;
    private static int largeSince;
    private static long largeNbtBefore, largeWireBefore, largeMenusBefore;
    private static int pressureSince;
    private static long pressureWireBefore, pressureNbtBefore, pressureMenusBefore, pressureRepliesBefore;

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        String directory = System.getProperty("pigmeecraft.pigmeeConnectionDirectory", "");
        if (directory.isEmpty() || done || !event.getServer().isDedicatedServer()) return;
        var server = event.getServer(); var root = Path.of(directory);
        try {
            if (++ticks > 12000) throw new AssertionError("connection timeout phase=" + phase);
            if (ticks == 1) { Files.createDirectories(root); signal(root, "server-ready", "ready"); }
            var manager = PigmeeWorkstationRuntime.manager(server);
            var owner = named(server, "PigmeeOwnerQA"); var intruder = named(server, "PigmeeOtherQA");
            switch (phase) {
                case 0 -> {
                    if (owner == null) return;
                    require(manager.ids().isEmpty(), "connection suite needs fresh server world");
                    setIdleGrace(0);
                    var level = server.overworld(); platform(level, 0); platform(level, 720);
                    level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_NATURAL_REGENERATION).set(false, server);
                    ownerId = owner.getUUID(); setupPrincipal(owner, new Vec3(.5, 100, .5));
                    var actor = manager.create(ownerId, level, new Vec3(720.5, 100, .5), 0); actorId = actor.getUUID();
                    actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
                    actor.getFoodData().setFoodLevel(12); actor.getFoodData().setSaturation(3.75F); actor.getFoodData().setExhaustion(1.5F);
                    actor.experienceLevel = 8; actor.totalExperience = 100; actor.experienceProgress = .4F;
                    actor.getAbilities().setFlyingSpeed(.07F); actor.getAbilities().setWalkingSpeed(.115F); actor.onUpdateAbilities();
                    actor.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION).setBaseValue(4); actor.setAbsorptionAmount(3);
                    owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
                    owner.teleportTo(level, 718.5, 100, .5, java.util.Set.of(), 0, 0);
                    PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
                    owner.teleportTo(level, .5, 100, .5, java.util.Set.of(), 0, 0);
                    ownerInventory = owner.getInventory().save(new ListTag());
                    signal(root, "owner-ready", actorId.toString()); next(1);
                }
                case 1 -> {
                    if (intruder == null) return;
                    require(owner != null, "owner remains connected while other client joins");
                    intruderId = intruder.getUUID(); setupPrincipal(intruder, new Vec3(8.5, 100, .5));
                    intruder.getInventory().setItem(0, owner.getMainHandItem().copy());
                    // Even an operator with an exact item copy must retain the owner gate.
                    server.getPlayerList().op(intruder.getGameProfile());
                    var actor = manager.create(intruderId, server.overworld(), new Vec3(8.5, 100, 2.5), 0); intruderActorId = actor.getUUID();
                    intruder.getInventory().setItem(1, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
                    PigmeeRemoteControlItem.bind(intruder, intruder.getInventory().getItem(1), actor);
                    signal(root, "intruder-ready", "ready"); signal(root, "owner-ui-ready", "open native remote UI"); next(2);
                }
                case 2 -> {
                    if (!received(root, "intruder-attacked", 20)) return;
                    initialToken = UUID.fromString(Files.readString(root.resolve("owner-bootstrap")));
                    require(owner != null && manager.controls().isCurrent(owner, initialToken), "copied remote and forged packets do not revoke actual owner lease");
                    var actor = manager.active(actorId);
                    require(actor.getInventory().getItem(0).getCount() == 7 && actor.containerMenu == actor.inventoryMenu
                            && actor.position().distanceToSqr(new Vec3(720.5, 100, .5)) < .01, "other connection cannot move, select or open actor menu");
                    actor.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 1200));
                    signal(root, "intruder-denied", "copied remote and packets rejected"); next(3);
                }
                case 3 -> {
                    if (!received(root, "intruder-own-control", 20)) return;
                    var token = UUID.fromString(Files.readString(root.resolve("intruder-own-control")));
                    require(owner != null && intruder != null && !manager.controls().isCurrent(owner, initialToken)
                            && manager.controls().isCurrent(intruder, token) && manager.controls().count() == 1,
                            "other connected player controls its own body after owner exits; old owner lease stays released");
                    manager.active(actorId).removeEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
                    signal(root, "intruder-pass", "independent owned-body session"); next(4);
                }
                case 4 -> {
                    if (intruder != null) return;
                    require(owner != null && manager.controls().count() == 0, "other player's socket logout releases its lease and keeps owner logged in");
                    signal(root, "owner-ui-continue", "open native remote UI again"); next(5);
                }
                case 5 -> {
                    if (PigmeeLargeSnapshotTests.enabled() && !exists(root, "large-snapshots-pass")) {
                        if (!exists(root, "owner-large-request")) return;
                        var actor = manager.active(actorId);
                        if (largeOriginal == null) {
                            largeOriginal = java.util.stream.IntStream.range(0, 41).mapToObj(slot -> actor.getInventory().getItem(slot).copy()).toList();
                            largeTraffic = new PigmeeLargeSnapshotTests.Traffic(owner.connection.getConnection());
                            for (int slot = 0; slot < 41; slot++) actor.getInventory().setItem(slot, PigmeeLargeSnapshotTests.stack(slot));
                            signal(root, "server-large-ready", "2870000 random NBT bytes in 41 slots");
                        }
                        if (!exists(root, "owner-large-menu")) return;
                        if (largeSince == 0) {
                            largeSince = ticks; largeNbtBefore = largeTraffic.nbt.get(); largeWireBefore = largeTraffic.wire.get(); largeMenusBefore = largeTraffic.menus.get();
                            signal(root, "large-traffic-before", largeTraffic.snapshot());
                        }
                        if (ticks - largeSince < 200) return;
                        if (!exists(root, "server-large-mutated")) {
                            signal(root, "large-traffic-after", largeTraffic.snapshot());
                            require(largeTraffic.nbt.get() == largeNbtBefore && largeTraffic.menus.get() == largeMenusBefore && largeTraffic.wire.get() - largeWireBefore < 1024 * 1024,
                                    "200 stationary server ticks resend no NBT or menu and use less than 1 MiB wire data: " + largeTraffic.snapshot());
                            actor.getInventory().setItem(40, PigmeeLargeSnapshotTests.stack(40, 1));
                            signal(root, "server-large-mutated", "one byte changed with same item and count");
                        }
                        if (!exists(root, "owner-large-mutated") || !exists(root, "owner-large-reopened")) return;
                        var lease = PigmeeLargeSnapshotTests.lease(manager.controls(), owner);
                        if (!exists(root, "server-large-max")) {
                            actor.beginAction(() -> manager.controls().isCurrent(owner, lease.token));
                            try {
                                actor.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, player) -> new PigmeeLargeSnapshotTests.MaximumMenu(id), net.minecraft.network.chat.Component.literal("Pigmee TCP maximum menu")));
                                lease.menus.adopt();
                            } finally { actor.endAction(); }
                            signal(root, "server-large-max", "128 native slots plus cursor; 9030000 random NBT bytes");
                        }
                        if (!exists(root, "owner-large-max")) return;
                        if (Boolean.getBoolean("pigmeecraft.pigmeeMenuPressure")) {
                            if (!exists(root, "menu-pressure-pass")) {
                                if (!exists(root, "server-menu-pressure-ready")) {
                                    pressureWireBefore = largeTraffic.wire.get(); pressureNbtBefore = largeTraffic.nbt.get(); pressureMenusBefore = largeTraffic.menus.get();
                                    pressureRepliesBefore = largeTraffic.replies.get();
                                    signal(root, "menu-pressure-before", largeTraffic.snapshot());
                                    signal(root, "server-menu-pressure-ready", "send rejected requests against the unchanged 128-slot menu");
                                }
                                if (!exists(root, "owner-menu-pressure-sent")) return;
                                if (pressureSince == 0) pressureSince = ticks;
                                if (ticks - pressureSince < 40 || !exists(root, "owner-menu-pressure-confirmed")) return;
                                signal(root, "menu-pressure-after", largeTraffic.snapshot());
                                require(largeTraffic.nbt.get() == pressureNbtBefore && largeTraffic.menus.get() == pressureMenusBefore
                                                && largeTraffic.replies.get() - pressureRepliesBefore == 12 && largeTraffic.wire.get() - pressureWireBefore < 100_000,
                                        "12 rejected menu requests resend no inventory/menu NBT and use less than 100 KB: " + largeTraffic.snapshot());
                                for (int slot = 0; slot < 128; slot++) PigmeeLargeSnapshotTests.verify(actor.containerMenu.slots.get(slot).getItem(), slot);
                                PigmeeLargeSnapshotTests.verify(actor.containerMenu.getCarried(), 128);
                                signal(root, "menu-pressure-pass", "bounded rejection replies and unchanged native menu/cursor");
                            }
                            if (!exists(root, "owner-menu-noop-confirmed")) return;
                            signal(root, "menu-noop-after", largeTraffic.snapshot());
                            require(largeTraffic.nbt.get() == pressureNbtBefore && largeTraffic.menus.get() == pressureMenusBefore
                                            && largeTraffic.replies.get() - pressureRepliesBefore == 13 && largeTraffic.wire.get() - pressureWireBefore < 100_000,
                                    "accepted no-op uses one compact reply and no menu NBT: " + largeTraffic.snapshot());
                        }
                        actor.containerMenu.setCarried(ItemStack.EMPTY);
                        for (int slot = 0; slot < 41; slot++) actor.getInventory().setItem(slot, largeOriginal.get(slot).copy());
                        actor.beginAction(() -> manager.controls().isCurrent(owner, lease.token));
                        try { lease.menus.inventory(); } finally { actor.endAction(); }
                        signal(root, "large-snapshots-pass", "41 render/menu slots and 128-slot native menu/cursor byte-exact; stationary traffic bounded; NBT mutation and large reopening complete");
                    }
                    if (!exists(root, "owner-dimension-request")) return;
                    var actor = manager.active(actorId); var packet = Files.readAllLines(root.resolve("owner-menu"));
                    menuToken = UUID.fromString(packet.get(0));
                    require(owner != null && manager.controls().isCurrent(owner, menuToken) && !menuToken.equals(initialToken)
                            && actor.containerMenu.getCarried().getCount() == 7, "real remote UI renewed lease and picked up seven actor diamonds");
                    var nether = server.getLevel(Level.NETHER); platform(nether, 0);
                    server.overworld().setBlockAndUpdate(CROSS_DIMENSION_MARKER, Blocks.LAPIS_BLOCK.defaultBlockState());
                    owner.changeDimension(new DimensionTransition(nether, new Vec3(.5, 100, .5), Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING));
                    require(manager.controls().count() == 0 && actor.containerMenu == actor.inventoryMenu
                            && diamonds(actor) == 7 && !actor.hasControlInput(), "actual native dimension transfer settles cursor and revokes remote input before world switch");
                    next(6);
                }
                case 6 -> {
                    if (!exists(root, "owner-nether-observed")) return;
                    require(owner != null && owner.serverLevel().dimension().equals(Level.NETHER), "connected player changed to nether");
                    var token = UUID.fromString(Files.readString(root.resolve("owner-nether-observed")));
                    var actor = manager.active(actorId);
                    require(!token.equals(menuToken) && manager.controls().isCurrent(owner, token)
                            && manager.controls().dimensionView(actor) != null && actor.serverLevel() == server.overworld()
                            && owner.position().distanceToSqr(new Vec3(.5, 100, .5)) < .01
                            && owner.getInventory().save(new ListTag()).equals(ownerInventory),
                            "TCP cross-dimension view uses a fresh lease and preserves the operator body and inventory");
                    var end = server.getLevel(Level.END);
                    platform(end, 0);
                    owner.changeDimension(new DimensionTransition(end, new Vec3(.5, 100, .5), Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING));
                    require(!manager.controls().isCurrent(owner, token), "native dimension travel revokes the detached lease");
                    signal(root, "owner-end-arrived", "native End transfer"); next(7);
                }
                case 7 -> {
                    if (!exists(root, "owner-disconnecting")) return;
                    var packet = Files.readAllLines(root.resolve("owner-disconnect-menu")); beforeDisconnectToken = UUID.fromString(packet.get(0));
                    var actor = manager.active(actorId);
                    require(owner != null && owner.serverLevel().dimension() == Level.END && !beforeDisconnectToken.equals(menuToken)
                            && manager.controls().isCurrent(owner, beforeDisconnectToken)
                            && manager.controls().dimensionView(actor) != null && actor.containerMenu.getCarried().getCount() == 7,
                            "a new detached lease has an active cursor before disconnect");
                    setIdleGrace(80);
                    signal(root, "owner-disconnect-approved", "close the real network socket"); next(8);
                }
                case 8 -> {
                    if (owner != null) return;
                    var actor = manager.active(actorId);
                    require(server.getPlayerList().getPlayerCount() == 0 && manager.controls().count() == 0 && !actor.hasControlInput()
                            && actor.containerMenu == actor.inventoryMenu && diamonds(actor) == 7 && actor.inventoryMenu.getCarried().isEmpty(),
                            "actual socket logout clears remote lease and cursor once while body remains active");
                    next(12);
                }
                case 12 -> {
                    if (ticks - since < 75) {
                        require(manager.active(actorId) != null, "body remains active within logout grace");
                        return;
                    }
                    if (manager.active(actorId) != null) {
                        require(ticks - since < 100, "offline body parks once grace expires");
                        return;
                    }
                    var chunk = new net.minecraft.world.level.ChunkPos(45, 0);
                    var source = server.overworld().getChunkSource();
                    if (source.getChunkNow(chunk.x, chunk.z) != null) {
                        require(ticks - since < 800, "parked body releases remote chunk");
                        return;
                    }
                    require(manager.status(actorId).contains("DORMANT") && !source.chunkMap.getDistanceManager().hasPlayersNearby(chunk.toLong()),
                            "parked actor has no native player ticket and its chunk unloaded");
                    signal(root, "reconnect-ready", actorId + "\n" + beforeDisconnectToken); next(9);
                }
                case 9 -> {
                    if (owner == null) return;
                    require(owner.getUUID().equals(ownerId) && owner.serverLevel().dimension() == Level.END
                            && owner.getInventory().save(new ListTag()).equals(ownerInventory), "real login restores the owner in the End with isolated inventory");
                    require(manager.controls().count() == 0, "login does not restore old control lease");
                    signal(root, "reconnect-login", "same player returned"); next(10);
                }
                case 10 -> {
                    if (!received(root, "reconnect-stale-sent", 20)) return;
                    require(owner != null && manager.controls().count() == 0 && manager.active(actorId) == null,
                            "old lease and menu packets from real reconnected client cannot wake a parked Pigmee");
                    signal(root, "reconnect-stale-denied", "stale epochs rejected"); next(11);
                }
                case 11 -> {
                    if (!exists(root, "reconnect-finish")) return;
                    var token = UUID.fromString(Files.readString(root.resolve("reconnect-finish")));
                    require(owner != null && !token.equals(initialToken) && !token.equals(menuToken) && !token.equals(beforeDisconnectToken)
                            && manager.controls().isCurrent(owner, token) && manager.controls().count() == 1
                            && manager.controls().dimensionView(manager.active(actorId)) != null, "real reconnect opens one new detached lease");
                    require(diamonds(manager.active(actorId)) == 7 && owner.getInventory().save(new ListTag()).equals(ownerInventory), "all transitions preserve exact actor and owner inventories");
                    var performance = manager.active(actorId).performance.snapshot(manager.active(actorId));
                    require(performance.get("viewer_wire_bytes_available").getAsBoolean() && performance.get("viewer_wire_sent_bytes").getAsLong() > 0
                            && performance.get("viewer_wire_received_bytes").getAsLong() > 0 && performance.get("sync_encoded_bytes").getAsLong() > 0, "actual TCP and encoded proxy sync bytes measured");
                    Files.writeString(root.resolve("workstation-performance.json"), performance.toString());
                    signal(root, "server-pass", "PIGMEE_CONNECTION_SERVER_PASS: two real TCP clients, ownership gates, cross-dimension remote view, native dimension travel, logout cursor settlement, grace, parking and unload, stale packet rejection and bound-remote restoration");
                    System.out.println(Files.readString(root.resolve("server-pass"))); done = true; server.halt(false);
                }
            }
        } catch (Throwable failure) {
            done = true; failure.printStackTrace();
            try { signal(root, "server-fail", "PIGMEE_CONNECTION_SERVER_FAIL phase=" + phase + ": " + failure); } catch (Exception ignored) { }
            server.halt(false);
        }
    }
    private static void next(int target) { phase = target; since = ticks; receivedAt = 0; System.out.println("PIGMEE_CONNECTION_SERVER_PROGRESS phase=" + phase); }
    private static void setIdleGrace(int ticks) {
        ModConfigSpec.IntValue grace = PigmeeCommonConfig.SPEC.getValues().get("workstation.idleGraceTicks");
        grace.set(ticks);
    }
    private static boolean received(Path root, String name, int delay) {
        if (!exists(root, name)) return false;
        if (receivedAt == 0) receivedAt = ticks;
        return ticks - receivedAt >= delay;
    }
    private static ServerPlayer named(MinecraftServer server, String name) {
        return server.getPlayerList().getPlayers().stream().filter(p -> p.getGameProfile().getName().equals(name)).findFirst().orElse(null);
    }
    private static void setupPrincipal(ServerPlayer player, Vec3 pos) {
        player.setGameMode(GameType.SURVIVAL); player.getInventory().clearContent(); player.getInventory().selected = 0;
        player.getInventory().setItem(2, new ItemStack(Items.STICK, 19));
        player.teleportTo(player.serverLevel(), pos.x, pos.y, pos.z, java.util.Set.of(), 0, 0);
    }
    private static void platform(ServerLevel level, int centerX) {
        for (int x = centerX - 12; x <= centerX + 32; x++) for (int z = -8; z <= 8; z++) {
            level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState());
            for (int y = 100; y < 104; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
        }
    }
    private static int diamonds(PigmeeServerPlayer actor) { return actor.getInventory().items.stream().filter(i -> i.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum(); }
    private static boolean exists(Path root, String name) { return Files.isRegularFile(root.resolve(name)); }
    private static void signal(Path root, String name, String value) throws java.io.IOException { Files.writeString(root.resolve(name), value); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}

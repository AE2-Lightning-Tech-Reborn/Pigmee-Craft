package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeClientIdentity;
import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Default 64-body admission with real client identity/tracking and native ticket teardown. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeCapacityClientTests {
    private static final List<UUID> ids = new ArrayList<>();
    private static int ticks, phase, startTick;
    private static long[] startBodyTicks;
    private static ListTag ownerInventory;
    private static boolean done;
    private static CompletableFuture<Void> pending;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeCapacityClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        try {
            if (++ticks > 6000) throw new AssertionError("capacity timeout phase=" + phase);
            if (pending != null) { if (!pending.isDone()) return; pending.join(); pending = null; }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || ticks % 20 != 0) return;
            switch (phase) {
                case 0 -> server(() -> {
                    var player = owner(); var level = player.serverLevel(); var manager = manager();
                    for (var old : manager.ids()) manager.deactivate(old);
                    report("baseline");
                    require(com.moakiee.pigmeecraft.config.PigmeeCommonConfig.maxActiveWorkstationActors() == 64, "default global active capacity is 64");
                    for (int x = -4; x <= 27; x++) for (int z = -12; z <= 12; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState());
                        for (int y = 100; y <= 104; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                    player.setGameMode(GameType.SURVIVAL); player.getInventory().clearContent(); player.getInventory().selected = 0;
                    player.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get())); player.getInventory().setItem(2, new ItemStack(Items.STICK, 19));
                    player.teleportTo(level, .5, 100, -8.5, java.util.Set.of(), -50, 0);
                    UUID[] owners = new UUID[8]; for (int i = 0; i < owners.length; i++) owners[i] = UUID.randomUUID();
                    for (int i = 0; i < 64; i++) {
                        var record = manager.prepare(i == 63 ? player.getUUID() : owners[i / 8], level, new Vec3(8.5 + i % 8 * 2, 100, -6.5 + i / 8 * 2), 0, PigmeeVariant.values()[i % 3]);
                        var actor = manager.activate(record.id); actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, i + 1)); ids.add(actor.getUUID());
                    }
                    int count = manager.ids().size(); boolean refused = false;
                    try { manager.create(UUID.randomUUID(), level, new Vec3(26.5, 100, .5), 0); } catch (IllegalStateException expected) { refused = true; }
                    require(refused && manager.activeCount() == 64 && manager.ids().size() == count, "65th body rejected before allocating an identity");
                    require(player.server.getPlayerList().getPlayerCount() == 1 && ticketSources() == 65, "64 native loading sources coexist with exactly one real login");
                    var controlled = manager.active(ids.get(63));
                    player.teleportTo(level, controlled.getX(), 100, controlled.getZ() + 2, java.util.Set.of(), 0, 0);
                    PigmeeRemoteControlItem.bind(player, player.getMainHandItem(), controlled);
                    player.teleportTo(level, .5, 100, -8.5, java.util.Set.of(), -50, 0); ownerInventory = player.getInventory().save(new ListTag());
                    startTick = player.server.getTickCount(); startBodyTicks = new long[64];
                    for (int i = 0; i < 64; i++) startBodyTicks[i] = manager.active(ids.get(i)).bodyTicks();
                    report("created64");
                });
                case 1 -> {
                    mc.options.pauseOnLostFocus = false;
                    if (ids.stream().anyMatch(id -> mc.level.getPlayerByUUID(id) == null || mc.getConnection().getPlayerInfo(id) == null)) return;
                    for (int i = 0; i < ids.size(); i++) {
                        UUID id = ids.get(i);
                        require(PigmeeClientIdentity.variant(id) == PigmeeVariant.values()[i % 3], "client identity for body index=" + i);
                        require(mc.getConnection().getListedOnlinePlayers().stream().noneMatch(p -> p.getProfile().getId().equals(id)), "body remains outside tab list");
                    }
                    if (!PigmeeClientIdentity.rendered(ids.get(63))) return;
                    mc.player.getInventory().selected = 0; mc.gameMode.tick();
                    if (!ids.get(63).equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem()))) return;
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    server(() -> { startTick = owner().server.getTickCount(); for (int i = 0; i < 64; i++) startBodyTicks[i] = manager().active(ids.get(i)).bodyTicks(); });
                }
                case 2 -> { if (!(mc.screen instanceof PigmeeControlScreen)) return; mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_I, 0, 0); }
                case 3 -> {
                    var menu = menu(); if (menu == null) return;
                    require(menu.slots().stream().anyMatch(s -> s.inventoryIndex() == 0 && s.stack().is(Items.DIAMOND) && s.stack().getCount() == 64), "64th body has independent full stack in native menu");
                    mc.screen.onClose();
                }
                case 4 -> {
                    if (mc.getSingleplayerServer().getTickCount() - startTick < 200) return;
                    server(() -> {
                        int elapsed = owner().server.getTickCount() - startTick;
                        for (int i = 0; i < ids.size(); i++) {
                            var actor = manager().active(ids.get(i)); long delta = actor.bodyTicks() - startBodyTicks[i];
                            require(Math.abs(delta - elapsed) <= 1 && actor.isAlive() && actor.getInventory().getItem(0).getCount() == i + 1, "body index=" + i + " ticks=" + delta + " server=" + elapsed + " retains exact inventory");
                        }
                        require(owner().getInventory().save(new ListTag()).equals(ownerInventory) && manager().controls().count() == 0, "capacity leaves owner inventory independent and closes lease");
                        var old = ids.get(9); manager().deactivate(old);
                        var replacement = manager().create(UUID.randomUUID(), owner().serverLevel(), new Vec3(10.5, 100, -4.5), 0);
                        replacement.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 10)); ids.set(9, replacement.getUUID());
                        require(manager().activeCount() == 64 && ticketSources() == 65, "released global slot admits replacement with one native source"); report("stable200ticks");
                    });
                }
                case 5 -> {
                    require(PigmeeClientIdentity.variant(ids.get(9)) == PigmeeVariant.NORMAL && mc.level.getPlayerByUUID(ids.get(9)) != null, "replacement receives fresh native tracking and visual identity");
                    server(() -> { for (var id : ids) manager().deactivate(id); require(manager().activeCount() == 0 && ticketSources() == 1, "all 64 native loading sources removed; owner source survives"); report("stopped64"); });
                }
                case 6 -> {
                    for (var id : ids) require(mc.level.getPlayerByUUID(id) == null && mc.getConnection().getPlayerInfo(id) == null && PigmeeClientIdentity.variant(id) == null, "client entity/profile/identity removed with body");
                    server(() -> {
                        for (int i = 0; i < ids.size(); i++) {
                            var actor = manager().activate(ids.get(i)); require(actor.getInventory().getItem(0).getCount() == i + 1, "dormant restore keeps all 64 exact inventories");
                        }
                        require(manager().activeCount() == 64 && ticketSources() == 65, "all 64 native sources restored exactly once"); report("restored64");
                    });
                }
                case 7 -> {
                    for (int i = 0; i < ids.size(); i++) require(mc.level.getPlayerByUUID(ids.get(i)) != null && PigmeeClientIdentity.variant(ids.get(i)) == (i == 9 ? PigmeeVariant.NORMAL : PigmeeVariant.values()[i % 3]), "restored client identity index=" + i);
                    server(() -> { for (var id : ids) manager().deactivate(id); require(manager().activeCount() == 0 && ticketSources() == 1, "second teardown releases all native sources"); });
                }
                case 8 -> { metadataBounds(); finish(null); return; }
            }
            phase++;
        } catch (Throwable failure) { finish(failure); }
    }
    private static net.minecraft.server.level.ServerPlayer owner() { var mc = Minecraft.getInstance(); return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); }
    private static PigmeeActorManager manager() { return PigmeeWorkstationRuntime.manager(owner().server); }
    private static int ticketSources() {
        try {
            var dm = owner().serverLevel().getChunkSource().chunkMap.getDistanceManager(); var field = net.minecraft.server.level.DistanceManager.class.getDeclaredField("playersPerChunk"); field.setAccessible(true);
            return ((it.unimi.dsi.fastutil.longs.Long2ObjectMap<java.util.Set<net.minecraft.server.level.ServerPlayer>>) field.get(dm)).values().stream().mapToInt(java.util.Set::size).sum();
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static PigmeeMenuStatePacket menu() throws ReflectiveOperationException { var field = PigmeeControlScreen.class.getDeclaredField("menu"); field.setAccessible(true); return (PigmeeMenuStatePacket) field.get(Minecraft.getInstance().screen); }
    private static void report(String phase) {
        var runtime = Runtime.getRuntime(); System.out.println("PIGMEE_CAPACITY_METRIC phase=" + phase + " active=" + manager().activeCount() + " ticketSources=" + ticketSources()
                + " viewDistance=" + owner().server.getPlayerList().getViewDistance() + " simulationDistance=" + owner().server.getPlayerList().getSimulationDistance()
                + " visibleChunks=" + owner().serverLevel().getChunkSource().chunkMap.size()
                + " averageTickMs=" + owner().server.getAverageTickTimeNanos() / 1_000_000.0
                + " heapMiB=" + (runtime.totalMemory() - runtime.freeMemory()) / 1048576);
    }
    private static void metadataBounds() {
        PigmeeClientIdentity.logout(null); var names = new ArrayList<UUID>();
        for (int i = 0; i < 1024; i++) { UUID id = UUID.randomUUID(); names.add(id); PigmeeClientIdentity.accept(new PigmeeIdentityPacket(id, i % 3)); }
        for (int i = 0; i < names.size(); i++) require(PigmeeClientIdentity.variant(names.get(i)) == PigmeeVariant.values()[i % 3], "identity metadata capacity index=" + i);
        UUID extra = UUID.randomUUID(), existing = names.getFirst();
        PigmeeClientIdentity.accept(new PigmeeIdentityPacket(extra, 0)); require(PigmeeClientIdentity.variant(extra) == null, "1025th identity metadata is bounded");
        PigmeeClientIdentity.accept(new PigmeeIdentityPacket(existing, 2)); require(PigmeeClientIdentity.variant(existing) == PigmeeVariant.CREATIVE, "existing identity updates at capacity");
        PigmeeClientIdentity.accept(new PigmeeIdentityPacket(existing, 99)); require(PigmeeClientIdentity.variant(existing) == PigmeeVariant.CREATIVE, "invalid variant cannot replace valid identity");
        PigmeeClientIdentity.accept(new PigmeeIdentityPacket(existing, -1)); PigmeeClientIdentity.accept(new PigmeeIdentityPacket(existing, -1));
        PigmeeClientIdentity.accept(new PigmeeIdentityPacket(extra, 0)); require(PigmeeClientIdentity.variant(existing) == null && PigmeeClientIdentity.variant(extra) == PigmeeVariant.NORMAL, "removal frees one metadata slot without duplicating it");
        PigmeeClientIdentity.logout(null);
        for (var id : names) require(PigmeeClientIdentity.variant(id) == null, "logout clears all metadata");
        require(PigmeeClientIdentity.variant(extra) == null, "logout clears replacement metadata");
        PigmeeClientIdentity.accept(new PigmeeIdentityPacket(extra, 0)); require(PigmeeClientIdentity.variant(extra) == PigmeeVariant.NORMAL, "fresh session accepts identity after clearing full map"); PigmeeClientIdentity.logout(null);
    }
    private static void server(Runnable work) { pending = new CompletableFuture<>(); var result = pending; Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { work.run(); result.complete(null); } catch (Throwable failure) { result.completeExceptionally(failure); } }); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void finish(Throwable failure) {
        done = true; var mc = Minecraft.getInstance(); String result = failure == null ? "PIGMEE_CAPACITY_CLIENT_PASS: default64/65 refusal, 64 client identities/profiles, independent inventory, 200 native ticks per body, slot reuse, dormant restore, repeated native loading teardown, 1024/1025 metadata limits and logout clearing" : "PIGMEE_CAPACITY_CLIENT_FAIL phase=" + phase + ": " + failure;
        System.out.println(result); if (failure != null) failure.printStackTrace();
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-capacity-client-result.txt"), result); } catch (Exception ignored) { }
        mc.stop();
    }
}

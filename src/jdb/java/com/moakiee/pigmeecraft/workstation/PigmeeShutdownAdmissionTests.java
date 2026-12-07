package com.moakiee.pigmeecraft.workstation;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Native halt, leave and stopping callbacks followed by a second real JVM. */
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeShutdownAdmissionTests {
    private static final UUID OWNER = UUID.fromString("32604d45-6f49-40b7-9503-7c2d219fb06e");
    private static final Vec3 POS = new Vec3(12004.5, 96, 12002.5);
    private static final ArrayList<String> failures = new ArrayList<>();
    private static int ticks;
    private static boolean ready, left;
    private static UUID id;
    private static PigmeeActorManager manager;
    private static String phase() { return System.getProperty("pigmeecraft.pigmeeRestartPhase", ""); }
    private static boolean enabled() { return phase().equals("prepare_admission") || phase().equals("verify_admission"); }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (!enabled()) return;
        var server = event.getServer();
        try {
            ticks++; manager = PigmeeWorkstationRuntime.manager(server); var level = server.overworld();
            check(server.getPlayerList().getPlayerCount() == 0, "no real or spoofed login");
            var file = server.getWorldPath(LevelResource.ROOT).resolve("pigmee-admission-id.txt");
            if (ticks == 1) {
                if (phase().equals("prepare_admission")) {
                    check(manager.ids().isEmpty(), "fresh admission shutdown world");
                    for (int x = 12000; x < 12012; x++) for (int z = 12000; z < 12008; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, 95, z), Blocks.STONE.defaultBlockState());
                        for (int y = 96; y <= 102; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                    level.setDayTime(6000); var actor = manager.create(OWNER, level, POS, 0); id = actor.getUUID();
                    actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7)); Files.writeString(file, id.toString());
                } else {
                    id = UUID.fromString(Files.readString(file)); var actor = manager.active(id);
                    check(manager.ids().size() == 1 && actor != null && manager.activate(id) == actor, "one original identity and body restored");
                    check(actor.owner().equals(OWNER) && actor.getInventory().getItem(0).is(Items.DIAMOND) && actor.getInventory().getItem(0).getCount() == 7, "same owner and exact inventory restored");
                }
            }
            if (ticks == 30) {
                check(manager.activeCount() == 1 && manager.ids().size() == 1, "single actor before native halt");
                ready = true; server.halt(false);
                if (phase().equals("prepare_admission")) attempts("after halt before stopping");
            }
            if (ticks > 100) throw new AssertionError("admission probe exceeded tick budget");
        } catch (Throwable failure) { failures.add("tick: " + failure); failure.printStackTrace(); server.halt(false); }
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (!phase().equals("prepare_admission") || !ready || left || !event.getEntity().getUUID().equals(id)) return;
        left = true;
        try {
            check(event.getLevel().getServer().isSameThread() && !event.getLevel().getServer().isRunning(), "native leave callback runs during halt on server thread");
            attempts("native entity leave");
        } catch (Throwable failure) { failures.add("leave: " + failure); }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void stopping(ServerStoppingEvent event) {
        if (!phase().equals("prepare_admission") || !ready) return;
        attempts("after workstation stopping");
        try {
            var restored = manager.activate(id); failures.add("activation accepted after workstation stopping"); manager.deactivate(restored.getUUID());
        } catch (IllegalStateException expected) { }
        catch (Throwable failure) { failures.add("stopping activation: " + failure); }
    }
    private static void attempts(String stage) {
        var level = manager.active(id) == null ? net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer().overworld() : manager.active(id).serverLevel();
        try {
            var created = manager.create(OWNER, level, POS.add(1, 0, 0), 0); failures.add("create accepted " + stage); manager.deactivate(created.getUUID());
        } catch (IllegalStateException expected) { }
        catch (Throwable failure) { failures.add("create " + stage + ": " + failure); }
        try { manager.prepare(OWNER, level, POS, 0, PigmeeVariant.NORMAL); failures.add("prepare accepted " + stage); }
        catch (IllegalStateException expected) { }
        catch (Throwable failure) { failures.add("prepare " + stage + ": " + failure); }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void stopped(ServerStoppedEvent event) {
        if (!enabled()) return;
        try {
            check(ready && manager != null && manager.ids().size() == 1 && manager.activeCount() == 0, "shutdown retains one identity with no orphan body");
            check(!phase().equals("prepare_admission") || left, "native actor leave callback observed");
            check(failures.isEmpty(), failures.toString());
            check(manager.store.records.get(id).state == PigmeeActorStore.State.ACTIVE && manager.store.records.get(id).playerData.getList("Inventory", 10).getCompound(0).getInt("count") == 7, "shutdown snapshot retains original active state and seven diamonds");
            check(!Files.exists(event.getServer().getWorldPath(LevelResource.ROOT).resolve("data/pigmeecraft_pigmee_p0.running")), "clean shutdown guard cleared after disk verification");
            System.out.println(phase().equals("prepare_admission") ? "PIGMEE_ADMISSION_SHUTDOWN_PREPARE_PASS: halted loop, native leave and stopping callbacks reject new preparation/create/activation; one clean inventory" : "PIGMEE_ADMISSION_SHUTDOWN_VERIFY_PASS: same stable identity and seven diamonds restored in a second JVM; one body and clean stop");
        } catch (Throwable failure) { System.out.println("PIGMEE_ADMISSION_SHUTDOWN_FAIL: " + failure + " failures=" + failures); failure.printStackTrace(); }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}

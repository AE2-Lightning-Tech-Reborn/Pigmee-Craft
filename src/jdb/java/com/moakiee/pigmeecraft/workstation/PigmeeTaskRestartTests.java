package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeTaskRestartTests {
    private static final UUID OWNER = UUID.fromString("daa5d7ba-1cef-4da2-a58d-9249d6c5ed1f");
    private static int ticks; private static boolean failed; private static PigmeeServerPlayer actor; private static JsonObject lease, first, second, mutation;
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        String phase = System.getProperty("pigmeecraft.pigmeeRestartPhase", ""); if (!phase.startsWith("tasks_")) return;
        var server = event.getServer(); if (failed) return;
        try {
            ticks++; var manager = PigmeeWorkstationRuntime.manager(server); var commands = manager.commands(); var level = server.overworld(); var file = server.getWorldPath(LevelResource.ROOT).resolve("pigmee-task-restart.json");
            check(server.getPlayerList().getPlayerCount() == 0, "task probe has no real client");
            if (phase.equals("tasks_prepare")) {
                if (ticks == 1) {
                    check(manager.ids().isEmpty(), "fresh diagnostic world"); var pos = new BlockPos(50008, 100, 50008);
                    for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) level.setBlockAndUpdate(pos.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                    actor = manager.create(OWNER, level, Vec3.atBottomCenterOf(pos), 0); PigmeeNativeServicesTests.profileCache(actor); actor.setNoGravity(true); actor.getInventory().setItem(0, new ItemStack(Items.WOODEN_PICKAXE)); actor.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 7));
                    level.setBlockAndUpdate(pos.north(2), Blocks.STONE.defaultBlockState()); lease = commands.execute(OWNER, PigmeeCommandGameTests.request(commands, "pigmee.acquire", actor.getUUID())); check(status(lease).equals("COMPLETED"), "lease");
                }
                if (ticks == 10) { var wait = PigmeeCommandGameTests.controlled(commands, "pigmee.wait", actor.getUUID(), lease); wait.addProperty("ticks", 2); first = commands.execute(OWNER, wait); check(status(first).equals("ACCEPTED"), "first wait accepted"); }
                if (ticks == 20) { var query = PigmeeCommandGameTests.request(commands, "pigmee.task_status", actor.getUUID()); query.add("task_id", first.get("task_id")); check(status(commands.execute(OWNER, query)).equals("COMPLETED"), "completed history before new task"); }
                if (ticks == 25) {
                    mutation = PigmeeCommandGameTests.controlled(commands, "pigmee.break", actor.getUUID(), lease); var pos = actor.blockPosition().north(2); mutation.addProperty("dimension", level.dimension().location().toString()); mutation.addProperty("x", pos.getX()); mutation.addProperty("y", pos.getY()); mutation.addProperty("z", pos.getZ()); mutation.addProperty("face", "south"); second = commands.execute(OWNER, mutation); check(status(second).equals("RUNNING"), "native mining is running");
                }
                if (ticks == 30) { var record = new JsonObject(); record.addProperty("actor_id", actor.getUUID().toString()); record.add("first", first); record.add("second", second); record.add("mutation", mutation); Files.writeString(file, record.toString()); check(level.getBlockState(actor.blockPosition().north(2)).is(Blocks.STONE), "unfinished mining leaves target"); System.out.println("PIGMEE_TASKS_PREPARE_PASS: completed wait and unfinished native mining saved"); server.halt(false); }
            } else if (phase.equals("tasks_verify") && ticks == 70) {
                var record = PigmeeHttpEndpoint.parse(Files.readString(file)); var id = UUID.fromString(record.get("actor_id").getAsString()); actor = manager.active(id); check(actor != null && manager.ids().size() == 1, "one restored body");
                for (String name : new String[]{"first", "second"}) { var query = PigmeeCommandGameTests.request(commands, "pigmee.task_status", id); query.add("task_id", record.getAsJsonObject(name).get("task_id")); var response = commands.execute(OWNER, query); check(status(response).equals(name.equals("first") ? "COMPLETED" : "CANCELED") && response.get("restored_diagnostic").getAsBoolean(), "persisted task outcome " + response); check(commands.execute(OWNER, query).equals(response), "stable diagnostic query"); }
                check(status(commands.execute(OWNER, record.getAsJsonObject("mutation"))).equals("STALE_SERVER"), "old mining mutation is not replayed");
                check(level.getBlockState(actor.blockPosition().north(2)).is(Blocks.STONE) && actor.getMainHandItem().getDamageValue() == 0 && actor.getInventory().getItem(9).getCount() == 7 && !actor.hasControlInput(), "restart retains one inventory and no delayed mining");
                System.out.println("PIGMEE_TASKS_VERIFY_PASS: persisted history, old request rejected, no duplicated or delayed world mutation"); server.halt(false);
            }
        } catch (Throwable failure) { failed = true; failure.printStackTrace(); System.exit(2); }
    }
    private static String status(JsonObject response) { return response.get("status").getAsString(); }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
}

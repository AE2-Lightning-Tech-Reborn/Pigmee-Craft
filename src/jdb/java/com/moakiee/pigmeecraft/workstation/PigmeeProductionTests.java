package com.moakiee.pigmeecraft.workstation;

import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Builds a mirrored furnace line using only the public command surface after fixture setup. */
@GameTestHolder("pigmeecraft_pigmee_production")
@PrefixGameTestTemplate(false)
public final class PigmeeProductionTests {
    @GameTest(template = "empty", timeoutTicks = 1800)
    public static void eastLineConsumesMaterialsAndReturnsGlass(GameTestHelper h) { new Line(h, 1, 32008).build(); }
    @GameTest(template = "empty", timeoutTicks = 1800)
    public static void westLineUsesMirroredNativeFacing(GameTestHelper h) { new Line(h, -1, 32104).build(); }

    static class Line {
        final GameTestHelper h;
        final int sign;
        final BlockPos base, machine;
        final PigmeeActorManager manager;
        final PigmeeCommandDispatcher dispatcher;
        final UUID owner = UUID.randomUUID();
        final PigmeeServerPlayer actor;
        final JsonObject lease;
        final appeng.api.parts.IPart terminal;
        String phase = "setup";
        Line(GameTestHelper h, int sign, int coordinate) {
            this.h = h; this.sign = sign; base = new BlockPos(coordinate, 103, coordinate); machine = base.offset(sign, -3, 0);
            manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); dispatcher = manager.commands();
            for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
                h.getLevel().setBlockAndUpdate(base.offset(x, -4, z), Blocks.STONE.defaultBlockState());
                for (int y = -3; y <= 5; y++) h.getLevel().setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            actor = manager.activate(manager.prepare(owner, h.getLevel(), new Vec3(base.getX() + sign * 3 + .5, 100, base.getZ() - 2.5), 0, PigmeeVariant.NORMAL).id);
            lease = dispatcher.execute(owner, PigmeeCommandGameTests.request(dispatcher, "pigmee.acquire", actor.getUUID())); expect(lease, "COMPLETED");
            actor.getInventory().setItem(0, new ItemStack(Items.SAND, 2)); actor.getInventory().setItem(1, new ItemStack(Items.COAL));
            actor.getInventory().setItem(2, AEItems.BLANK_PATTERN.stack()); actor.getInventory().setItem(3, AEBlocks.INTERFACE.stack());
            actor.getInventory().setItem(4, new ItemStack(Items.HOPPER)); actor.getInventory().setItem(5, new ItemStack(machineBlock()));
            actor.getInventory().setItem(6, AEBlocks.PATTERN_PROVIDER.stack());
            for (int y = -3; y <= 0; y++) {
                var pos = base.offset(0, y, 0); h.getLevel().setBlockAndUpdate(pos, AEBlocks.CABLE_BUS.block().defaultBlockState());
                var bus = (appeng.blockentity.networking.CableBusBlockEntity) h.getLevel().getBlockEntity(pos);
                bus.addPart(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT), null, actor);
            }
            var bus = (appeng.blockentity.networking.CableBusBlockEntity) h.getLevel().getBlockEntity(base);
            terminal = bus.addPart(AEParts.PATTERN_ENCODING_TERMINAL.asItem(), Direction.NORTH, actor);
            h.getLevel().setBlockAndUpdate(base.south(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            h.getLevel().setBlockAndUpdate(base.above(), AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
            var drivePos = base.offset(-sign, 0, 0); h.getLevel().setBlockAndUpdate(drivePos, AEBlocks.DRIVE.block().defaultBlockState());
            var drive = (appeng.blockentity.storage.DriveBlockEntity) h.getLevel().getBlockEntity(drivePos);
            h.assertTrue(drive.getInternalInventory().insertItem(0, AEItems.ITEM_CELL_1K.stack(), false).isEmpty(), "ME cell inserted");
            h.getLevel().setBlockAndUpdate(base.offset(sign * 3, -3, 0), Blocks.STONE.defaultBlockState());
            for (int y = -3; y <= -2; y++) h.getLevel().setBlockAndUpdate(base.offset(sign * 4, y, 0), Blocks.STONE.defaultBlockState());
        }
        JsonObject request(String operation) { return PigmeeCommandGameTests.controlled(dispatcher, operation, actor.getUUID(), lease); }
        JsonObject execute(JsonObject request) { return dispatcher.execute(owner, request); }
        JsonObject execute(String operation) { return execute(request(operation)); }
        void expect(JsonObject response, String status) { h.assertTrue(PigmeeCommandGameTests.status(response).equals(status), phase + " expected " + status + ": " + response + " actor=" + actor.position()); }
        void later(Runnable action) { h.runAfterDelay(2, action); }
        void move(BlockPos pos, Runnable next) {
            phase = "move " + pos; var command = request("pigmee.move_to"); command.addProperty("dimension", "minecraft:overworld");
            command.addProperty("x", pos.getX()); command.addProperty("y", pos.getY()); command.addProperty("z", pos.getZ());
            var response = execute(command); expect(response, "ACCEPTED"); pollMove(response.get("task_id").getAsString(), next, 0);
        }
        void pollMove(String task, Runnable next, int tries) {
            h.runAfterDelay(5, () -> {
                expect(execute("pigmee.heartbeat"), "COMPLETED"); var query = request("pigmee.task_status"); query.addProperty("task_id", task); var response = execute(query);
                if ((PigmeeCommandGameTests.status(response).equals("PLANNING") || PigmeeCommandGameTests.status(response).equals("RUNNING")) && tries < 120) { pollMove(task, next, tries + 1); return; }
                expect(response, "COMPLETED"); later(next);
            });
        }
        void select(int slot, Runnable next) { var command = request("pigmee.select_slot"); command.addProperty("slot", slot); expect(execute(command), "COMPLETED"); later(next); }
        void use(Vec3 target, boolean sneak, Runnable next) {
            var delta = target.subtract(actor.getEyePosition()); var command = request("pigmee.interact"); command.addProperty("action", 1);
            command.addProperty("yaw", Math.toDegrees(Math.atan2(-delta.x, delta.z))); command.addProperty("pitch", -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z))));
            command.addProperty("sneaking", sneak); expect(execute(command), "COMPLETED"); later(next);
        }
        void place(int slot, BlockPos support, net.minecraft.world.level.block.Block expected, Runnable next) {
            phase = "place " + expected; select(slot, () -> use(new Vec3(support.getX() + .5, support.getY() + .999, support.getZ() + .5), true, () -> {
                h.assertTrue(h.getLevel().getBlockState(support.above()).is(expected) && actor.getInventory().getItem(slot).isEmpty(), phase + " consumes one block at " + support.above()); next.run();
            }));
        }
        void close(Runnable next) { expect(execute("pigmee.menu_close"), "COMPLETED"); later(next); }
        void menu(Consumer<JsonObject> next) { menuPage(0, new JsonArray(), next); }
        void menuPage(int offset, JsonArray slots, Consumer<JsonObject> next) {
            var command = request("pigmee.menu"); command.addProperty("offset", offset); var response = execute(command); expect(response, "COMPLETED"); slots.addAll(response.getAsJsonArray("slots"));
            if (response.has("next_offset")) { later(() -> menuPage(response.get("next_offset").getAsInt(), slots, next)); return; }
            response.add("slots", slots); later(() -> next.accept(response));
        }
        void click(Predicate<JsonObject> match, Runnable next) {
            menu(snapshot -> {
                var found = snapshot.getAsJsonArray("slots").asList().stream().map(element -> element.getAsJsonObject()).filter(match).findFirst();
                h.assertTrue(found.isPresent(), phase + " slot not found; menu slots=" + snapshot.getAsJsonArray("slots").size());
                var command = request("pigmee.menu_click"); for (var key : new String[]{"window", "revision", "menu_id"}) command.add(key, snapshot.get(key));
                command.add("slot", found.orElseThrow().get("slot")); command.addProperty("button", 0); expect(execute(command), "COMPLETED"); later(next);
            });
        }
        void build() {
            move(base.offset(sign * 3, -2, 0), () -> place(3, machine.below(), AEBlocks.INTERFACE.block(), this::buildMachine));
        }
        void buildMachine() { place(4, machine, Blocks.HOPPER, () -> place(5, machine.above(), machineBlock(), () -> loadFuel(this::buildProvider))); }
        void buildProvider() { move(base.offset(sign * 4, -1, 0), () -> place(6, machine.above(2), AEBlocks.PATTERN_PROVIDER.block(), () -> move(base.offset(0, -3, -2), this::encode))); }
        net.minecraft.world.level.block.Block machineBlock() { return Blocks.FURNACE; }
        void loadFuel(Runnable next) {
            phase = "load furnace fuel"; use(Vec3.atCenterOf(machine.above(2)), false,
                () -> click(slot -> slot.get("inventory_index").getAsInt() == 1,
                    () -> click(slot -> slot.get("slot").getAsInt() == 1, () -> close(next))));
        }
        void verifyFacing() { h.assertTrue(h.getLevel().getBlockState(machine.above(2)).getValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING) == (sign > 0 ? Direction.EAST : Direction.WEST), "furnace placement follows mirrored actor facing"); }
        String diagnostics() { return ""; }
        void openTerminal(Runnable next) { select(6, () -> use(new Vec3(base.getX() + .5, base.getY() + .5, base.getZ() + .01), false, next)); }
        void encode() {
            phase = "native encoding terminal"; openTerminal(() -> click(slot -> slot.get("inventory_index").getAsInt() == 2,
                () -> click(slot -> slot.has("semantic") && slot.get("semantic").getAsString().equals(appeng.menu.SlotSemantics.BLANK_PATTERN.id()), () -> {
                    phase = "recipe-derived glass pattern"; var command = request("ae2.encode_pattern"); command.addProperty("mode", "PROCESSING"); command.addProperty("recipe_id", "minecraft:glass");
                    var inputs = new JsonArray(); var input = new JsonObject(); input.addProperty("slot", 0); input.addProperty("amount", 1); inputs.add(input); command.add("inputs", inputs); expect(execute(command), "COMPLETED");
                    later(() -> click(slot -> slot.has("semantic") && slot.get("semantic").getAsString().equals(appeng.menu.SlotSemantics.ENCODED_PATTERN.id()), () -> close(this::install)));
                })));
        }
        void install() {
            phase = "install real encoded pattern"; use(Vec3.atCenterOf(base.offset(sign, 0, 0)), false,
                () -> click(slot -> slot.get("inventory_index").getAsInt() >= 0 && slot.get("item").getAsString().equals("ae2:processing_pattern"), () -> {
                    var command = request("ae2.install_pattern"); command.addProperty("provider_slot", 0); expect(execute(command), "COMPLETED"); later(() -> close(() -> openTerminal(this::order)));
                }));
        }
        void order() {
            phase = "deposit sand and order glass"; var deposit = request("ae2.transfer"); deposit.addProperty("direction", "deposit"); deposit.addProperty("slot", 0); deposit.addProperty("amount", 2); expect(execute(deposit), "COMPLETED");
            h.runAfterDelay(30, () -> {
                var inventory = execute("ae2.inventory"); expect(inventory, "COMPLETED");
                var glass = inventory.getAsJsonArray("items").asList().stream().map(element -> element.getAsJsonObject()).filter(item -> item.get("item").getAsString().equals("minecraft:glass")).findFirst();
                h.assertTrue(glass.isPresent(), "installed provider exposes glass craftable " + inventory);
                later(() -> { var plan = request("ae2.plan_craft"); plan.add("key_id", glass.orElseThrow().get("key_id")); plan.addProperty("amount", 2); var response = execute(plan); expect(response, "ACCEPTED"); pollPlan(response.get("task_id").getAsString(), 0); });
            });
        }
        JsonObject task(String id) { var query = request("ae2.task_status"); query.addProperty("task_id", id); return execute(query); }
        void pollPlan(String id, int tries) {
            h.runAfterDelay(5, () -> {
                expect(execute("pigmee.heartbeat"), "COMPLETED"); var response = task(id);
                if (PigmeeCommandGameTests.status(response).equals("RUNNING") && tries < 50) { pollPlan(id, tries + 1); return; }
                expect(response, "PLANNED"); h.assertTrue(!response.get("simulation").getAsBoolean(), "available sand satisfies plan");
                later(() -> { var command = request("ae2.craft"); command.addProperty("task_id", id); var submitted = execute(command); expect(submitted, "ACCEPTED"); h.assertTrue(execute(command).equals(submitted), "submission retry cannot duplicate the order"); later(() -> close(() -> pollProduct(id, 0))); });
            });
        }
        void pollProduct(String id, int tries) {
            h.runAfterDelay(10, () -> {
                expect(execute("pigmee.heartbeat"), "COMPLETED"); var response = task(id);
                if (PigmeeCommandGameTests.status(response).equals("RUNNING") && tries < 80) { pollProduct(id, tries + 1); return; }
                phase = "completed glass line " + diagnostics(); expect(response, "COMPLETED");
                var grid = terminal.getGridNode().getGrid();
                var stacks = grid.getStorageService().getInventory().getAvailableStacks();
                h.assertTrue(stacks.get(AEItemKey.of(Items.GLASS)) == 2 && stacks.get(AEItemKey.of(Items.SAND)) == 0, "two actual glass returned to ME and two sand consumed");
                h.assertTrue(h.getLevel().getBlockState(machine.above()).getValue(HopperBlock.FACING) == Direction.DOWN, "native hopper faces down into interface");
                verifyFacing();
                for (int i = 0; i <= 6; i++) h.assertTrue(actor.getInventory().getItem(i).isEmpty(), "initial slot consumed " + i);
                var provider = (appeng.blockentity.crafting.PatternProviderBlockEntity) h.getLevel().getBlockEntity(base.offset(sign, 0, 0));
                h.assertTrue(provider.getLogic().getPatternInv().getStackInSlot(0).getCount() == 1, "one native pattern stays installed");
                manager.deactivate(actor.getUUID()); h.succeed();
            });
        }
    }
}

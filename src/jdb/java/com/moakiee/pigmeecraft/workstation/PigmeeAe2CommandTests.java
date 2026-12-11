package com.moakiee.pigmeecraft.workstation;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.menu.SlotSemantics;
import appeng.menu.me.items.CraftingTermMenu;
import appeng.menu.me.items.PatternEncodingTermMenu;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.moakiee.pigmeecraft.blockentity.PigmeeSynthesisStationBlockEntity;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.menu.PigmeeSynthesisStationMenu;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_ae2_commands")
@PrefixGameTestTemplate(false)
@net.neoforged.fml.common.EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeAe2CommandTests {
    private static final java.util.Map<UUID, Runnable> CONFIG_HOOKS = new java.util.HashMap<>();
    @net.neoforged.bus.api.SubscribeEvent public static void configurationHook(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        var hook = CONFIG_HOOKS.get(event.getEntity().getUUID()); if (hook != null) hook.run();
    }
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void observeDistinctPartsAtOneCoordinate(GameTestHelper h) {
        var f = new Fixture(h);
        h.getLevel().setBlockAndUpdate(f.pos, AEBlocks.CABLE_BUS.block().defaultBlockState());
        var bus = (appeng.blockentity.networking.CableBusBlockEntity) h.getLevel().getBlockEntity(f.pos);
        bus.addPart(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT), null, f.actor);
        bus.addPart(AEParts.PATTERN_ENCODING_TERMINAL.asItem(), Direction.NORTH, f.actor);
        bus.addPart(AEParts.CRAFTING_TERMINAL.asItem(), Direction.SOUTH, f.actor);
        var request = f.request("pigmee.inspect"); request.addProperty("dimension", h.getLevel().dimension().location().toString());
        request.addProperty("kind", "ae2_part"); request.addProperty("x", f.pos.getX()); request.addProperty("y", f.pos.getY()); request.addProperty("z", f.pos.getZ());
        request.addProperty("face", "north"); var north = f.execute(request); f.expect(north, "COMPLETED");
        request.addProperty("face", "south"); var south = f.execute(request); f.expect(south, "COMPLETED");
        h.assertTrue(!north.getAsJsonObject("target").get("part").equals(south.getAsJsonObject("target").get("part")), "same coordinate preserves two distinct face identities");
        request.addProperty("face", "center"); var center = f.execute(request); f.expect(center, "COMPLETED");
        h.assertTrue(center.getAsJsonObject("target").get("face").getAsString().equals("center") && center.has("nbt"), "center cable independently inspected");
        request.addProperty("face", "up"); f.expect(f.execute(request), "TARGET_CHANGED");
        request.addProperty("face", "invalid"); f.expect(f.execute(request), "INVALID_REQUEST");
        f.finish();
    }
    private static int coordinate = 28008;
    @GameTest(template = "empty", timeoutTicks = 90)
    public static void editablePackageValidatesAllStepsAndReadsBack(GameTestHelper h) {
        var f = new Fixture(h); h.getLevel().setBlockAndUpdate(f.pos, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        var provider = (appeng.blockentity.crafting.PatternProviderBlockEntity) h.getLevel().getBlockEntity(f.pos);
        f.actor.containerMenu = new appeng.menu.implementations.PatternProviderMenu(appeng.menu.implementations.PatternProviderMenu.TYPE, 1, f.actor.getInventory(), provider);
        var describe = f.request("configuration.describe"); describe.addProperty("adapter_id", "ae2.settings"); var snapshot = f.execute(describe); f.expect(snapshot, "COMPLETED");
        var pack = snapshot.getAsJsonObject("template").deepCopy();
        for (var element : snapshot.getAsJsonArray("settings")) {
            var setting = element.getAsJsonObject(); if (setting.getAsJsonArray("allowed").size() < 2 || pack.getAsJsonArray("steps").size() == 2) continue;
            var step = new JsonObject(); step.add("setting", setting.get("name")); step.add("expected_value", setting.get("value"));
            step.add("value", setting.getAsJsonArray("allowed").asList().stream().filter(value -> !value.equals(setting.get("value"))).findFirst().orElseThrow()); pack.getAsJsonArray("steps").add(step);
        }
        h.assertTrue(pack.getAsJsonArray("steps").size() == 2, "provider offers two editable native settings");
        h.runAtTickTime(5, () -> {
            var invalid = pack.deepCopy(); invalid.getAsJsonArray("steps").get(1).getAsJsonObject().addProperty("value", "invented");
            var command = f.request("configuration.apply"); command.add("pack", invalid); f.expect(f.execute(command), "INVALID_REQUEST");
        });
        h.runAtTickTime(10, () -> { var command = f.request("configuration.apply"); var wrong = pack.deepCopy(); wrong.addProperty("mod_version", "other-version"); command.add("pack", wrong); f.expect(f.execute(command), "VERSION_MISMATCH"); });
        h.runAtTickTime(15, () -> {
            var command = f.request("pigmee.configure"); command.add("pack", pack); var response = f.execute(command); f.expect(response, "COMPLETED");
            h.assertTrue(response.get("completed_steps").getAsInt() == 2 && response.getAsJsonArray("steps").size() == 2 && f.execute(command).equals(response), "two read-back native settings and one receipt");
        });
        h.runAtTickTime(20, () -> { var command = f.request("configuration.apply"); command.add("pack", pack); f.expect(f.execute(command), "STALE_STATE"); f.finish(); });
    }
    @GameTest(template = "empty", timeoutTicks = 90)
    public static void memoryCardCaptureAndApplyUseRealNativeItem(GameTestHelper h) {
        var f = new Fixture(h); h.getLevel().setBlockAndUpdate(f.pos, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        var source = (appeng.blockentity.crafting.PatternProviderBlockEntity) h.getLevel().getBlockEntity(f.pos);
        source.getConfigManager().putSetting(appeng.api.config.Settings.BLOCKING_MODE, appeng.api.config.YesNo.YES);
        f.actor.getInventory().setItem(0, AEItems.MEMORY_CARD.stack());
        var request = f.request("configuration.describe"); request.addProperty("adapter_id", "ae2.memory_card"); request.addProperty("dimension", h.getLevel().dimension().location().toString());
        request.addProperty("x", f.pos.getX()); request.addProperty("y", f.pos.getY()); request.addProperty("z", f.pos.getZ()); request.addProperty("face", "north");
        var snapshot = f.execute(request); f.expect(snapshot, "COMPLETED");
        var cardRequest = request.deepCopy(); for (String field : new String[]{"package_version", "mod_version", "machine_family", "expected_state"}) cardRequest.add(field, snapshot.get(field)); cardRequest.addProperty("operation", "configuration.apply");
        h.runAtTickTime(5, () -> {
            cardRequest.addProperty("request_id", UUID.randomUUID().toString()); cardRequest.addProperty("mode", "capture"); var response = f.execute(cardRequest); f.expect(response, "COMPLETED");
            h.assertTrue(f.actor.getMainHandItem().get(appeng.api.ids.AEComponents.EXPORTED_SETTINGS).get(appeng.api.config.Settings.BLOCKING_MODE.getName()).equals("YES") && f.execute(cardRequest).equals(response), "actual memory card captures once");
            source.getConfigManager().putSetting(appeng.api.config.Settings.BLOCKING_MODE, appeng.api.config.YesNo.NO);
        });
        h.runAtTickTime(10, () -> {
            cardRequest.addProperty("request_id", UUID.randomUUID().toString()); cardRequest.addProperty("mode", "apply"); f.expect(f.execute(cardRequest), "COMPLETED");
            h.assertTrue(source.getConfigManager().getSetting(appeng.api.config.Settings.BLOCKING_MODE) == appeng.api.config.YesNo.YES && f.actor.getMainHandItem().getCount() == 1, "native card applies settings without creating another item"); f.finish();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativePartCardKeepsOpaqueFrequencyAndOtherParts(GameTestHelper h) {
        var f = new Fixture(h); h.getLevel().setBlockAndUpdate(f.pos, AEBlocks.CABLE_BUS.block().defaultBlockState());
        var bus = (appeng.blockentity.networking.CableBusBlockEntity) h.getLevel().getBlockEntity(f.pos);
        var center = bus.addPart(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT), null, f.actor);
        var tunnel = (appeng.parts.p2p.P2PTunnelPart<?>) bus.addPart(AEParts.ME_P2P_TUNNEL.asItem(), Direction.NORTH, f.actor);
        var other = bus.addPart(AEParts.CRAFTING_TERMINAL.asItem(), Direction.SOUTH, f.actor);
        h.getLevel().setBlockAndUpdate(f.pos.east(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState()); f.actor.getInventory().setItem(0, AEItems.MEMORY_CARD.stack());
        var command = f.request("configuration.describe"); command.addProperty("adapter_id", "ae2.memory_card"); command.addProperty("dimension", h.getLevel().dimension().location().toString());
        command.addProperty("kind", "ae2_part"); command.addProperty("part_face", "north"); command.addProperty("x", f.pos.getX()); command.addProperty("y", f.pos.getY()); command.addProperty("z", f.pos.getZ()); command.addProperty("face", "north"); command.addProperty("hit_z", .01);
        h.runAtTickTime(10, () -> {
            var snapshot = f.execute(command); f.expect(snapshot, "COMPLETED"); for (String field : new String[]{"package_version", "mod_version", "machine_family", "expected_state"}) command.add(field, snapshot.get(field));
        });
        h.runAtTickTime(15, () -> {
            command.addProperty("operation", "configuration.apply"); command.addProperty("request_id", UUID.randomUUID().toString()); command.addProperty("mode", "capture"); f.expect(f.execute(command), "COMPLETED");
            h.assertTrue(f.actor.getMainHandItem().get(appeng.api.ids.AEComponents.EXPORTED_P2P_FREQUENCY) != null, "native capture keeps frequency component without JSON edits");
        });
        h.runAtTickTime(20, () -> {
            command.addProperty("request_id", UUID.randomUUID().toString()); command.addProperty("mode", "apply"); f.expect(f.execute(command), "COMPLETED");
            h.assertTrue(tunnel.getFrequency() == f.actor.getMainHandItem().get(appeng.api.ids.AEComponents.EXPORTED_P2P_FREQUENCY) && bus.getPart(null) == center && bus.getPart(Direction.SOUTH) == other, "native part card reads back opaque frequency and preserves other parts"); f.finish();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void packageRevocationReportsCompletedNativeStep(GameTestHelper h) {
        interruptedPackage(h, false);
    }
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void packageCallbackFailureRetainsCompletedStepAndReceipt(GameTestHelper h) {
        interruptedPackage(h, true);
    }
    private static void interruptedPackage(GameTestHelper h, boolean fail) {
        var f = new Fixture(h); h.getLevel().setBlockAndUpdate(f.pos, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        var provider = (appeng.blockentity.crafting.PatternProviderBlockEntity) h.getLevel().getBlockEntity(f.pos);
        f.actor.containerMenu = new appeng.menu.implementations.PatternProviderMenu(appeng.menu.implementations.PatternProviderMenu.TYPE, 1, f.actor.getInventory(), provider);
        var snapshot = f.execute("configuration.describe"); f.expect(snapshot, "COMPLETED"); var pack = snapshot.getAsJsonObject("template").deepCopy();
        for (var element : snapshot.getAsJsonArray("settings")) {
            var setting = element.getAsJsonObject(); if (setting.getAsJsonArray("allowed").size() < 2 || pack.getAsJsonArray("steps").size() == 2) continue;
            var step = new JsonObject(); step.add("setting", setting.get("name")); step.add("expected_value", setting.get("value")); step.add("value", setting.getAsJsonArray("allowed").asList().stream().filter(value -> !value.equals(setting.get("value"))).findFirst().orElseThrow()); pack.getAsJsonArray("steps").add(step);
        }
        h.runAtTickTime(5, () -> {
            var count = new int[1]; CONFIG_HOOKS.put(f.actor.getUUID(), () -> { if (++count[0] == 3) { if (fail) throw new IllegalStateException("configuration callback fixture"); f.dispatcher.revoke(f.actor.getUUID()); } });
            try {
                var command = f.request("configuration.apply"); command.add("pack", pack); var response = f.execute(command);
                h.assertTrue(!PigmeeCommandGameTests.status(response).equals("COMPLETED") && response.get("completed_steps").getAsInt() == 1 && response.getAsJsonArray("steps").size() == 2, "callback revocation retains the completed first step and stops remaining work: " + response);
                h.assertTrue(f.execute(command).equals(response), "interrupted package replay retains its original receipt");
                var first = pack.getAsJsonArray("steps").get(0).getAsJsonObject(); h.assertTrue(provider.getConfigManager().exportSettings().get(first.get("setting").getAsString()).equals(first.get("value").getAsString()), "completed native mutation remains readable");
            } finally { CONFIG_HOOKS.remove(f.actor.getUUID()); }
            f.finish();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativePartPlacementAndLogicalTargetSelection(GameTestHelper h) {
        var f = new Fixture(h); h.getLevel().setBlockAndUpdate(f.pos, Blocks.STONE.defaultBlockState());
        f.actor.getInventory().setItem(0, new ItemStack(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT), 2));
        var cable = f.request("pigmee.place"); cable.addProperty("dimension", h.getLevel().dimension().location().toString());
        cable.addProperty("x", f.pos.getX()); cable.addProperty("y", f.pos.getY()); cable.addProperty("z", f.pos.getZ()); cable.addProperty("face", "north");
        var placed = f.execute(cable); f.expect(placed, "COMPLETED"); var pos = f.pos.north();
        var bus = (appeng.blockentity.networking.CableBusBlockEntity) h.getLevel().getBlockEntity(pos);
        h.assertTrue(bus != null && bus.getPart(null) != null && f.actor.getMainHandItem().getCount() == 1 && f.execute(cable).equals(placed), "native cable placement consumes one real part once");
        var center = bus.getPart(null); h.getLevel().setBlockAndUpdate(pos.east(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        h.runAtTickTime(5, () -> {
            f.actor.getInventory().setItem(0, new ItemStack(AEParts.CRAFTING_TERMINAL.asItem(), 2));
            var terminal = f.request("pigmee.place"); terminal.addProperty("dimension", h.getLevel().dimension().location().toString()); terminal.addProperty("kind", "ae2_part"); terminal.addProperty("part_face", "center");
            terminal.addProperty("x", pos.getX()); terminal.addProperty("y", pos.getY()); terminal.addProperty("z", pos.getZ()); terminal.addProperty("face", "north"); terminal.addProperty("hit_z", .3125);
            f.expect(f.execute(terminal), "COMPLETED"); h.assertTrue(bus.getPart(Direction.NORTH) != null && bus.getPart(null) == center && f.actor.getMainHandItem().getCount() == 1, "native terminal placement preserves center and consumes one part");
            bus.addPart(AEParts.PATTERN_ENCODING_TERMINAL.asItem(), Direction.SOUTH, f.actor); f.actor.getInventory().setItem(0, ItemStack.EMPTY);
        });
        h.runAtTickTime(10, () -> {
            var wrong = f.request("pigmee.interact"); wrong.addProperty("dimension", h.getLevel().dimension().location().toString()); wrong.addProperty("kind", "ae2_part"); wrong.addProperty("part_face", "south");
            wrong.addProperty("x", pos.getX()); wrong.addProperty("y", pos.getY()); wrong.addProperty("z", pos.getZ()); wrong.addProperty("face", "north"); wrong.addProperty("hit_z", .01);
            f.expect(f.execute(wrong), "TARGET_OCCLUDED"); h.assertTrue(f.actor.containerMenu == f.actor.inventoryMenu, "a north hit cannot open the south component");
        });
        h.runAtTickTime(25, () -> {
            var right = f.request("pigmee.interact"); right.addProperty("dimension", h.getLevel().dimension().location().toString()); right.addProperty("kind", "ae2_part"); right.addProperty("part_face", "north");
            right.addProperty("x", pos.getX()); right.addProperty("y", pos.getY()); right.addProperty("z", pos.getZ()); right.addProperty("face", "north"); right.addProperty("hit_z", .01);
            f.expect(f.execute(right), "COMPLETED"); h.assertTrue(f.actor.containerMenu instanceof CraftingTermMenu && bus.getPart(null) == center && bus.getPart(Direction.SOUTH) != null, "the real north terminal opens without changing the south part or center"); f.finish();
        });
    }
    private static final class Fixture {
        final GameTestHelper h;
        final PigmeeActorManager manager;
        final PigmeeCommandDispatcher dispatcher;
        final UUID owner = UUID.randomUUID();
        final PigmeeServerPlayer actor;
        final JsonObject lease;
        final BlockPos pos;
        boolean reloadBeforeSubmit, reloadChecked;
        Fixture(GameTestHelper h) {
            this.h = h; manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); dispatcher = manager.commands();
            pos = new BlockPos(coordinate, 100, coordinate); coordinate += 32;
            actor = PigmeeCommandGameTests.actor(h, owner, pos.getX()); actor.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() - 2.5, 0, 0);
            lease = dispatcher.execute(owner, PigmeeCommandGameTests.request(dispatcher, "pigmee.acquire", actor.getUUID()));
            h.assertTrue(PigmeeCommandGameTests.status(lease).equals("COMPLETED"), "AI lease acquired");
        }
        JsonObject request(String operation) { return PigmeeCommandGameTests.controlled(dispatcher, operation, actor.getUUID(), lease); }
        JsonObject execute(JsonObject request) { return dispatcher.execute(owner, request); }
        JsonObject execute(String operation) { return execute(request(operation)); }
        void expect(JsonObject response, String expected) { h.assertTrue(PigmeeCommandGameTests.status(response).equals(expected), "expected " + expected + " got " + response); }
        void finish() { manager.deactivate(actor.getUUID()); h.succeed(); }
        PigmeeSynthesisStationBlockEntity station() {
            h.getLevel().setBlockAndUpdate(pos, Ae2Blocks.PIGMEE_SYNTHESIS_STATION.get().defaultBlockState());
            var station = (PigmeeSynthesisStationBlockEntity) h.getLevel().getBlockEntity(pos);
            actor.containerMenu = new PigmeeSynthesisStationMenu(1, actor.getInventory(), station); return station;
        }
    }
    @GameTest(template = "empty", timeoutTicks = 90)
    public static void standaloneStorageTransfersReplayAndRemovedSource(GameTestHelper h) {
        var f = new Fixture(h); f.station(); h.getLevel().setBlockAndUpdate(f.pos.below(), Blocks.CHEST.defaultBlockState());
        var chest = (ChestBlockEntity) h.getLevel().getBlockEntity(f.pos.below()); chest.setItem(0, new ItemStack(Items.DIAMOND, 7));
        f.actor.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 5));
        var inventory = f.execute("ae2.inventory"); f.expect(inventory, "COMPLETED");
        String key = inventory.getAsJsonArray("items").get(0).getAsJsonObject().get("key_id").getAsString();
        h.runAtTickTime(5, () -> {
            var request = f.request("ae2.transfer"); request.addProperty("slot", 1); request.addProperty("amount", 3); request.addProperty("direction", "withdraw"); request.addProperty("key_id", key);
            var response = f.execute(request); f.expect(response, "COMPLETED");
            h.assertTrue(chest.getItem(0).getCount() == 4 && f.actor.getInventory().getItem(1).getCount() == 3, "withdraw debits native storage and credits only actor");
            h.assertTrue(f.execute(request).equals(response) && chest.getItem(0).getCount() == 4, "retry cannot double extract");
        });
        h.runAtTickTime(10, () -> {
            var request = f.request("ae2.transfer"); request.addProperty("slot", 0); request.addProperty("amount", 2); request.addProperty("direction", "deposit"); f.expect(f.execute(request), "COMPLETED");
            h.assertTrue(f.actor.getInventory().getItem(0).getCount() == 3 && chest.getItem(1).is(Items.IRON_INGOT) && chest.getItem(1).getCount() == 2, "deposit consumes real actor items");
            h.getLevel().setBlockAndUpdate(f.pos.below(), Blocks.AIR.defaultBlockState());
        });
        h.runAtTickTime(15, () -> { f.expect(f.execute("ae2.inventory"), "NETWORK_UNAVAILABLE"); f.finish(); });
    }
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void manualCraftAndRuntimeRecipeIdentity(GameTestHelper h) {
        var f = new Fixture(h); var station = f.station();
        station.getSubInventory(appeng.parts.reporting.CraftingTerminalPart.INV_CRAFTING).setItemDirect(0, new ItemStack(Items.OAK_LOG, 2));
        ((CraftingTermMenu) f.actor.containerMenu).slotsChanged(null);
        var query = f.request("recipes.inspect"); query.addProperty("recipe_id", "minecraft:oak_planks"); var inspected = f.execute(query); f.expect(inspected, "COMPLETED");
        h.runAtTickTime(5, () -> {
            var stale = f.request("ae2.craft_manual"); stale.addProperty("recipe_id", "minecraft:oak_planks"); stale.addProperty("expected_recipe_hash", "0".repeat(64)); f.expect(f.execute(stale), "TARGET_CHANGED");
            h.assertTrue(station.getSubInventory(appeng.parts.reporting.CraftingTerminalPart.INV_CRAFTING).getStackInSlot(0).getCount() == 2, "stale recipe hash keeps logs");
        });
        h.runAtTickTime(10, () -> {
            var craft = f.request("ae2.craft_manual"); craft.addProperty("recipe_id", "minecraft:oak_planks");
            craft.add("expected_recipe_hash", inspected.get("recipe_hash"));
            var response = f.execute(craft); f.expect(response, "COMPLETED");
            int output = 0; for (int i = 0; i < 36; i++) if (f.actor.getInventory().getItem(i).is(Items.OAK_PLANKS)) output += f.actor.getInventory().getItem(i).getCount();
            h.assertTrue(output == 8 && station.getSubInventory(appeng.parts.reporting.CraftingTerminalPart.INV_CRAFTING).getStackInSlot(0).isEmpty(), "native shift craft consumes two logs and produces eight planks");
            h.assertTrue(f.execute(craft).equals(response), "craft retry returns original result"); f.finish();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 110)
    public static void nativeEncodingConsumesBlankAndProviderRoundTrip(GameTestHelper h) {
        var f = new Fixture(h);
        h.getLevel().setBlockAndUpdate(f.pos, AEBlocks.CABLE_BUS.block().defaultBlockState());
        var bus = (appeng.blockentity.networking.CableBusBlockEntity) h.getLevel().getBlockEntity(f.pos);
        bus.addPart(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT), null, f.actor);
        h.getLevel().setBlockAndUpdate(f.pos.east(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        var terminal = bus.addPart(AEParts.PATTERN_ENCODING_TERMINAL.asItem(), Direction.NORTH, f.actor);
        h.assertTrue(terminal != null, "real encoding terminal part created");
        var menu = new PatternEncodingTermMenu(2, f.actor.getInventory(), terminal); f.actor.containerMenu = menu;
        f.actor.getInventory().setItem(0, new ItemStack(Items.SAND)); f.actor.getInventory().setItem(1, new ItemStack(Items.GLASS));
        menu.getSlots(SlotSemantics.BLANK_PATTERN).getFirst().set(AEItems.BLANK_PATTERN.stack(2));
        var encode = f.request("ae2.encode_pattern"); encode.addProperty("mode", "PROCESSING");
        var inputs = new JsonArray(); var input = new JsonObject(); input.addProperty("slot", 0); input.addProperty("amount", 1); inputs.add(input);
        var outputs = new JsonArray(); var output = new JsonObject(); output.addProperty("slot", 1); output.addProperty("amount", 1); outputs.add(output);
        encode.add("inputs", inputs); encode.add("outputs", outputs);
        var recipeQuery = f.request("recipes.inspect"); recipeQuery.addProperty("recipe_id", "minecraft:glass"); var inspected = f.execute(recipeQuery); f.expect(inspected, "COMPLETED");
        encode.remove("outputs"); encode.addProperty("recipe_id", "minecraft:glass"); encode.add("expected_recipe_hash", inspected.get("recipe_hash"));
        h.runAtTickTime(55, () -> { f.actor.containerMenu = new PatternEncodingTermMenu(2, f.actor.getInventory(), terminal); var stale = encode.deepCopy(); stale.addProperty("request_id", UUID.randomUUID().toString()); stale.addProperty("expected_recipe_hash", "0".repeat(64)); f.expect(f.execute(stale), "TARGET_CHANGED"); h.assertTrue(((PatternEncodingTermMenu) f.actor.containerMenu).getSlots(SlotSemantics.BLANK_PATTERN).getFirst().getItem().getCount() == 2, "stale recipe does not consume blank pattern"); });
        h.runAtTickTime(60, () -> {
            var activeMenu = new PatternEncodingTermMenu(2, f.actor.getInventory(), terminal);
            f.actor.containerMenu = activeMenu;
            var response = f.execute(encode); f.expect(response, "COMPLETED");
            h.assertTrue(activeMenu.getSlots(SlotSemantics.BLANK_PATTERN).getFirst().getItem().getCount() == 1 && appeng.api.crafting.PatternDetailsHelper.decodePattern(activeMenu.getSlots(SlotSemantics.ENCODED_PATTERN).getFirst().getItem(), h.getLevel()) != null, "native encoder consumes one blank and makes valid processing pattern");
            h.assertTrue(f.execute(encode).equals(response) && activeMenu.getSlots(SlotSemantics.BLANK_PATTERN).getFirst().getItem().getCount() == 1, "encoding retry preserves blank count");
            var pattern = activeMenu.getSlots(SlotSemantics.ENCODED_PATTERN).getFirst().remove(1);
            f.actor.closeContainer();
            h.getLevel().setBlockAndUpdate(f.pos, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
            var provider = (appeng.blockentity.crafting.PatternProviderBlockEntity) h.getLevel().getBlockEntity(f.pos);
            var providerMenu = new appeng.menu.implementations.PatternProviderMenu(appeng.menu.implementations.PatternProviderMenu.TYPE, 3, f.actor.getInventory(), provider);
            f.actor.containerMenu = providerMenu; providerMenu.setCarried(pattern);
        });
        h.runAtTickTime(65, () -> { var install = f.request("ae2.install_pattern"); install.addProperty("provider_slot", 0); f.expect(f.execute(install), "COMPLETED"); });
        h.runAtTickTime(70, () -> { var remove = f.request("ae2.remove_pattern"); remove.addProperty("provider_slot", 0); f.expect(f.execute(remove), "COMPLETED"); h.assertTrue(f.actor.containerMenu.getCarried().getCount() == 1, "retrieval returns unique real pattern"); f.finish(); });
    }
    @GameTest(template = "empty", timeoutTicks = 70)
    public static void configurationRejectsStaleAndInvalidValues(GameTestHelper h) {
        var f = new Fixture(h); h.getLevel().setBlockAndUpdate(f.pos, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        var provider = (appeng.blockentity.crafting.PatternProviderBlockEntity) h.getLevel().getBlockEntity(f.pos);
        f.actor.containerMenu = new appeng.menu.implementations.PatternProviderMenu(appeng.menu.implementations.PatternProviderMenu.TYPE, 4, f.actor.getInventory(), provider);
        var describe = f.execute("configuration.describe"); f.expect(describe, "COMPLETED");
        var setting = provider.getConfigManager().getSettings().stream().filter(candidate -> candidate == appeng.api.config.Settings.BLOCKING_MODE).findFirst().orElseThrow();
        String initial = provider.getConfigManager().exportSettings().get(setting.getName());
        h.runAtTickTime(5, () -> {
            var request = f.request("configuration.apply"); request.addProperty("setting", setting.getName()); request.addProperty("expected_value", "INVALID"); request.addProperty("value", "YES"); f.expect(f.execute(request), "STALE_STATE");
        });
        h.runAtTickTime(10, () -> {
            var request = f.request("configuration.apply"); request.addProperty("setting", setting.getName()); request.addProperty("expected_value", initial); request.addProperty("value", "YES"); f.expect(f.execute(request), "COMPLETED");
            h.assertTrue(provider.getConfigManager().getSetting(appeng.api.config.Settings.BLOCKING_MODE) == appeng.api.config.YesNo.YES, "native setting applied and read back"); f.finish();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 50)
    public static void nativeMenuRejectsActorLeavingInteractionReach(GameTestHelper h) {
        var f = new Fixture(h);
        h.getLevel().setBlockAndUpdate(f.pos, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        var provider = (appeng.blockentity.crafting.PatternProviderBlockEntity) h.getLevel().getBlockEntity(f.pos);
        f.actor.containerMenu = new appeng.menu.implementations.PatternProviderMenu(appeng.menu.implementations.PatternProviderMenu.TYPE, 4, f.actor.getInventory(), provider);
        f.expect(f.execute("pigmee.menu"), "COMPLETED");
        h.runAtTickTime(5, () -> {
            f.actor.moveTo(f.pos.getX() + 8.5, f.pos.getY(), f.pos.getZ() + .5, 0, 0);
            f.expect(f.execute("pigmee.menu"), "TARGET_CHANGED");
            h.assertTrue(f.actor.containerMenu == f.actor.inventoryMenu && provider.getLogic().getPatternInv().getStackInSlot(0).isEmpty(), "out-of-range native menu closes without changing provider");
            f.finish();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void poweredNetworkPlansSubmitsAndReturnsRealProducts(GameTestHelper h) {
        runAutomaticCrafting(h, (actor, pos) -> h.getLevel().setBlockAndUpdate(pos.above(), AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState()));
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void mentalmathCpuTracksTheSubmittedNetworkOrder(GameTestHelper h) {
        runAutomaticCrafting(h, (actor, pos) -> h.getLevel().setBlockAndUpdate(pos.above(), Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get().defaultBlockState()));
    }

    static void runAutomaticCrafting(GameTestHelper h, BiConsumer<PigmeeServerPlayer, BlockPos> buildCpu) {
        runAutomaticCrafting(h, buildCpu, false);
    }
    static void runRecipeReloadCrafting(GameTestHelper h) { runAutomaticCrafting(h, (actor, pos) -> h.getLevel().setBlockAndUpdate(pos.above(), AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState()), true); }
    private static void runAutomaticCrafting(GameTestHelper h, BiConsumer<PigmeeServerPlayer, BlockPos> buildCpu, boolean reload) {
        var f = new Fixture(h); var level = h.getLevel();
        f.reloadBeforeSubmit = reload;
        level.setBlockAndUpdate(f.pos, AEBlocks.CABLE_BUS.block().defaultBlockState());
        var bus = (appeng.blockentity.networking.CableBusBlockEntity) level.getBlockEntity(f.pos);
        bus.addPart(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT), null, f.actor);
        var terminal = bus.addPart(AEParts.CRAFTING_TERMINAL.asItem(), Direction.NORTH, f.actor);
        level.setBlockAndUpdate(f.pos.south(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        buildCpu.accept(f.actor, f.pos);
        level.setBlockAndUpdate(f.pos.west(), AEBlocks.DRIVE.block().defaultBlockState());
        var drive = (appeng.blockentity.storage.DriveBlockEntity) level.getBlockEntity(f.pos.west());
        h.assertTrue(drive.getInternalInventory().insertItem(0, AEItems.ITEM_CELL_1K.stack(), false).isEmpty(), "native drive inventory accepts the cell");
        f.actor.getInventory().setItem(0, new ItemStack(Items.OAK_LOG, 2));
        level.setBlockAndUpdate(f.pos.east(), AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        var provider = (appeng.blockentity.crafting.PatternProviderBlockEntity) level.getBlockEntity(f.pos.east());
        level.setBlockAndUpdate(f.pos.east(2), AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
        var recipe = (net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>) (Object) level.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.parse("minecraft:oak_planks")).orElseThrow();
        var matrix = new ItemStack[9]; java.util.Arrays.fill(matrix, ItemStack.EMPTY); matrix[0] = new ItemStack(Items.OAK_LOG);
        var pattern = appeng.api.crafting.PatternDetailsHelper.encodeCraftingPattern(recipe, matrix, new ItemStack(Items.OAK_PLANKS, 4), false, false);
        f.actor.containerMenu = new appeng.menu.implementations.PatternProviderMenu(appeng.menu.implementations.PatternProviderMenu.TYPE, 5, f.actor.getInventory(), provider);
        f.actor.containerMenu.setCarried(pattern);
        h.runAtTickTime(5, () -> { var install = f.request("ae2.install_pattern"); install.addProperty("provider_slot", 0); f.expect(f.execute(install), "COMPLETED"); f.actor.closeContainer(); });
        h.runAtTickTime(60, () -> {
            var menu = new CraftingTermMenu(6, f.actor.getInventory(), terminal);
            f.actor.containerMenu = menu;
            h.assertTrue(menu.getGridNode().getGrid().getCraftingService().getCpus().size() == 1,
                    "network has exactly the CPU supplied by the test");
            var deposit = f.request("ae2.transfer"); deposit.addProperty("direction", "deposit"); deposit.addProperty("slot", 0); deposit.addProperty("amount", 2);
            var response = f.execute(deposit);
            h.assertTrue(PigmeeCommandGameTests.status(response).equals("COMPLETED"), "deposit result " + response + " drive powered=" + drive.isPowered() + " cell=" + drive.getCellInventory(0)
                    + " storage capacity=" + terminal.getInventory().insert(AEItemKey.of(Items.OAK_LOG), 2, Actionable.SIMULATE, IActionSource.ofPlayer(f.actor)));
        });
        h.runAtTickTime(65, () -> {
            var inventory = f.execute("ae2.inventory"); f.expect(inventory, "COMPLETED");
            h.assertTrue(((CraftingTermMenu) f.actor.containerMenu).getHost().getInventory().getAvailableStacks().get(AEItemKey.of(Items.OAK_LOG)) == 2, "powered terminal sees two seeded logs: " + inventory);
            var key = inventory.getAsJsonArray("items").asList().stream().map(element -> element.getAsJsonObject()).filter(entry -> entry.get("item").getAsString().equals("minecraft:oak_planks")).findFirst().orElseThrow();
            h.runAfterDelay(5, () -> planOrder(f, key.get("key_id").getAsString(), true));
        });
    }
    private static void planOrder(Fixture f, String key, boolean cancel) {
        var plan = f.request("ae2.plan_craft");
        plan.addProperty("key_id", key);
        plan.addProperty("amount", 8);
        var response = f.execute(plan);
        f.expect(response, "ACCEPTED");
        pollPlan(f, response.get("task_id").getAsString(), cancel ? () -> planOrder(f, key, false) : null, 0);
    }
    private static void pollPlan(Fixture f, String task, Runnable replan, int attempts) {
        f.h.runAfterDelay(5, () -> {
            f.expect(f.execute("pigmee.heartbeat"), "COMPLETED");
            var request = f.request("ae2.task_status"); request.addProperty("task_id", task); var response = f.execute(request);
            if (PigmeeCommandGameTests.status(response).equals("RUNNING") && attempts < 40) { pollPlan(f, task, replan, attempts + 1); return; }
            f.expect(response, "PLANNED"); f.h.assertTrue(!response.get("simulation").getAsBoolean(), "real ME resources make executable plan: " + response);
            f.h.runAfterDelay(5, () -> {
                if (replan != null) {
                    if (f.reloadBeforeSubmit && !f.reloadChecked) {
                        f.reloadChecked = true;
                        PigmeeWorkstationRuntime.syncDatapacks(new net.neoforged.neoforge.event.OnDatapackSyncEvent(f.actor.server.getPlayerList(), null));
                        var late = f.request("ae2.craft"); late.addProperty("task_id", task); f.expect(f.execute(late), "TARGET_CHANGED"); f.expect(f.execute(request), "TARGET_CHANGED");
                        f.h.assertTrue(((CraftingTermMenu) f.actor.containerMenu).getHost().getInventory().getAvailableStacks().get(AEItemKey.of(Items.OAK_LOG)) == 2, "data pack reload did not submit or consume old plan");
                        f.h.runAfterDelay(5, replan); return;
                    }
                    var cancel = f.request("ae2.cancel");
                    cancel.addProperty("task_id", task);
                    f.expect(f.execute(cancel), "CANCELED");
                    f.expect(f.execute(request), "CANCELED");
                    f.h.runAfterDelay(5, () -> {
                        var submit = f.request("ae2.craft");
                        submit.addProperty("task_id", task);
                        f.expect(f.execute(submit), "CANCELED");
                        f.h.runAfterDelay(5, replan);
                    });
                    return;
                }
                var submit = f.request("ae2.craft"); submit.addProperty("task_id", task); var submitted = f.execute(submit); f.expect(submitted, "ACCEPTED");
                f.h.assertTrue(submitted.has("crafting_id"), "selected CPU exposes the exact submitted order");
                f.h.assertTrue(f.execute(submit).equals(submitted), "lost submission response returns same crafting link"); pollProducts(f, task, 0);
            });
        });
    }
    @GameTest(template = "empty", timeoutTicks = 140)
    public static void accessTerminalDiscoversAndTransfersNativePatterns(GameTestHelper h) {
        var f = new Fixture(h); var level = h.getLevel();
        level.setBlockAndUpdate(f.pos, AEBlocks.CABLE_BUS.block().defaultBlockState());
        var bus = (appeng.blockentity.networking.CableBusBlockEntity) level.getBlockEntity(f.pos);
        bus.addPart(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT), null, f.actor);
        var terminal = bus.addPart(AEParts.PATTERN_ACCESS_TERMINAL.asItem(), Direction.NORTH, f.actor);
        level.setBlockAndUpdate(f.pos.south(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        level.setBlockAndUpdate(f.pos.east(), AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        var provider = (appeng.blockentity.crafting.PatternProviderBlockEntity) level.getBlockEntity(f.pos.east());
        var pattern = appeng.api.crafting.PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(AEItemKey.of(Items.SAND), 1)), List.of(new GenericStack(AEItemKey.of(Items.GLASS), 1)));
        var providerId = new String[1];
        h.runAtTickTime(60, () -> {
            f.actor.containerMenu = new appeng.menu.implementations.PatternAccessTermMenu(7, f.actor.getInventory(), terminal);
            var response = f.execute("ae2.pattern_providers"); f.expect(response, "COMPLETED");
            h.assertTrue(response.getAsJsonArray("providers").size() == 1, "terminal discovers the real provider in its grid");
            providerId[0] = response.getAsJsonArray("providers").get(0).getAsJsonObject().get("provider_id").getAsString();
            f.actor.containerMenu.setCarried(pattern);
        });
        h.runAtTickTime(65, () -> {
            var install = f.request("ae2.install_pattern"); install.addProperty("provider_id", providerId[0]); install.addProperty("provider_slot", 0); f.expect(f.execute(install), "COMPLETED");
            h.assertTrue(f.actor.containerMenu.getCarried().isEmpty() && provider.getLogic().getPatternInv().getStackInSlot(0).getCount() == 1, "access terminal transfers one real carried pattern");
        });
        h.runAtTickTime(70, () -> {
            var remove = f.request("ae2.remove_pattern"); remove.addProperty("provider_id", providerId[0]); remove.addProperty("provider_slot", 0); f.expect(f.execute(remove), "COMPLETED");
            h.assertTrue(f.actor.containerMenu.getCarried().getCount() == 1 && provider.getLogic().getPatternInv().getStackInSlot(0).isEmpty(), "terminal returns the same unique pattern"); f.finish();
        });
    }
    private static void pollProducts(Fixture f, String task, int attempts) {
        f.h.runAfterDelay(5, () -> {
            f.expect(f.execute("pigmee.heartbeat"), "COMPLETED");
            var request = f.request("ae2.task_status"); request.addProperty("task_id", task); var response = f.execute(request);
            if (PigmeeCommandGameTests.status(response).equals("RUNNING") && attempts < 80) { pollProducts(f, task, attempts + 1); return; }
            if (!PigmeeCommandGameTests.status(response).equals("COMPLETED")) {
                var provider = (appeng.blockentity.crafting.PatternProviderBlockEntity) f.h.getLevel().getBlockEntity(f.pos.east());
                var assembler = (appeng.blockentity.crafting.MolecularAssemblerBlockEntity) f.h.getLevel().getBlockEntity(f.pos.east(2));
                var menu = (CraftingTermMenu) f.actor.containerMenu;
                f.h.assertTrue(false, "job=" + response + " targets=" + provider.getTargets() + " busy=" + provider.getLogic().isBusy()
                        + " assembler active=" + assembler.getMainNode().isActive() + " CPUs=" + menu.getGridNode().getGrid().getCraftingService().getCpus().stream().map(cpu -> String.valueOf(cpu.getJobStatus())).toList());
            }
            var menu = (CraftingTermMenu) f.actor.containerMenu; var storage = menu.getHost().getInventory().getAvailableStacks();
            f.h.assertTrue(storage.get(AEItemKey.of(Items.OAK_PLANKS)) == 8 && storage.get(AEItemKey.of(Items.OAK_LOG)) == 0, "native CPU and assembler consume two logs and return eight planks to ME");
            f.h.assertTrue(response.get("output_verified_in_network").getAsBoolean(), "task checks actual return to the ME network");
            var store = f.h.getLevel().getServer().overworld().getDataStorage().computeIfAbsent(PigmeeTaskStore.FACTORY, PigmeeTaskStore.KEY);
            var restored = PigmeeTaskStore.load(store.save(new net.minecraft.nbt.CompoundTag(), f.h.getLevel().registryAccess()), f.h.getLevel().registryAccess());
            var diagnostic = restored.query(f.actor.getUUID(), UUID.fromString(task)); f.expect(diagnostic, "COMPLETED");
            f.h.assertTrue(diagnostic.get("submitted").getAsBoolean() && diagnostic.get("crafting_id").equals(response.get("crafting_id")) && diagnostic.get("restored_diagnostic").getAsBoolean(), "saved AE2 order retains submission and native link identity");
            f.actor.closeContainer();
            var query = f.request("ae2.task_status"); query.addProperty("task_id", task); f.expect(f.execute(query), "COMPLETED");
            var forget = f.request("ae2.forget_task"); forget.addProperty("task_id", task); f.expect(f.execute(forget), "COMPLETED");
            f.expect(f.execute(query), "STALE_STATE"); f.finish();
        });
    }
}

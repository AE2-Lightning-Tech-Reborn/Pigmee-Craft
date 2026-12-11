package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.UUID;
import mekanism.api.RelativeSide;
import mekanism.api.radiation.IRadiationManager;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.item.interfaces.IJetpackItem.JetpackMode;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismChemicals;
import mekanism.common.registries.MekanismDataComponents;
import mekanism.common.registries.MekanismItems;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.interfaces.ISideConfiguration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_mekanism")
@PrefixGameTestTemplate(false)
public final class PigmeeMekanismTests {
    private static int coordinate = 33504;
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void editableSidesMapToBothRotatedMachines(GameTestHelper h) { configurationPackage(h, Direction.EAST); }
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void editableSidesMapToWestMachine(GameTestHelper h) { configurationPackage(h, Direction.WEST); }
    private static void configurationPackage(GameTestHelper h, Direction facing) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); var pos = f.pos.north(2); h.getLevel().setBlockAndUpdate(pos, MekanismBlocks.ENERGIZED_SMELTER.defaultState());
        var machine = (mekanism.common.tile.machine.TileEntityEnergizedSmelter) h.getLevel().getBlockEntity(pos); machine.setFacing(facing);
        var describe = f.request("configuration.describe"); describe.addProperty("adapter_id", "mekanism.sides"); describe.addProperty("dimension", h.getLevel().dimension().location().toString());
        describe.addProperty("x", pos.getX()); describe.addProperty("y", pos.getY()); describe.addProperty("z", pos.getZ());
        var snapshot = f.execute(describe); f.expect(snapshot, "COMPLETED"); var pack = snapshot.getAsJsonObject("template").deepCopy();
        for (var side : new RelativeSide[]{RelativeSide.LEFT, RelativeSide.RIGHT}) {
            var setting = snapshot.getAsJsonArray("settings").asList().stream().map(element -> element.getAsJsonObject()).filter(entry -> entry.get("resource").getAsString().equals("ITEM") && entry.get("side").getAsString().equals(side.name())).findFirst().orElseThrow();
            var step = new JsonObject(); step.addProperty("resource", "ITEM"); step.addProperty("side", side.name()); step.addProperty("value", side == RelativeSide.LEFT ? "INPUT" : "OUTPUT"); step.add("expected_value", setting.get("value")); pack.getAsJsonArray("steps").add(step);
        }
        h.runAtTickTime(5, () -> { var invalid = pack.deepCopy(); invalid.getAsJsonArray("steps").get(1).getAsJsonObject().addProperty("inventory", 64); var command = describe.deepCopy(); command.addProperty("operation", "configuration.apply"); command.addProperty("request_id", UUID.randomUUID().toString()); command.add("pack", invalid); f.expect(f.execute(command), "INVALID_REQUEST"); });
        h.runAtTickTime(10, () -> {
            var command = describe.deepCopy(); command.addProperty("operation", "configuration.apply"); command.addProperty("request_id", UUID.randomUUID().toString()); command.add("pack", pack); var response = f.execute(command); f.expect(response, "COMPLETED");
            h.assertTrue(response.get("completed_steps").getAsInt() == 2 && f.execute(command).equals(response), "native multi-step side package has one receipt");
            var info = machine.getConfig().getConfig(TransmissionType.ITEM);
            h.assertTrue(info.getDataType(RelativeSide.LEFT) == DataType.INPUT && info.getDataType(RelativeSide.RIGHT) == DataType.OUTPUT, "relative sides follow actual rotated facing");
            var after = response.getAsJsonObject("target_after"); var left = after.getAsJsonArray("settings").asList().stream().map(element -> element.getAsJsonObject()).filter(entry -> entry.get("resource").getAsString().equals("ITEM") && entry.get("side").getAsString().equals("LEFT")).findFirst().orElseThrow();
            h.assertTrue(left.get("world_side").getAsString().equals(RelativeSide.LEFT.getDirection(facing).getSerializedName()) && f.actor.getMainHandItem().getCount() == 7, "read-back world mapping and real inventory"); f.finish();
        });
    }
    private static final class Fixture {
        final GameTestHelper h;
        final UUID owner = UUID.randomUUID();
        final PigmeeActorManager manager;
        final PigmeeCommandDispatcher dispatcher;
        final PigmeeServerPlayer actor;
        final BlockPos pos;
        final JsonObject lease;
        Fixture(GameTestHelper h, PigmeeVariant variant) {
            this.h = h; pos = new BlockPos(coordinate, 100, coordinate); coordinate += 128;
            manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); dispatcher = manager.commands();
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
                h.getLevel().setBlockAndUpdate(pos.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y <= 3; y++) h.getLevel().setBlockAndUpdate(pos.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            actor = manager.activate(manager.prepare(owner, h.getLevel(), Vec3.atBottomCenterOf(pos), 0, variant).id);
            PigmeeNativeServicesTests.profileCache(actor);
            actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            lease = dispatcher.execute(owner, PigmeeCommandGameTests.request(dispatcher, "pigmee.acquire", actor.getUUID())); expect(lease, "COMPLETED");
        }
        JsonObject request(String op) { return PigmeeCommandGameTests.controlled(dispatcher, op, actor.getUUID(), lease); }
        JsonObject execute(String op) { return execute(request(op)); }
        JsonObject execute(JsonObject command) { return dispatcher.execute(owner, command); }
        JsonObject jetpackInput(int flags) {
            var command = request("pigmee.input");
            command.addProperty("flags", flags);
            command.addProperty("yaw", 0);
            command.addProperty("pitch", 45);
            return execute(command);
        }
        void expect(JsonObject response, String state) { h.assertTrue(PigmeeCommandGameTests.status(response).equals(state), "expected " + state + ": " + response); }
        JsonObject machine(String op) { var command = request(op); command.addProperty("dimension", "minecraft:overworld"); command.addProperty("x", pos.getX() + 2); command.addProperty("y", pos.getY()); command.addProperty("z", pos.getZ()); return command; }
        void finish() { IRadiationManager.INSTANCE.removeRadiationSource(h.getLevel(), pos); manager.deactivate(actor.getUUID()); h.succeed(); }
    }
    @GameTest(template = "empty", timeoutTicks = 240)
    public static void nativeExposureTickAndDoseRemainIndependent(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); var radiation = IRadiationManager.INSTANCE;
        var safe = f.manager.activate(f.manager.prepare(f.owner, h.getLevel(), Vec3.atBottomCenterOf(f.pos.offset(256, 0, 256)), 0, PigmeeVariant.NORMAL).id);
        radiation.radiate(h.getLevel(), f.pos, 1); var observed = f.execute("pigmee.hazards"); f.expect(observed, "COMPLETED");
        h.assertTrue(observed.get("enabled").getAsBoolean() && observed.get("environment_sv_per_hour").getAsDouble() > radiation.baselineRadiation(), "actual native source is observed");
        pollExposure(f, safe, 0);
    }
    private static void pollExposure(Fixture f, PigmeeServerPlayer safe, int tries) {
        f.h.runAfterDelay(10, () -> {
            f.expect(f.execute("pigmee.heartbeat"), "COMPLETED"); var dose = f.actor.getCapability(Capabilities.RADIATION_ENTITY);
            if (dose != null && dose.getRadiation() <= IRadiationManager.INSTANCE.baselineRadiation() && tries < 18) { pollExposure(f, safe, tries + 1); return; }
            f.h.assertTrue(dose != null && dose.getRadiation() > IRadiationManager.INSTANCE.baselineRadiation(), "native PlayerTick applies environmental radiation to the proxy");
            f.h.assertTrue(safe.getCapability(Capabilities.RADIATION_ENTITY).getRadiation() <= IRadiationManager.INSTANCE.baselineRadiation(), "safe body does not inherit the remote actor dose");
            double before = dose.getRadiation(); f.manager.deactivate(f.actor.getUUID()); var restored = f.manager.activate(f.actor.getUUID());
            f.h.assertTrue(restored.getCapability(Capabilities.RADIATION_ENTITY).getRadiation() == before && restored.getInventory().getItem(0).getCount() == 7, "native radiation attachment and actor inventory survive parking with same identity");
            f.manager.deactivate(safe.getUUID()); f.finish();
        });
    }
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void nativeHazmatShieldingAndIntrinsicDamageProtection(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.HYPERDIMENSIONAL); var radiation = IRadiationManager.INSTANCE;
        f.actor.setItemSlot(EquipmentSlot.HEAD, MekanismItems.HAZMAT_MASK.asStack()); f.actor.setItemSlot(EquipmentSlot.CHEST, MekanismItems.HAZMAT_GOWN.asStack());
        f.actor.setItemSlot(EquipmentSlot.LEGS, MekanismItems.HAZMAT_PANTS.asStack()); f.actor.setItemSlot(EquipmentSlot.FEET, MekanismItems.HAZMAT_BOOTS.asStack());
        var cap = f.actor.getCapability(Capabilities.RADIATION_ENTITY); double initial = cap.getRadiation(); radiation.radiate(f.actor, .01);
        h.assertTrue(cap.getRadiation() == initial && f.execute("pigmee.hazards").get("equipment_shielding").getAsDouble() == 1, "four native hazmat pieces prevent dose absorption");
        f.actor.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY); radiation.radiate(f.actor, .01);
        h.assertTrue(cap.getRadiation() > initial, "partial suit allows native dose and intrinsic overload does not erase it");
        float health = f.actor.getHealth(); f.actor.hurt(radiation.getRadiationDamageSource(f.actor.registryAccess()), 2);
        h.assertTrue(f.actor.getHealth() == health && cap.getRadiation() > initial, "intrinsic reserve intercepts supported damage while preserving actual dose"); f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeJetpackUsesAiInputAndPersistsFuel(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL);
        f.actor.setItemSlot(EquipmentSlot.CHEST, MekanismItems.JETPACK.asStack());
        var pack = f.actor.getItemBySlot(EquipmentSlot.CHEST);
        fillJetpack(pack, 20);
        h.runAtTickTime(10, () -> {
            h.assertTrue(fuel(pack) == 20, "normal mode does not burn fuel while idle");
            double startY = f.actor.getY();
            f.expect(f.jetpackInput(16), "ACCEPTED");
            h.runAfterDelay(12, () -> {
                long spent = 20 - fuel(pack);
                h.assertTrue(spent >= 4 && spent <= 6 && f.actor.getY() > startY + 1,
                        "native thrust and fuel consumption stop with the five-tick input window, spent " + spent);
                h.assertTrue(!mekanism.common.Mekanism.keyMap.has(f.actor.getUUID(), mekanism.common.base.KeySync.ASCEND),
                        "ascend input does not leak past the body tick");
                f.manager.deactivate(f.actor.getUUID());
                var restored = f.manager.activate(f.actor.getUUID());
                h.assertTrue(fuel(restored.getItemBySlot(EquipmentSlot.CHEST)) == 20 - spent
                        && restored.getInventory().getItem(0).getCount() == 7, "remaining native fuel and inventory survive parking");
                f.finish();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeArmoredJetpackHonorsModeAndEmptyTank(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL);
        f.actor.setItemSlot(EquipmentSlot.CHEST, MekanismItems.ARMORED_JETPACK.asStack());
        var pack = f.actor.getItemBySlot(EquipmentSlot.CHEST);
        pack.set(MekanismDataComponents.JETPACK_MODE.get(), JetpackMode.DISABLED);
        fillJetpack(pack, 2);
        h.runAtTickTime(10, () -> {
            f.expect(f.jetpackInput(16), "ACCEPTED");
            h.runAfterDelay(9, () -> {
                h.assertTrue(fuel(pack) == 2, "disabled pack does not spend fuel even with ascend input");
                pack.set(MekanismDataComponents.JETPACK_MODE.get(), JetpackMode.VECTOR);
                f.expect(f.jetpackInput(16), "ACCEPTED");
                h.runAfterDelay(5, () -> {
                    h.assertTrue(fuel(pack) == 0, "vector mode burns only the available fuel");
                    h.assertTrue(f.actor.getZ() > f.pos.getZ() + .55, "vector thrust follows body pitch");
                    h.assertTrue(!f.actor.getAbilities().mayfly, "jetpack does not grant native free flight");
                    f.finish();
                });
            });
        });
    }

    private static void fillJetpack(ItemStack stack, long amount) {
        stack.getCapability(Capabilities.CHEMICAL.item()).setChemicalInTank(0,
                new mekanism.api.chemical.ChemicalStack(MekanismChemicals.HYDROGEN.get(), amount));
    }

    private static long fuel(ItemStack stack) {
        return stack.getCapability(Capabilities.CHEMICAL.item()).getChemicalInTank(0).getAmount();
    }
    @GameTest(template = "empty", timeoutTicks = 90)
    public static void relativeSidesReadBackAfterRotationAndRejectStaleState(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); var pos = f.pos.east(2);
        h.getLevel().setBlockAndUpdate(pos, MekanismBlocks.ENERGIZED_SMELTER.defaultState());
        var tile = (mekanism.common.tile.base.TileEntityMekanism) h.getLevel().getBlockEntity(pos); tile.setFacing(Direction.EAST);
        var machine = (ISideConfiguration) tile; var info = machine.getConfig().getConfig(TransmissionType.ITEM);
        h.runAtTickTime(5, () -> {
            var describe = f.execute(f.machine("machine.describe")); f.expect(describe, "COMPLETED"); h.assertTrue(describe.get("facing").getAsString().equals("east"), "native facing described");
            h.runAfterDelay(2, () -> {
                var command = f.machine("machine.configure"); command.addProperty("expected_facing", "east"); command.addProperty("resource", "ITEM"); command.addProperty("side", "TOP");
                command.addProperty("expected_value", info.getDataType(RelativeSide.TOP).name()); command.addProperty("value", "INPUT"); var response = f.execute(command); f.expect(response, "COMPLETED");
                h.assertTrue(info.getDataType(RelativeSide.TOP) == DataType.INPUT && f.execute(command).equals(response), "native configuration and retry have one result");
                h.runAfterDelay(2, () -> {
                    var stale = f.machine("machine.configure"); stale.addProperty("expected_facing", "north"); stale.addProperty("resource", "ITEM"); stale.addProperty("side", "TOP"); stale.addProperty("expected_value", "INPUT"); stale.addProperty("value", "OUTPUT"); f.expect(f.execute(stale), "STALE_STATE");
                    h.runAfterDelay(2, () -> {
                        tile.setFacing(Direction.WEST); var reflected = f.execute(f.machine("machine.describe")); f.expect(reflected, "COMPLETED");
                        h.assertTrue(reflected.getAsJsonArray("settings").asList().stream().map(value -> value.getAsJsonObject()).anyMatch(setting -> setting.get("side").getAsString().equals("FRONT") && setting.get("world_side").getAsString().equals("west")), "relative front maps to actual rotated world side");
                        h.runAfterDelay(2, () -> { tile.getSecurity().setMode(mekanism.api.security.SecurityMode.PRIVATE); tile.getSecurity().setOwnerUUID(UUID.randomUUID()); f.expect(f.execute(f.machine("machine.describe")), "NO_CONTROL"); f.finish(); });
                    });
                });
            });
        });
    }
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void radioactiveBarrelLeakAndNativeReplacementKeepPollutionObservable(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); var target = f.pos.south(2);
        f.actor.setItemSlot(EquipmentSlot.HEAD, MekanismItems.HAZMAT_MASK.asStack()); f.actor.setItemSlot(EquipmentSlot.CHEST, MekanismItems.HAZMAT_GOWN.asStack());
        f.actor.setItemSlot(EquipmentSlot.LEGS, MekanismItems.HAZMAT_PANTS.asStack()); f.actor.setItemSlot(EquipmentSlot.FEET, MekanismItems.HAZMAT_BOOTS.asStack());
        f.actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE)); f.actor.getInventory().setItem(1, new ItemStack(MekanismBlocks.RADIOACTIVE_WASTE_BARREL));
        h.getLevel().setBlockAndUpdate(target, MekanismBlocks.RADIOACTIVE_WASTE_BARREL.defaultState());
        var barrel = (mekanism.common.tile.TileEntityRadioactiveWasteBarrel) h.getLevel().getBlockEntity(target);
        barrel.getChemicalTank().setStack(new mekanism.api.chemical.ChemicalStack(mekanism.common.registries.MekanismChemicals.NUCLEAR_WASTE.get(), 1000));
        h.runAtTickTime(5, () -> {
            var command = f.request("pigmee.interact"); command.addProperty("action", 5); command.addProperty("yaw", 0); command.addProperty("pitch", Math.toDegrees(Math.atan2(f.actor.getEyeY() - (target.getY() + .5), 2)));
            f.expect(f.execute(command), "RUNNING"); pollLeak(f, target, 0);
        });
    }
    private static void pollLeak(Fixture f, BlockPos target, int tries) {
        f.h.runAfterDelay(5, () -> {
            f.expect(f.execute("pigmee.heartbeat"), "COMPLETED");
            if (!f.h.getLevel().getBlockState(target).isAir() && tries < 25) { pollLeak(f, target, tries + 1); return; }
            f.h.assertTrue(f.h.getLevel().getBlockState(target).isAir() && IRadiationManager.INSTANCE.getRadiationLevel(f.actor) > IRadiationManager.INSTANCE.baselineRadiation(), "breaking radioactive native barrel releases a real environmental source");
            var select = f.request("pigmee.select_slot"); select.addProperty("slot", 1); f.expect(f.execute(select), "COMPLETED");
            f.h.runAfterDelay(2, () -> {
                var place = f.request("pigmee.interact"); place.addProperty("action", 1); place.addProperty("yaw", 0); place.addProperty("pitch", Math.toDegrees(Math.atan2(f.actor.getEyeY() - (target.getY() - .001), 2))); f.expect(f.execute(place), "COMPLETED");
                f.h.assertTrue(f.h.getLevel().getBlockState(target).is(MekanismBlocks.RADIOACTIVE_WASTE_BARREL.get()) && f.actor.getInventory().getItem(1).isEmpty(), "native replacement consumes one real actor barrel");
                var observed = f.execute("pigmee.hazards"); f.expect(observed, "COMPLETED");
                f.h.assertTrue(observed.get("environment_sv_per_hour").getAsDouble() > IRadiationManager.INSTANCE.baselineRadiation() && observed.get("dose_sv").getAsDouble() <= IRadiationManager.INSTANCE.baselineRadiation(), "hazmat stops dose while replacement leaves released environmental pollution visible");
                IRadiationManager.INSTANCE.removeRadiationSource(f.h.getLevel(), target); f.finish();
            });
        });
    }
    @GameTest(template = "empty", timeoutTicks = 50)
    public static void runtimeRecipeQueryIncludesSpecialMachineMetadata(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); var query = f.request("recipes.query"); query.addProperty("filter", "mekanism:");
        var response = f.execute(query); f.expect(response, "COMPLETED"); h.assertTrue(!response.getAsJsonArray("recipes").isEmpty(), "loaded machine recipes are discoverable");
        var nativeRecipe = f.actor.server.getRecipeManager().getRecipes().stream().filter(recipe -> net.minecraft.core.registries.BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.value().getSerializer()).getNamespace().equals("mekanism")).sorted(java.util.Comparator.comparing(recipe -> recipe.id().toString())).findFirst().orElseThrow();
        var inspect = f.request("recipes.inspect"); inspect.addProperty("recipe_id", nativeRecipe.id().toString());
        var detail = f.execute(inspect); f.expect(detail, "COMPLETED"); h.assertTrue(detail.has("output_available") && detail.has("ingredients_available") && detail.get("source").getAsString().equals("server_runtime_recipe_manager"), "special recipe availability is reported with runtime identity");
        h.assertTrue(detail.get("codec_available").getAsBoolean() && detail.has("recipe_hash") && detail.getAsJsonObject("machine_conditions").get("source").getAsString().equals("runtime_native_recipe_serializer"), "loaded Mekanism recipe keeps its native serializer constraints"); f.finish();
    }
}

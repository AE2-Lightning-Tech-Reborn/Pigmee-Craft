package com.moakiee.pigmeecraft.workstation;

import mekanism.api.RelativeSide;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.interfaces.ISideConfiguration;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_electric_production")
@PrefixGameTestTemplate(false)
public final class PigmeeElectricProductionTests {
    @GameTest(template = "empty", timeoutTicks = 1800)
    public static void eastElectricLineUsesNativeSidesAndReturnsGlass(GameTestHelper h) { new ElectricLine(h, 1, 34504).build(); }
    @GameTest(template = "empty", timeoutTicks = 1800)
    public static void westElectricLineRotatesTheSameConfiguration(GameTestHelper h) { new ElectricLine(h, -1, 34600).build(); }
    private static final class ElectricLine extends PigmeeProductionTests.Line {
        ElectricLine(GameTestHelper h, int sign, int coordinate) {
            super(h, sign, coordinate); actor.getInventory().setItem(1, ItemStack.EMPTY);
            PigmeeNativeServicesTests.profileCache(actor);
            var energyPos = machine.above(2).south(); h.getLevel().setBlockAndUpdate(energyPos, MekanismBlocks.CREATIVE_ENERGY_CUBE.defaultState());
            var cube = (mekanism.common.tile.TileEntityEnergyCube) h.getLevel().getBlockEntity(energyPos);
            cube.setFacing(Direction.NORTH); cube.getConfig().getConfig(TransmissionType.ENERGY).setDataType(DataType.OUTPUT, RelativeSide.FRONT);
            cube.getConfig().getConfig(TransmissionType.ENERGY).setEjecting(true);
            cube.getConfig().sideChanged(TransmissionType.ENERGY, RelativeSide.FRONT); cube.getEnergyContainer().setEnergy(cube.getEnergyContainer().getMaxEnergy());
        }
        @Override net.minecraft.world.level.block.Block machineBlock() { return MekanismBlocks.ENERGIZED_SMELTER.get(); }
        @Override void loadFuel(Runnable next) { configure(TransmissionType.ITEM, RelativeSide.TOP, DataType.INPUT,
                () -> configure(TransmissionType.ITEM, RelativeSide.BOTTOM, DataType.OUTPUT,
                    () -> configure(TransmissionType.ENERGY, RelativeSide.fromDirections(((ISideConfiguration) h.getLevel().getBlockEntity(machine.above(2))).getDirection(), Direction.SOUTH), DataType.INPUT, next))); }
        void configure(TransmissionType resource, RelativeSide side, DataType value, Runnable next) {
            phase = "configure native electric " + resource + " " + side; var target = machine.above(2);
            var describe = request("machine.describe"); describe.addProperty("dimension", "minecraft:overworld"); describe.addProperty("x", target.getX()); describe.addProperty("y", target.getY()); describe.addProperty("z", target.getZ());
            var snapshot = execute(describe); expect(snapshot, "COMPLETED");
            var setting = snapshot.getAsJsonArray("settings").asList().stream().map(element -> element.getAsJsonObject()).filter(candidate -> candidate.get("resource").getAsString().equals(resource.name()) && candidate.get("side").getAsString().equals(side.name())).findFirst().orElseThrow();
            later(() -> {
                var command = request("machine.configure"); for (var name : new String[]{"dimension", "x", "y", "z"}) command.add(name, describe.get(name));
                command.add("expected_facing", snapshot.get("facing")); command.addProperty("resource", resource.name()); command.addProperty("side", side.name()); command.add("expected_value", setting.get("value")); command.addProperty("value", value.name());
                expect(execute(command), "COMPLETED"); later(next);
            });
        }
        @Override void verifyFacing() {
            var tile = (ISideConfiguration) h.getLevel().getBlockEntity(machine.above(2));
            h.assertTrue(tile.getDirection() == (sign > 0 ? Direction.EAST : Direction.WEST), "electric machine follows mirrored native placement");
            var energy = ((mekanism.common.tile.base.TileEntityMekanism) tile).getEnergyContainers(null).getFirst();
            h.assertTrue(energy.getEnergy() > 0, "actual native energy supplied throughout smelting");
        }
        @Override String diagnostics() {
            var tile = (mekanism.common.tile.base.TileEntityMekanism) h.getLevel().getBlockEntity(machine.above(2));
            var cube = (mekanism.common.tile.TileEntityEnergyCube) h.getLevel().getBlockEntity(machine.above(2).south());
            var slots = tile.getInventorySlots(null).stream().map(slot -> slot.getStack().toString()).toList();
            return "energy=" + tile.getEnergyContainers(null).getFirst().getEnergy() + " slots=" + slots + " cube=" + cube.getEnergyContainer().getEnergy() + " eject=" + cube.getConfig().getConfig(TransmissionType.ENERGY).isEjecting();
        }
    }
}

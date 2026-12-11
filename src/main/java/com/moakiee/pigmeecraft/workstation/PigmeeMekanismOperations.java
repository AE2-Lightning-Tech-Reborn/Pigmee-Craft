package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import mekanism.api.RelativeSide;
import mekanism.api.radiation.IRadiationManager;
import mekanism.api.security.IBlockSecurityUtils;
import mekanism.common.Mekanism;
import mekanism.common.base.KeySync;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.lib.radiation.PlayerExposure;
import mekanism.common.lib.radiation.RadiationUtil;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.interfaces.ISideConfiguration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.TriState;

/** Loaded only with Mekanism. Bridges native equipment, radiation and machine configuration. */
final class PigmeeMekanismOperations {
    static void tickWithAscend(PigmeeServerPlayer actor) {
        // Mekanism's PlayerTick handler reads the key map instead of Player's jump input.
        var id = actor.getUUID();
        Mekanism.keyMap.add(id, KeySync.ASCEND);
        try {
            actor.doTick();
        } finally {
            Mekanism.keyMap.remove(id, KeySync.ASCEND);
        }
    }

    static JsonObject hazards(PigmeeServerPlayer actor) {
        var response = PigmeeCommandDispatcher.result("COMPLETED");
        var manager = IRadiationManager.INSTANCE;
        response.addProperty("source", "mekanism_native_radiation");
        response.addProperty("enabled", manager.isRadiationEnabled());
        response.addProperty("environment_sv_per_hour", manager.getRadiationLevel(actor));
        response.addProperty("baseline_sv_per_hour", manager.baselineRadiation());
        var dose = actor.getCapability(Capabilities.RADIATION_ENTITY);
        response.addProperty("dose_available", dose != null);
        if (dose != null) response.addProperty("dose_sv", dose.getRadiation());
        response.addProperty("equipment_shielding", Math.min(1, RadiationUtil.getRadiationResistance(actor)));
        response.addProperty("dimension", actor.level().dimension().location().toString());
        return response;
    }

    static void detach(PigmeeServerPlayer actor) {
        Mekanism.keyMap.keys.remove(actor.getUUID());
        PlayerExposure.resetPlayer(actor.getUUID());
        Mekanism.playerState.clearPlayer(actor.getUUID(), false);
    }

    static JsonObject execute(PigmeeServerPlayer actor, String operation, JsonObject request) {
        var level = actor.serverLevel();
        if (!level.dimension().location().toString().equals(PigmeeCommandDispatcher.text(request, "dimension"))) {
            return PigmeeCommandDispatcher.result("WRONG_DIMENSION");
        }
        var pos = new BlockPos(
                PigmeeCommandDispatcher.integer(request, "x", -30_000_000, 30_000_000),
                PigmeeCommandDispatcher.integer(request, "y", -20_000_000, 20_000_000),
                PigmeeCommandDispatcher.integer(request, "z", -30_000_000, 30_000_000));
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return PigmeeCommandDispatcher.result("UNLOADED_TARGET");
        if (!canReach(actor, pos)) return PigmeeCommandDispatcher.result("OUT_OF_REACH");
        var entity = level.getBlockEntity(pos);
        if (!(entity instanceof ISideConfiguration machine)) return PigmeeCommandDispatcher.result("UNSUPPORTED_OPERATION");
        if (!IBlockSecurityUtils.INSTANCE.canAccess(actor, level, pos, entity)) return PigmeeCommandDispatcher.result("NO_CONTROL");
        var facing = machine.getDirection();
        var config = machine.getConfig();
        boolean configure = operation.equals("machine.configure");
        TransmissionType transmission = null;
        RelativeSide relative = null;
        DataType desired = null;
        String expected = null;
        if (configure) {
            if (!facing.getSerializedName().equals(PigmeeCommandDispatcher.text(request, "expected_facing"))) return PigmeeCommandDispatcher.result("STALE_STATE");
            transmission = TransmissionType.valueOf(PigmeeCommandDispatcher.text(request, "resource"));
            relative = RelativeSide.valueOf(PigmeeCommandDispatcher.text(request, "side"));
            desired = DataType.valueOf(PigmeeCommandDispatcher.text(request, "value"));
            expected = PigmeeCommandDispatcher.text(request, "expected_value");
            var info = config.getConfig(transmission);
            if (info == null || !info.isSideEnabled(relative) || !info.supports(desired)) return PigmeeCommandDispatcher.result("UNSUPPORTED_OPERATION");
            if (!info.getDataType(relative).name().equals(expected)) return PigmeeCommandDispatcher.result("STALE_STATE");
        }
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), relative == null ? Direction.UP : relative.getDirection(facing), pos, false);
        var event = CommonHooks.onRightClickBlock(actor, InteractionHand.MAIN_HAND, pos, hit);
        if (event.isCanceled() || event.getUseBlock() == TriState.FALSE) return PigmeeCommandDispatcher.result("BLOCKED");
        if (!actor.nativeActionCurrent() || level.getBlockEntity(pos) != entity || machine.getDirection() != facing
                || !canReach(actor, pos) || !IBlockSecurityUtils.INSTANCE.canAccess(actor, level, pos, entity)) {
            return PigmeeCommandDispatcher.result("TARGET_CHANGED");
        }
        if (configure) {
            var info = config.getConfig(transmission);
            if (info == null || !info.isSideEnabled(relative) || !info.supports(desired)
                    || !info.getDataType(relative).name().equals(expected)) return PigmeeCommandDispatcher.result("STALE_STATE");
            if (info.getDataType(relative) != desired) {
                info.setDataType(desired, relative);
                entity.setChanged();
                config.sideChanged(transmission, relative);
            }
            if (!actor.nativeActionCurrent() || level.getBlockEntity(pos) != entity || machine.getDirection() != facing || info.getDataType(relative) != desired) return PigmeeCommandDispatcher.result("TARGET_CHANGED");
        }
        var response = PigmeeCommandDispatcher.result("COMPLETED");
        response.addProperty("source", "mekanism_native_side_configuration");
        response.addProperty("facing", facing.getSerializedName());
        var settings = new JsonArray();
        for (var type : config.getTransmissions()) {
            var info = config.getConfig(type);
            if (info == null) continue;
            for (var side : RelativeSide.values()) {
                var setting = new JsonObject();
                setting.addProperty("resource", type.name());
                setting.addProperty("side", side.name());
                setting.addProperty("world_side", side.getDirection(facing).getSerializedName());
                setting.addProperty("value", info.getDataType(side).name());
                setting.addProperty("enabled", info.isSideEnabled(side));
                var allowed = new JsonArray();
                for (var value : info.getSupportedDataTypes()) allowed.add(value.name());
                setting.add("allowed", allowed);
                settings.add(setting);
            }
        }
        response.add("settings", settings);
        return PigmeeConfiguration.describe(response, "mekanism.sides", "mekanism", net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString());
    }

    private static boolean canReach(PigmeeServerPlayer actor, BlockPos pos) {
        var level = actor.serverLevel();
        return !level.isOutsideBuildHeight(pos) && actor.canInteractWithBlock(pos, 0)
                && level.mayInteract(actor, pos) && level.getWorldBorder().isWithinBounds(pos);
    }
}

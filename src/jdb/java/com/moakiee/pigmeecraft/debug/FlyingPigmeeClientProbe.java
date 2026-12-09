package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.client.render.FlyingPigmeeRendererHelper;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import java.nio.file.Files;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Real connection, movement and renderer checks, run only in an isolated development world. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class FlyingPigmeeClientProbe {
    private static int ticks, phase;
    private static double takeoffY;
    private static double pigmeeAscent;
    private static boolean done;
    private static volatile Throwable serverFailure;
    private static volatile boolean trialComplete;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmee.flightClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (mc.player == null || mc.getSingleplayerServer() == null || ++ticks % 20 != 0) return;
        try {
            require(ticks < 1200, "Timed out at phase " + phase);
            if (serverFailure != null) throw new AssertionError("Server fixture", serverFailure);
            switch (phase) {
                case 0 -> onServer(() -> setup(mc));
                case 1 -> {
                    if (!mc.player.mayFly() || !mc.player.getItemBySlot(EquipmentSlot.HEAD)
                            .is(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get())) return;
                    require(!mc.player.getAbilities().mayfly, "Survival player unexpectedly has game-mode flight");
                    require(!mc.player.getAbilities().flying, "Equipping forced takeoff");
                    checkModels(mc);
                }
                case 2 -> {
                    Screenshot.grab(mc.gameDirectory, "flying-pigmee-model.png", mc.getMainRenderTarget(), ignored -> {});
                    takeoffY = mc.player.getY();
                    mc.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    mc.player.getAbilities().flying = true;
                    mc.player.onUpdateAbilities();
                    mc.options.keyJump.setDown(true);
                }
                case 3 -> {
                    mc.options.keyJump.setDown(false);
                    pigmeeAscent = mc.player.getY() - takeoffY;
                    require(pigmeeAscent > 0.5, "Player failed to ascend using creative flight");
                    onServer(() -> {
                        var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        require(player.mayFly() && player.getAbilities().flying, "Server rejected survival flight");
                        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                    });
                }
                case 4 -> {
                    if (mc.player.mayFly() || !mc.player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return;
                    require(!mc.player.getAbilities().flying, "Client kept flying after helmet removal");
                    onServer(() -> CuriosFixture.equip(mc, PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.toStack()));
                }
                case 5 -> {
                    if (!mc.player.mayFly()) return;
                    require(mc.player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "Curios fixture still has helmet");
                    mc.player.getAbilities().flying = true;
                    mc.player.onUpdateAbilities();
                    takeoffY = mc.player.getY();
                    mc.options.keyJump.setDown(true);
                }
                case 6 -> {
                    mc.options.keyJump.setDown(false);
                    require(mc.player.getY() > takeoffY + 0.5, "Curios flight failed to ascend");
                    onServer(() -> CuriosFixture.equip(mc, ItemStack.EMPTY));
                }
                case 7 -> {
                    if (mc.player.mayFly()) return;
                    require(!mc.player.getAbilities().flying, "Client kept flying after Curios removal");
                    onServer(() -> mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID())
                            .setGameMode(GameType.CREATIVE));
                }
                case 8 -> {
                    if (!mc.player.getAbilities().instabuild) return;
                    mc.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    mc.player.getAbilities().flying = true;
                    mc.player.onUpdateAbilities();
                    takeoffY = mc.player.getY();
                    mc.options.keyJump.setDown(true);
                }
                case 9 -> {
                    mc.options.keyJump.setDown(false);
                    double ratio = pigmeeAscent / (mc.player.getY() - takeoffY);
                    require(Math.abs(ratio - 0.25) < 0.025, "Vertical flight ratio is " + ratio + ", expected 1/4");
                    require(Math.abs(mc.player.getAbilities().getFlyingSpeed() - 0.05F) < 0.00001,
                            "Networked base flight speed was altered");
                    System.out.println("FLYING_PIGMEE_VERTICAL_SPEED_RATIO " + ratio);
                }
                case 10 -> {
                    onServer(() -> {
                        var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        var advancement = mc.getSingleplayerServer().getAdvancements().get(
                                com.moakiee.pigmeecraft.PigmeeCraft.id("main/this_can_fly"));
                        trialComplete = player.getAdvancements().getOrStartProgress(advancement).isDone();
                        if (trialComplete) require(player.getInventory().items.stream().anyMatch(s ->
                                s.is(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get())
                                        && s.getHoverName().getString().equals("Activation Probe")),
                                "Activated Pigmee was not returned");
                    });
                    if (!trialComplete) return;
                }
                case 11 -> {
                    Screenshot.grab(mc.gameDirectory, "flying-pigmee-activation.png", mc.getMainRenderTarget(), ignored -> {});
                    report(mc, "PASS: survival helmet/Curios flight, quarter vertical speed, removal sync, "
                            + "full-height drop activation returns the Pigmee and awards the real player advancement; "
                            + "world/item textures present; screenshots saved.");
                    done = true;
                    mc.stop();
                }
                default -> throw new AssertionError("Unexpected phase");
            }
            phase++;
        } catch (Throwable failure) {
            failure.printStackTrace();
            mc.options.keyJump.setDown(false);
            report(mc, "FAIL phase=" + phase + ": " + failure);
            done = true;
            mc.stop();
        }
    }

    private static void setup(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        var player = server.getPlayerList().getPlayer(mc.player.getUUID());
        var level = player.serverLevel();
        level.setDayTime(6000);
        level.setWeatherParameters(6000, 0, false, false);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
            level.setBlockAndUpdate(new BlockPos(x, 100, z), Blocks.SMOOTH_STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(new BlockPos(0, 101, 0), PigmeeFumos.FLYING_PIGMEE_FUMO.get().defaultBlockState());
        var advancement = server.getAdvancements().get(com.moakiee.pigmeecraft.PigmeeCraft.id("main/this_can_fly"));
        player.getAdvancements().revoke(advancement, "activate_wings");
        for (int x = 19; x <= 21; x++) for (int z = -1; z <= 1; z++) {
            for (int y = level.getMinBuildHeight() + 1; y < level.getMaxBuildHeight(); y++) {
                level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(new BlockPos(x, level.getMinBuildHeight(), z), Blocks.BEDROCK.defaultBlockState(), 3);
        }
        player.teleportTo(level, 20.5, level.getMaxBuildHeight(), 0.5, Set.of(), 0, 90);
        var trialStack = PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.toStack();
        trialStack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal("Activation Probe"));
        var trialItem = player.drop(trialStack, false);
        require(trialItem != null, "Real toss did not create the trial item");
        trialItem.setDeltaMovement(new net.minecraft.world.phys.Vec3(0, -0.2, 0));
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        player.teleportTo(level, 0.5, 101, -2.5, Set.of(), 0, 16);
        player.setItemSlot(EquipmentSlot.HEAD, PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.toStack());
        player.setItemSlot(EquipmentSlot.MAINHAND, PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.toStack());
    }

    private static void checkModels(Minecraft mc) {
        for (var state : PigmeeFumos.FLYING_PIGMEE_FUMO.get().getStateDefinition().getPossibleStates()) {
            var world = mc.getBlockRenderer().getBlockModel(state);
            require(world != mc.getModelManager().getMissingModel(), "Missing Flying Pigmee block model");
            var random = RandomSource.create(42);
            require(world.getQuads(state, null, random).isEmpty(), "Flying Pigmee block model has static geometry");
            for (var dir : Direction.values()) {
                require(world.getQuads(state, dir, random).isEmpty(), "Flying Pigmee block model has static faces");
            }
            require(world.getParticleIcon().contents().name().toString().equals("pigmeecraft:block/pigmee_fumo"),
                    "Missing Flying Pigmee block particles");
        }
        var item = mc.getModelManager().getModel(ModelResourceLocation.inventory(
                com.moakiee.pigmeecraft.PigmeeCraft.id("flying_pigmee_fumo")));
        require(item.isCustomRenderer(), "Flying Pigmee item does not use its animation renderer");
        var leftWing = mc.getModelManager().getModel(FlyingPigmeeRendererHelper.WING_LEFT_MODEL);
        var rightWing = mc.getModelManager().getModel(FlyingPigmeeRendererHelper.WING_RIGHT_MODEL);
        for (var model : new net.minecraft.client.resources.model.BakedModel[] {item, leftWing, rightWing}) {
            require(model != mc.getModelManager().getMissingModel(), "Missing Flying Pigmee model");
            var quads = new java.util.ArrayList<>(model.getQuads(null, null, RandomSource.create(42)));
            for (var dir : Direction.values()) quads.addAll(model.getQuads(null, dir, RandomSource.create(42)));
            require(!quads.isEmpty(), "Empty Flying Pigmee model");
            require(quads.stream().anyMatch(q -> q.getSprite().contents().name().toString().equals("pigmeecraft:block/flying_pigmee_wings")),
                    "Wing geometry missing");
            require(quads.stream().noneMatch(q -> q.getSprite().contents().name().getPath().equals("missingno")),
                    "Model contains missing textures");
        }
    }

    private static void onServer(Runnable action) {
        Minecraft.getInstance().getSingleplayerServer().execute(() -> {
            try { action.run(); } catch (Throwable failure) { serverFailure = failure; }
        });
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void report(Minecraft mc, String message) {
        System.out.println("FLYING_PIGMEE_CLIENT_PROBE " + message);
        try { Files.writeString(mc.gameDirectory.toPath().resolve("flying-pigmee-result.txt"), message); }
        catch (Exception failure) { throw new RuntimeException(failure); }
    }

    private static final class CuriosFixture {
        private static void equip(Minecraft mc, ItemStack stack) {
            var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
            var head = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player)
                    .flatMap(inventory -> inventory.getStacksHandler("head")).orElseThrow();
            head.getStacks().setStackInSlot(0, stack);
        }
    }
}

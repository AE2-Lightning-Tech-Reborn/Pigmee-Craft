package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.create.CreateIntegration;
import com.moakiee.pigmeecraft.integration.create.RunningWheelBlockEntity;
import com.moakiee.pigmeecraft.integration.create.WheelBoost;
import com.moakiee.pigmeecraft.integration.create.client.RunningWheelRenderer;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PigmeeCraft.MODID, value = Dist.CLIENT)
public final class RunningWheelClientProbe {
    private static final BlockPos WHEEL = new BlockPos(0, 101, 0);
    private static int ticks, phase;
    private static boolean done;
    private static volatile Throwable serverFailure;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("pigmee.wheelClientProbe") || done) return;
        var minecraft = Minecraft.getInstance();
        minecraft.options.pauseOnLostFocus = false;
        minecraft.getToasts().clear();
        if (minecraft.player == null || minecraft.getSingleplayerServer() == null || ++ticks % 20 != 0) return;
        try {
            require(ticks < 900, "Timeout at phase " + phase);
            if (serverFailure != null) throw new AssertionError("Server setup", serverFailure);
            switch (phase) {
                case 0 -> minecraft.getSingleplayerServer().execute(() -> {
                    try { setup(minecraft); } catch (Throwable failure) { serverFailure = failure; }
                });
                case 1 -> {
                    if (!(minecraft.level.getBlockEntity(WHEEL) instanceof RunningWheelBlockEntity)) return;
                    validateModels(minecraft);
                    require(!wheel(minecraft).hasPigmee(), "Wheel starts empty");
                    use(minecraft, 0);
                }
                case 2 -> {
                    require(wheel(minecraft).hasPigmee() && wheel(minecraft).getSpeed() == 32,
                            "Pigmee insertion must synchronize 32 RPM");
                    require(minecraft.player.getInventory().getItem(0).getCount() == 2, "Insertion consumes one Pigmee");
                    use(minecraft, 1);
                }
                case 3 -> {
                    require(wheel(minecraft).boost() == WheelBoost.CARROT && wheel(minecraft).getSpeed() == 64,
                            "Carrot state and 64 RPM must synchronize");
                    require(minecraft.player.getInventory().getItem(1).getCount() == 1, "Carrot consumes one item");
                    use(minecraft, 2);
                }
                case 4 -> {
                    require(wheel(minecraft).boost() == WheelBoost.GOLDEN_CARROT && wheel(minecraft).getSpeed() == 128,
                            "Golden carrot state and 128 RPM must synchronize");
                    require(wheel(minecraft).remainingBoostTicks() > 11900, "Golden carrot duration must synchronize");
                    require(((KineticBlockEntity) minecraft.level.getBlockEntity(WHEEL.east())).getSpeed() == 128,
                            "Connected shaft speed must synchronize");
                    require(minecraft.getBlockEntityRenderDispatcher().getRenderer(wheel(minecraft)) instanceof RunningWheelRenderer,
                            "Animated renderer must be registered");
                    minecraft.player.getInventory().selected = 8;
                    minecraft.options.hideGui = true;
                }
                case 5 -> {
                    Screenshot.grab(minecraft.gameDirectory, "pigmee-wheel-golden.png", minecraft.getMainRenderTarget(), ignored -> {});
                    minecraft.options.hideGui = false;
                    use(minecraft, 1);
                }
                case 6 -> {
                    require(minecraft.player.getInventory().getItem(1).getCount() == 1
                            && wheel(minecraft).boost() == WheelBoost.GOLDEN_CARROT,
                            "Weaker food must not consume or replace the boost");
                    report(minecraft, "PASS: real insertion and feeding packets; 32/64/128 RPM; inventory and shaft synchronization; weaker food rejection; wheel models and animated renderer");
                    done = true;
                    minecraft.stop();
                }
                default -> throw new AssertionError("Unexpected phase");
            }
            phase++;
        } catch (Throwable failure) {
            failure.printStackTrace();
            report(minecraft, "FAIL phase=" + phase + ": " + failure);
            done = true;
            minecraft.stop();
        }
    }

    private static RunningWheelBlockEntity wheel(Minecraft minecraft) {
        return (RunningWheelBlockEntity) minecraft.level.getBlockEntity(WHEEL);
    }

    private static void use(Minecraft minecraft, int slot) {
        minecraft.player.getInventory().selected = slot;
        minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(WHEEL.getCenter(), Direction.NORTH, WHEEL, false));
    }

    private static void setup(Minecraft minecraft) {
        var server = minecraft.getSingleplayerServer();
        var level = server.overworld();
        level.setDayTime(6000);
        level.setWeatherParameters(6000, 0, false, false);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            level.setBlockAndUpdate(new BlockPos(x, 100, z), Blocks.SMOOTH_STONE.defaultBlockState());
            for (int y = 101; y < 105; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
        }
        level.getEntitiesOfClass(ItemEntity.class, new AABB(-6, 99, -6, 6, 106, 6)).forEach(Entity::discard);
        level.setBlockAndUpdate(WHEEL, CreateIntegration.RUNNING_WHEEL.get().defaultBlockState());
        var shaft = BuiltInRegistries.BLOCK.get(new ResourceLocation("create", "shaft"));
        level.setBlockAndUpdate(WHEEL.east(), shaft.defaultBlockState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X));
        var player = server.getPlayerList().getPlayer(minecraft.player.getUUID());
        player.getInventory().clearContent();
        player.getInventory().setItem(0, new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get(), 3));
        player.getInventory().setItem(1, new ItemStack(Items.CARROT, 2));
        player.getInventory().setItem(2, new ItemStack(Items.GOLDEN_CARROT, 2));
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, -1.8, 101, -1.6, Set.of(), -48, 27);
    }

    private static void validateModels(Minecraft minecraft) {
        var models = new ArrayList<net.minecraft.client.resources.model.BakedModel>();
        models.add(minecraft.getBlockRenderer().getBlockModel(CreateIntegration.RUNNING_WHEEL.get().defaultBlockState()));
        models.add(minecraft.getModelManager().getModel(new ModelResourceLocation(PigmeeCraft.id("pigmee_running_wheel"), "inventory")));
        models.add(minecraft.getModelManager().getModel(RunningWheelRenderer.WHEEL));
        models.add(minecraft.getModelManager().getModel(RunningWheelRenderer.BODY));
        for (var id : RunningWheelRenderer.LEGS) models.add(minecraft.getModelManager().getModel(id));
        for (var model : models) {
            require(model != minecraft.getModelManager().getMissingModel(), "Missing model");
            var quads = new ArrayList<>(model.getQuads(null, null, RandomSource.create(42)));
            for (var direction : Direction.values()) quads.addAll(model.getQuads(null, direction, RandomSource.create(42)));
            require(!quads.isEmpty() && quads.stream().noneMatch(quad -> quad.getSprite().contents().name().getPath().equals("missingno")),
                    "Missing geometry or texture");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void report(Minecraft minecraft, String text) {
        System.out.println("PIGMEE_WHEEL_CLIENT_PROBE " + text);
        try { Files.writeString(minecraft.gameDirectory.toPath().resolve("pigmee-wheel-result.txt"), text); }
        catch (Exception failure) { throw new RuntimeException(failure); }
    }
}

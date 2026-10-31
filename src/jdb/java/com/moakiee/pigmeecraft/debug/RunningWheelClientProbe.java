package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.create.*;
import com.moakiee.pigmeecraft.integration.create.client.RunningWheelRenderer;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Real integrated server, interaction packets, synchronized state and rendering. Not in release jars. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class RunningWheelClientProbe {
    private static final BlockPos WHEEL = new BlockPos(0, 101, 0);
    private static int ticks, phase;
    private static boolean done;
    private static volatile Throwable serverFailure;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmee.wheelClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.getToasts().clear();
        if (mc.player == null || mc.getSingleplayerServer() == null || ++ticks % 20 != 0) return;
        try {
            require(ticks < 900, "Timeout at phase " + phase);
            if (serverFailure != null) throw new AssertionError("Server setup", serverFailure);
            switch (phase) {
                case 0 -> {
                    mc.getWindow().setWindowed(1100, 800);
                    mc.options.guiScale().set(3); mc.resizeDisplay();
                    server(() -> setup(mc));
                }
                case 1 -> {
                    if (!(mc.level.getBlockEntity(WHEEL) instanceof RunningWheelBlockEntity)) return;
                    validateModels(mc);
                    require(!wheel(mc).hasPigmee(), "Wheel starts empty");
                    use(mc, 0);
                }
                case 2 -> {
                    require(wheel(mc).hasPigmee() && wheel(mc).getSpeed() == 32, "Pigmee insertion must synchronize");
                    require(mc.player.getInventory().getItem(0).getCount() == 2, "Insertion consumes exactly one Pigmee");
                    use(mc, 1);
                }
                case 3 -> {
                    require(wheel(mc).boost() == WheelBoost.CARROT && wheel(mc).getSpeed() == 64, "Carrot state/speed must synchronize");
                    require(mc.player.getInventory().getItem(1).getCount() == 1, "Carrot consumes exactly one item");
                    use(mc, 2);
                }
                case 4 -> {
                    require(wheel(mc).boost() == WheelBoost.GOLDEN_CARROT && wheel(mc).getSpeed() == 128, "Golden state/speed must synchronize");
                    require(wheel(mc).calculateAddedStressCapacity() == 32, "Golden carrot must show exactly 32 SU/RPM");
                    require(wheel(mc).remainingBoostTicks() > 11900, "Golden duration must synchronize");
                    require(((KineticBlockEntity) mc.level.getBlockEntity(WHEEL.east())).getSpeed() == 128,
                            "Client must see the connected shaft at 128 RPM");
                    require(mc.getBlockEntityRenderDispatcher().getRenderer(wheel(mc)) instanceof RunningWheelRenderer,
                            "Animated renderer must be registered");
                    mc.player.getInventory().selected = 8;
                    mc.options.hideGui = true;
                }
                case 5 -> {
                    screenshot(mc, "pigmee-wheel-golden.png");
                    mc.options.hideGui = false;
                    use(mc, 1);
                }
                case 6 -> {
                    require(mc.player.getInventory().getItem(1).getCount() == 1
                            && wheel(mc).boost() == WheelBoost.GOLDEN_CARROT, "Weaker food must not consume or overwrite");
                    server(() -> {
                        var be = (RunningWheelBlockEntity) mc.getSingleplayerServer().overworld().getBlockEntity(WHEEL);
                        var tag = be.saveWithoutMetadata(be.getLevel().registryAccess());
                        tag.putLong("BoostEndsAt", be.getLevel().getGameTime() + 30);
                        be.loadWithComponents(tag, be.getLevel().registryAccess()); be.sendData();
                    });
                }
                case 7 -> { }
                case 8 -> {
                    require(wheel(mc).boost() == WheelBoost.NONE && wheel(mc).getSpeed() == 32,
                            "Expiry must synchronize and slow the wheel");
                    mc.player.getInventory().selected = 8;
                    screenshot(mc, "pigmee-wheel-base.png");
                    mc.options.keyShift.setDown(true);
                }
                case 9 -> use(mc, 8);
                case 10 -> {
                    mc.options.keyShift.setDown(false);
                    require(!wheel(mc).hasPigmee() && wheel(mc).getSpeed() == 0, "Removing Pigmee stops generation on the client");
                    require(mc.player.getInventory().countItem(PigmeeFumos.PIGMEE_FUMO_ITEM.get()) == 3,
                            "One Pigmee must return to inventory");
                    screenshot(mc, "pigmee-wheel-empty.png");
                }
                case 11 -> use(mc, 0);
                case 12 -> {
                    require(wheel(mc).hasPigmee(), "Reinsert worker for lure");
                    use(mc, 3);
                }
                case 13 -> {
                    require(wheel(mc).boost() == WheelBoost.LURED && wheel(mc).getSpeed() == 128
                            && wheel(mc).calculateAddedStressCapacity() == 32
                            && wheel(mc).remainingBoostTicks() > 35900, "Lure output and duration must synchronize");
                    require(mc.player.getInventory().getItem(3).is(Items.CARROT_ON_A_STICK)
                            && mc.player.getInventory().getItem(3).getDamageValue() == 1,
                            "Client must retain the rod with one point of damage");
                    use(mc, 3);
                }
                case 14 -> {
                    require(mc.player.getInventory().getItem(3).getDamageValue() == 1
                            && wheel(mc).remainingBoostTicks() < 35980, "Repeated lure must not charge or refresh");
                    server(() -> {
                        var be = (RunningWheelBlockEntity) mc.getSingleplayerServer().overworld().getBlockEntity(WHEEL);
                        long now = be.getLevel().getGameTime();
                        RunningWheelLureGameTests.setCycleTimes(be, now + 20, now + 12020);
                    });
                }
                case 15 -> mc.options.hideGui = true;
                case 16 -> {
                    require(wheel(mc).isStriking() && wheel(mc).getSpeed() == 0
                            && wheel(mc).calculateAddedStressCapacity() == 0
                            && wheel(mc).calculateStressApplied() == 32, "Strike must synchronize as a stopped consumer");
                    var tooltip = new ArrayList<Component>();
                    wheel(mc).addToGoggleTooltip(tooltip, false);
                    require(tooltip.stream().anyMatch(line -> line.getString().equals(
                            Component.translatable("tooltip.pigmeecraft.running_wheel.strike").getString())),
                            "Goggles must describe the strike");
                    screenshot(mc, "pigmee-wheel-strike.png");
                    mc.options.hideGui = false;
                    use(mc, 2);
                }
                case 17 -> {
                    require(wheel(mc).isStriking() && mc.player.getInventory().getItem(2).getCount() == 1,
                            "Food cannot cancel strike or be consumed");
                    mc.options.keyShift.setDown(true);
                }
                case 18 -> use(mc, 8);
                case 19 -> {
                    mc.options.keyShift.setDown(false);
                    require(!wheel(mc).hasPigmee(), "Striking worker must be removable");
                }
                case 20 -> {
                    int slot = -1;
                    for (int i = 0; i < 9; i++) {
                        var stack = mc.player.getInventory().getItem(i);
                        if (stack.is(PigmeeFumos.PIGMEE_FUMO_ITEM.get())
                                && stack.has(DataComponents.CUSTOM_DATA)) slot = i;
                    }
                    require(slot >= 0, "Returned worker must carry cycle data");
                    use(mc, slot);
                }
                case 21 -> {
                    require(wheel(mc).isStriking() && wheel(mc).getSpeed() == 0,
                            "Reinserted worker must still be on strike on the client");
                    server(() -> {
                        var be = (RunningWheelBlockEntity) mc.getSingleplayerServer().overworld().getBlockEntity(WHEEL);
                        long now = be.getLevel().getGameTime();
                        RunningWheelLureGameTests.setCycleTimes(be, now - 20, now + 20);
                    });
                }
                case 22 -> { }
                case 23 -> {
                    require(wheel(mc).boost() == WheelBoost.NONE && wheel(mc).getSpeed() == 32
                            && wheel(mc).calculateStressApplied() == 0, "Recovery must synchronize and restore generation");
                    use(mc, 7);
                }
                case 24 -> {
                    require(mc.player.getInventory().getItem(7).isEmpty()
                            && mc.player.getInventory().countItem(Items.FISHING_ROD) == 0,
                            "Exhausted carrot stick must disappear on the client without returning a fishing rod");
                    require(wheel(mc).boost() == WheelBoost.LURED && wheel(mc).getSpeed() == 128,
                            "The final durability must still start the lure");
                    report(mc, "PASS: real insertion/feeding/removal packets; 32/64/128 RPM and 5/10 minute boosts; "
                            + "weaker-food rejection; expiry; inventory counts; shaft synchronization; wheel/Pigmee part models and animated renderer; "
                            + "30-minute lure and one-durability rod; no refresh; strike state/load/tooltips; no feeding bypass; "
                            + "retrieval/reinsertion persistence and recovery; exhausted rod disappears without replacement.");
                    done = true; mc.stop();
                }
                default -> throw new AssertionError("Unexpected phase");
            }
            phase++;
        } catch (Throwable failure) {
            failure.printStackTrace(); report(mc, "FAIL phase=" + phase + ": " + failure);
            done = true; mc.options.keyShift.setDown(false); mc.stop();
        }
    }

    private static RunningWheelBlockEntity wheel(Minecraft mc) { return (RunningWheelBlockEntity) mc.level.getBlockEntity(WHEEL); }
    private static void use(Minecraft mc, int slot) {
        mc.player.getInventory().selected = slot;
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(WHEEL.getCenter(), Direction.NORTH, WHEEL, false));
    }
    private static void setup(Minecraft mc) {
        var server = mc.getSingleplayerServer(); var level = server.overworld();
        level.setDayTime(6000); level.setWeatherParameters(6000, 0, false, false);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            level.setBlockAndUpdate(new BlockPos(x, 100, z), Blocks.SMOOTH_STONE.defaultBlockState());
            for (int y = 101; y < 105; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
        }
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(-6, 99, -6, 6, 106, 6)).forEach(net.minecraft.world.entity.Entity::discard);
        level.setBlockAndUpdate(WHEEL, CreateIntegration.RUNNING_WHEEL.get().defaultBlockState());
        level.setBlockAndUpdate(WHEEL.east(), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X));
        var player = server.getPlayerList().getPlayer(mc.player.getUUID());
        player.getInventory().clearContent();
        var pigmee = new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get(), 3);
        pigmee.set(DataComponents.CUSTOM_NAME, Component.literal("Runner"));
        player.getInventory().setItem(0, pigmee);
        player.getInventory().setItem(1, new ItemStack(Items.CARROT, 2));
        player.getInventory().setItem(2, new ItemStack(Items.GOLDEN_CARROT, 2));
        player.getInventory().setItem(3, new ItemStack(Items.CARROT_ON_A_STICK));
        var lastUse = new ItemStack(Items.CARROT_ON_A_STICK);
        lastUse.setDamageValue(lastUse.getMaxDamage() - 1);
        player.getInventory().setItem(7, lastUse);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, -1.8, 101, -1.6, Set.of(), -48, 27);
    }
    private static void validateModels(Minecraft mc) {
        var models = new ArrayList<BakedModel>();
        models.add(mc.getBlockRenderer().getBlockModel(CreateIntegration.RUNNING_WHEEL.get().defaultBlockState()));
        models.add(mc.getModelManager().getModel(ModelResourceLocation.inventory(PigmeeCraft.id("pigmee_running_wheel"))));
        models.add(mc.getModelManager().getModel(RunningWheelRenderer.WHEEL));
        models.add(mc.getModelManager().getModel(RunningWheelRenderer.BODY));
        for (var id : RunningWheelRenderer.LEGS) models.add(mc.getModelManager().getModel(id));
        for (var model : models) {
            require(model != mc.getModelManager().getMissingModel(), "Missing model");
            var quads = new ArrayList<>(model.getQuads(null, null, RandomSource.create(42)));
            for (var dir : Direction.values()) quads.addAll(model.getQuads(null, dir, RandomSource.create(42)));
            require(!quads.isEmpty() && quads.stream().noneMatch(q -> q.getSprite().contents().name().getPath().equals("missingno")),
                    "Missing geometry or texture");
        }
    }
    private static void screenshot(Minecraft mc, String name) { Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), ignored -> {}); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void server(Runnable work) { Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { work.run(); } catch (Throwable e) { serverFailure = e; } }); }
    private static void report(Minecraft mc, String text) {
        System.out.println("PIGMEE_WHEEL_CLIENT_PROBE " + text);
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-wheel-result.txt"), text); }
        catch (Exception failure) { throw new RuntimeException(failure); }
    }
}

package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.firework.PigmeeFireworks;
import java.nio.file.Files;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.FireworkShapeFactoryRegistry;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Opt-in isolated world: actual rocket spawn packet, explosion event and particle factory. */
@EventBusSubscriber(modid="pigmeecraft", value=Dist.CLIENT)
public final class PigmeeFireworkClientProbe {
    private static boolean started, done;
    private static int ticks, factories, captureTick = -1;
    private static volatile int rocketId = -1;
    private static volatile Throwable failure;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmee.fireworkClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        try {
            if (!started) {
                if (!(mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen)
                        || mc.getOverlay() != null) return;
                var factory = FireworkShapeFactoryRegistry.get(PigmeeFireworks.shape());
                require(factory != null, "Pigmee shape factory was not registered");
                require(PigmeeFireworks.shape().getName().getString().equals("Pigmee-shaped"), "Missing shape translation");
                FireworkShapeFactoryRegistry.register(PigmeeFireworks.shape(), (starter, trail, flicker, colors, fades) -> {
                    factories++;
                    factory.build(starter, trail, flicker, colors, fades);
                });
                mc.options.pauseOnLostFocus = false;
                mc.options.renderDistance().set(4);
                mc.options.hideGui = true;
                mc.getWindow().setWindowed(1200, 820);
                mc.resizeDisplay();
                started = true;
                var rules = new GameRules();
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                var settings = new LevelSettings("Pigmee firework validation", GameType.CREATIVE, false,
                        Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("PigmeeFirework-" + System.currentTimeMillis(), settings,
                        new WorldOptions(0, false, false),
                        access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT)
                                .createWorldDimensions(), mc.screen);
                return;
            }
            if (mc.player == null || mc.getSingleplayerServer() == null) return;
            ticks++;
            require(ticks < 600, "Timed out waiting for rocket explosion");
            if (failure != null) throw new AssertionError("Server fixture failed", failure);
            if (ticks == 40) {
                mc.getSingleplayerServer().execute(() -> {
                    try {
                        var level = mc.getSingleplayerServer().overworld();
                        level.setDayTime(18000);
                        var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        player.teleportTo(0, 100, 0);
                        player.getAbilities().flying = true;
                        player.onUpdateAbilities();
                        var rocket = new ItemStack(Items.FIREWORK_ROCKET);
                        rocket.set(DataComponents.FIREWORKS, new Fireworks(3,
                                List.of(PigmeeFireworks.displayStar().get(DataComponents.FIREWORK_EXPLOSION))));
                        var entity = new FireworkRocketEntity(level, 0, 104, 18, rocket);
                        level.addFreshEntity(entity);
                        rocketId = entity.getId();
                    } catch (Throwable error) { failure = error; }
                });
            }
            if (rocketId >= 0 && mc.level.getEntity(rocketId) instanceof FireworkRocketEntity rocket) {
                require(rocket.getItem().get(DataComponents.FIREWORKS).explosions().getFirst().shape()
                        == PigmeeFireworks.shape(), "Spawn packet lost Pigmee shape");
                var delta = rocket.position().subtract(mc.player.getEyePosition());
                mc.player.setYRot((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
                mc.player.setXRot((float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance())));
                int id = rocketId;
                rocketId = -1;
                mc.getSingleplayerServer().execute(() -> {
                    var entity = mc.getSingleplayerServer().overworld().getEntity(id);
                    if (entity != null) {
                        entity.level().broadcastEntityEvent(entity, (byte) 17);
                        entity.discard();
                    }
                });
            }
            if (factories > 0 && captureTick < 0) captureTick = ticks + 14;
            if (ticks == captureTick) {
                require(factories == 1, "Expected one explosion factory invocation");
                try (var pixels = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                    pixels.writeToFile(mc.gameDirectory.toPath().resolve("pigmee-firework.png"));
                }
                report(mc, "PASS: native client startup, translation, rocket spawn component sync, explosion event and Pigmee particle factory; screenshot captured.");
                done = true;
                mc.stop();
            }
        } catch (Throwable error) {
            error.printStackTrace();
            report(mc, "FAIL: " + error);
            done = true;
            mc.stop();
        }
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void report(Minecraft mc, String text) {
        System.out.println("PIGMEE_FIREWORK_CLIENT " + text);
        try { Files.writeString(mc.gameDirectory.toPath().resolve("probe-result.txt"), text); }
        catch (Exception error) { throw new RuntimeException(error); }
    }
}

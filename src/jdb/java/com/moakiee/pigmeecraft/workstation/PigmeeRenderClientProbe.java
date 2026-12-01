package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.client.workstation.PigmeeRemoteChunkAccess;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.nio.file.Files;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeRenderClientProbe {
    private static final String WORLD = "PigmeeRenderReview";
    private static final BlockPos MARKER = new BlockPos(720, 100, 4);
    private static int ticks, phase;
    private static boolean opening, done;
    private static volatile UUID actorId;
    private static volatile Throwable serverFailure;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("pigmeecraft.renderClientProbe") || done) return;
        var minecraft = Minecraft.getInstance();
        minecraft.options.pauseOnLostFocus = false;
        minecraft.getToasts().clear();
        try {
            require(++ticks < 2400, "Timeout at phase " + phase);
            if (!opening && minecraft.screen instanceof TitleScreen) {
                opening = true;
                if (Files.exists(minecraft.gameDirectory.toPath().resolve("saves/" + WORLD + "/level.dat"))) {
                    minecraft.createWorldOpenFlows().loadLevel(minecraft.screen, WORLD);
                } else {
                    minecraft.createWorldOpenFlows().createFreshLevel(WORLD,
                            new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                                    new GameRules(), WorldDataConfiguration.DEFAULT),
                            new WorldOptions(71231, false, false),
                            registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                                    .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
                }
                return;
            }
            if (minecraft.player == null || minecraft.getSingleplayerServer() == null || ticks % 20 != 0) return;
            if (serverFailure != null) throw new AssertionError("Server fixture", serverFailure);
            switch (phase) {
                case 0 -> {
                    require(ModList.get().isLoaded("embeddium") == Boolean.getBoolean("pigmeecraft.expectEmbeddium"),
                            "Expected rendering backend is loaded");
                    require(ModList.get().getModContainerById("pigmeecraft").orElseThrow().getModInfo()
                            .getDisplayName().equals("Pigmee Craft"), "English display name is loaded");
                    minecraft.options.renderDistance().set(4);
                    minecraft.getSingleplayerServer().execute(() -> {
                        try { setup(minecraft); } catch (Throwable failure) { serverFailure = failure; }
                    });
                }
                case 1 -> {
                    if (actorId == null || !minecraft.isWindowActive()
                            || PigmeeRemoteControlItem.bound(minecraft.player.getMainHandItem()) == null) return;
                    minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
                }
                case 2 -> {
                    if (!remoteReady(minecraft)) return;
                    verifyView(minecraft);
                    Screenshot.grab(minecraft.gameDirectory, "pigmee-remote-before-reload.png",
                            minecraft.getMainRenderTarget(), ignored -> {});
                    minecraft.levelRenderer.allChanged();
                }
                case 3 -> {
                    if (!remoteReady(minecraft)) return;
                    verifyView(minecraft);
                    Screenshot.grab(minecraft.gameDirectory, "pigmee-remote-after-reload.png",
                            minecraft.getMainRenderTarget(), ignored -> {});
                    minecraft.screen.onClose();
                }
                case 4 -> {
                    require(!(minecraft.screen instanceof PigmeeControlScreen), "Remote control closes");
                    require(minecraft.gameRenderer.getMainCamera().getEntity() == minecraft.player,
                            "Render camera returns to the player");
                    report(minecraft, "PASS: " + (ModList.get().isLoaded("embeddium") ? "Embeddium" : "vanilla")
                            + "; English display name; remote control interaction; distant terrain and camera; allChanged reload; return to body");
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

    private static void setup(Minecraft minecraft) {
        var server = minecraft.getSingleplayerServer();
        var player = server.getPlayerList().getPlayer(minecraft.player.getUUID());
        var level = player.serverLevel();
        level.setDayTime(6000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        for (int offsetX = -4; offsetX <= 4; offsetX++) for (int offsetZ = -4; offsetZ <= 4; offsetZ++) {
            level.setBlockAndUpdate(new BlockPos(offsetX, 99, offsetZ), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(offsetX + 720, 99, offsetZ), Blocks.EMERALD_BLOCK.defaultBlockState());
        }
        level.setBlockAndUpdate(MARKER, Blocks.EMERALD_BLOCK.defaultBlockState());
        player.teleportTo(level, 3.5, 100, .5, 0, 0);
        var manager = PigmeeWorkstationRuntime.manager(server);
        var actor = manager.ids().isEmpty() ? manager.create(player.getUUID(), level, new Vec3(720.5, 100, .5), 0)
                : manager.activate(manager.ids().get(0));
        actor.teleportTo(level, 720.5, 100, .5, 0, 0);
        var remote = new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get());
        PigmeeRemoteControlItem.bind(player, remote, actor);
        player.getInventory().clearContent();
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, remote);
        player.containerMenu.broadcastChanges();
        actorId = actor.getUUID();
    }

    private static boolean remoteReady(Minecraft minecraft) {
        return minecraft.screen instanceof PigmeeControlScreen && minecraft.level.getPlayerByUUID(actorId) != null
                && minecraft.level.getBlockState(MARKER).is(Blocks.EMERALD_BLOCK)
                && minecraft.levelRenderer.countRenderedChunks() > 0;
    }

    private static void verifyView(Minecraft minecraft) {
        require(minecraft.getCameraEntity() == minecraft.player && minecraft.player.getX() < 10,
                "Logical player remains at the body");
        require(minecraft.gameRenderer.getMainCamera().getEntity() == minecraft.level.getPlayerByUUID(actorId)
                && minecraft.gameRenderer.getMainCamera().getPosition().x > 700, "Render camera observes the distant actor");
        var chunks = ((PigmeeRemoteChunkAccess) minecraft.level.getChunkSource()).pigmeecraft$remoteChunks();
        require(chunks.count() > 0 && chunks.count() <= 25, "Bounded remote terrain is available");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void report(Minecraft minecraft, String message) {
        System.out.println("PIGMEE_RENDER_CLIENT_PROBE " + message);
        try { Files.writeString(minecraft.gameDirectory.toPath().resolve("pigmee-render-result.txt"), message); }
        catch (Exception failure) { throw new RuntimeException(failure); }
    }
}

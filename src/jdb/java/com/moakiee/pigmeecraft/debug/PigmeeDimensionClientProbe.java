package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.blockentity.PigmeeDimensionBlockEntity;
import com.moakiee.pigmeecraft.client.PigmeeDimensionScreen;
import com.moakiee.pigmeecraft.dimension.*;
import com.moakiee.pigmeecraft.menu.PigmeeDimensionMenu;
import com.moakiee.pigmeecraft.network.PigmeeDimensionActionPacket;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Opt-in isolated client acceptance. Run twice to test an actual process restart. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeDimensionClientProbe {
    private static final String WORLD = "PigmeeDimensionReview";
    private static final BlockPos ODD = new BlockPos(0, -59, 0), EVEN = new BlockPos(2, -59, 0), CUSTOM = new BlockPos(4, -59, 0);
    private static final BlockPos MARKER = new BlockPos(30, 21, 30);
    private static int phase, ticks;
    private static boolean opening, done, reloading;
    private static volatile Throwable failure;
    private static volatile boolean ready;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeDimensionClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        try {
            if (!opening && mc.gui.screen() instanceof TitleScreen) {
                opening = true;
                reloading = Files.exists(mc.gameDirectory.toPath().resolve("pigmee-dimension-stage1.txt"));
                if (Files.exists(mc.gameDirectory.toPath().resolve("saves/" + WORLD + "/level.dat"))) {
                    mc.createWorldOpenFlows().openWorld(WORLD, () -> report("FAIL: world open"));
                } else {
                    mc.createWorldOpenFlows().createFreshLevel(WORLD,
                            new LevelSettings(WORLD, GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT),
                            new WorldOptions(71231, false, false),
                            registries -> registries.lookupOrThrow(Registries.WORLD_PRESET)
                                    .getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.gui.screen());
                }
                return;
            }
            if (mc.player == null || mc.getSingleplayerServer() == null || ++ticks % 30 != 0) return;
            require(ticks < 2400, "client probe timed out");
            if (failure != null) throw new AssertionError("server acceptance", failure);
            if (reloading) {
                if (phase == 0) {
                    onServer(() -> {
                        var player = player();
                        var data = PigmeeDimensionData.get(player.level().getServer());
                        require(data.countOwned(player.getUUID()) == 3, "owner identities persisted with test-only quota 3");
                        require(player.level().getServer().getLevel(PigmeeDimensions.key(1)) != null, "odd restored before login");
                        var even = player.level().getServer().getLevel(PigmeeDimensions.key(2));
                        var custom = player.level().getServer().getLevel(PigmeeDimensions.key(3));
                        require(custom != null && player.level() == custom, "login restores custom dimension without calling getOrCreate");
                        require(even.getBlockState(MARKER).is(Blocks.EMERALD_BLOCK), "player building survived restart");
                        require(custom.getBlockState(MARKER).is(Blocks.EMERALD_BLOCK), "custom building survived restart");
                        verifyCustom(data.find(3).palette());
                        int expected = 0;
                        for (var pos : java.util.List.of(ODD, EVEN, CUSTOM)) {
                            require(player.level().getServer().overworld().getBlockState(pos).is(PigmeeBlocks.PIGMEE_DIMENSION.get()), "unified entrance");
                            var entrance = (PigmeeDimensionBlockEntity) player.level().getServer().overworld().getBlockEntity(pos);
                            require(entrance.dimensionId() == ++expected && player.getUUID().equals(entrance.placer()), "entrance data persisted");
                        }
                        boolean legacy = Files.exists(mc.gameDirectory.toPath().resolve("legacy-fixture"));
                        require(data.find(1).palette().fill().equals(legacy ? PigmeeDimensionMaterials.floor()
                                : PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.LIGHT_BLUE).get().defaultBlockState()), "fill persisted");
                        require(PigmeeDimensionTravel.leave(player), "persistent return point works after restart");
                        require(player.level().dimension() == Level.OVERWORLD && player.blockPosition().equals(new BlockPos(0, -59, 3)), "original return position restored");
                        PigmeeDimensionMenu.open(player, CUSTOM);
                        ready = true;
                    });
                    phase++;
                } else if (ready && mc.level.dimension() == Level.OVERWORLD && mc.player.containerMenu instanceof PigmeeDimensionMenu restoredMenu && restoredMenu.bound() == 3) {
                    require(restoredMenu.entries().size() == 3, "one menu lists all templates after restart");
                    verifyCustom(restoredMenu.entries().getLast().palette());
                    report("PASS: all three templates, fill, entrance bindings, buildings and custom cells survived restart and in-dimension login");
                    done = true;
                    mc.stop();
                }
                return;
            }
            switch (phase) {
                case 0 -> {
                    mc.options.guiScale().set(2);
                    mc.options.renderDistance().set(6);
                    mc.options.fov().set(60);
                    mc.getWindow().setWindowed(1000, 800);
                    mc.resizeGui();
                    onServer(() -> {
                        var player = player();
                        var level = player.level();
                        level.getGameRules().set(GameRules.RESPAWN_RADIUS, 0, player.level().getServer());
                        level.setBlockAndUpdate(ODD.below(), Blocks.STONE.defaultBlockState());
                        level.setBlockAndUpdate(EVEN.below(), Blocks.STONE.defaultBlockState());
                        level.setBlockAndUpdate(CUSTOM.below(), Blocks.STONE.defaultBlockState());
                        level.setBlockAndUpdate(new BlockPos(0, -60, 3), Blocks.STONE.defaultBlockState());
                        level.setBlockAndUpdate(ODD, PigmeeBlocks.PIGMEE_DIMENSION.get().defaultBlockState());
                        level.setBlockAndUpdate(EVEN, PigmeeBlocks.PIGMEE_DIMENSION.get().defaultBlockState());
                        level.setBlockAndUpdate(CUSTOM, PigmeeBlocks.PIGMEE_DIMENSION.get().defaultBlockState());
                        ((PigmeeDimensionBlockEntity) level.getBlockEntity(ODD)).setPlacer(player.getUUID());
                        ((PigmeeDimensionBlockEntity) level.getBlockEntity(EVEN)).setPlacer(player.getUUID());
                        ((PigmeeDimensionBlockEntity) level.getBlockEntity(CUSTOM)).setPlacer(player.getUUID());
                        player.teleportTo(level, .5, -59, 3.5, java.util.Set.of(), 180, 0, true);
                        PigmeeDimensionMenu.open(player, ODD);
                    });
                }
                case 1 -> {
                    if (!(mc.gui.screen() instanceof PigmeeDimensionScreen)) return;
                    capture("pigmee-create.png");
                    press("center");
                    choose(DyeColor.YELLOW);
                    press("floor");
                    choose(DyeColor.LIGHT_BLUE);
                    setName("奇数工厂");
                    mc.getWindow().setWindowed(640, 480);
                    mc.resizeGui();
                }
                case 2 -> {
                    capture("pigmee-odd-create.png");
                    press("create");
                }
                case 3 -> {
                    require(menu().bound() == 1, "create and bind odd from client packet");
                    var screen = (PigmeeDimensionScreen) mc.gui.screen();
                    require(com.moakiee.pigmeecraft.client.PigmeeDimensionProbeAccess.left(screen) >= 0 && com.moakiee.pigmeecraft.client.PigmeeDimensionProbeAccess.top(screen) >= 0, "menu fits minimum 320x240 GUI");
                    var odd = menu().entries().getFirst();
                    require(odd.kind() == PigmeeDimensionKind.ODD && odd.access().getName().equals("奇数工厂")
                            && odd.palette().center().is(PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.YELLOW).get())
                            && odd.palette().fill().is(PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.LIGHT_BLUE).get())
                            && odd.palette().frame().equals(PigmeeDimensionMaterials.defaultFrame()), "three independent materials after resize");
                    press("settings");
                }
                case 4 -> {
                    capture("pigmee-odd-settings.png");
                    press("public_short");
                    press("save");
                }
                case 5 -> {
                    var odd = menu().entries().getFirst();
                    require(odd.access().getSecurity() == PigmeeDimensionAccess.SecurityLevel.PUBLIC
                            && odd.palette().fill().is(PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.LIGHT_BLUE).get()),
                            "saving privacy retains the selected fill");
                    press("members");
                }
                case 6 -> {
                    capture("pigmee-members.png");
                    press("list");
                    invalidConfigure(100, PigmeeDimensionKind.ODD, 1);
                    invalidConfigure(0, PigmeeDimensionKind.EVEN, 1);
                    invalidConfigure(0, PigmeeDimensionKind.ODD, 255);
                }
                case 7 -> {
                    mc.getWindow().setWindowed(1000, 800); mc.resizeGui();
                    onServer(() -> require(PigmeeDimensionData.get(player().level().getServer()).find(1).access().getName().equals("奇数工厂"), "stale menus, invalid fill and changed template rejected"));
                    press("enter");
                }
                case 8, 13, 25 -> {
                    int id = phase == 8 ? 1 : phase == 13 ? 2 : 3;
                    if (!mc.level.dimension().equals(PigmeeDimensions.key(id))) return;
                    var light = mc.level.environmentAttributes().getDimensionValue(net.minecraft.world.attribute.EnvironmentAttributes.AMBIENT_LIGHT_COLOR);
                    require(light.x() == 1 && light.y() == 1 && light.z() == 1, "unlit cells render at full brightness");
                    if (mc.gui.hud.isHidden() != true) mc.gui.hud.toggle();
                    onServer(() -> {
                        var player = player();
                        require(player.blockPosition().getY() == 21, "safe natural surface arrival");
                        player.setGameMode(GameType.SPECTATOR);
                        player.teleportTo(player.level(), 24, 93, 24, java.util.Set.of(), 180, 90, true);
                        if (id == 1) {
                            require(player.level().getBlockState(new BlockPos(2, 20, 2))
                                    .is(PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.LIGHT_BLUE).get()), "fill generated");
                        }
                        if (id >= 2) player.level().setBlockAndUpdate(MARKER, Blocks.EMERALD_BLOCK.defaultBlockState());
                        if (id == 3) {
                            verifyCustom(PigmeeDimensionData.get(player.level().getServer()).find(3).palette());
                            require(player.level().getBlockState(new BlockPos(-14, 20, -14))
                                    .is(PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.LIME).get()), "custom pattern repeats in negative chunks");
                        }
                    });
                }
                case 9 -> {
                    capture("pigmee-odd-world.png");
                    if (mc.gui.hud.isHidden() != false) mc.gui.hud.toggle();
                    onServer(() -> {
                        var player = player();
                        require(PigmeeDimensionTravel.leave(player), "return from odd");
                        player.setGameMode(GameType.CREATIVE);
                        PigmeeDimensionMenu.open(player, EVEN);
                    });
                }
                case 10 -> {
                    if (!(mc.gui.screen() instanceof PigmeeDimensionScreen)) return;
                    press("new");
                    press("even");
                    press("frame");
                    choose(DyeColor.PURPLE);
                    setName("偶数工厂");
                }
                case 11 -> {
                    capture("pigmee-even-create.png");
                    press("create");
                }
                case 12 -> {
                    require(menu().bound() == 2, "create and bind even from client packet");
                    require(menu().entries().size() == 2 && menu().entries().getLast().kind() == PigmeeDimensionKind.EVEN
                            && menu().entries().getLast().palette().frame().is(PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.PURPLE).get()), "even frame selected");
                    press("enter");
                }
                case 14 -> {
                    capture("pigmee-even-world.png");
                    if (mc.gui.hud.isHidden() != false) mc.gui.hud.toggle();
                    onServer(() -> {
                        require(PigmeeDimensionTravel.leave(player()), "return from even");
                        player().setGameMode(GameType.CREATIVE);
                        PigmeeDimensionMenu.open(player(), CUSTOM);
                    });
                }
                case 15 -> {
                    if (!(mc.gui.screen() instanceof PigmeeDimensionScreen)) return;
                    press("new");
                    press("custom");
                    press("edit_pattern");
                    mc.getWindow().setWindowed(640, 480); mc.resizeGui();
                }
                case 16 -> {
                    var screen = (PigmeeDimensionScreen) mc.gui.screen();
                    require(com.moakiee.pigmeecraft.client.PigmeeDimensionProbeAccess.left(screen) >= 0 && com.moakiee.pigmeecraft.client.PigmeeDimensionProbeAccess.top(screen) >= 0, "custom editor fits minimum GUI");
                    require(screen.children().stream().filter(widget -> widget instanceof net.minecraft.client.gui.components.AbstractButton button && button.visible).count() == 294,
                            "256 grid buttons + 33 material buttons + 5 editor actions visible");
                    choose(DyeColor.WHITE);
                    press("fill");
                    choose(DyeColor.CYAN);
                    stroke(0, 0, 15, 0); stroke(15, 0, 15, 15); stroke(15, 15, 0, 15); stroke(0, 15, 0, 0);
                    choose(DyeColor.PINK);
                    String[] heart = {"........", ".PP..PP.", "PPPPPPPP", "PPPPPPPP", ".PPPPPP.", "..PPPP..", "...PP...", "........"};
                    for (int z = 0; z < 8; z++) for (int x = 0; x < 8; x++) if (heart[z].charAt(x) == 'P') stroke(x + 4, z + 4, x + 4, z + 4);
                    screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(com.moakiee.pigmeecraft.client.PigmeeDimensionProbeAccess.left(screen) + 13, com.moakiee.pigmeecraft.client.PigmeeDimensionProbeAccess.top(screen) + 47, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT, 0)), false);
                    screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(com.moakiee.pigmeecraft.client.PigmeeDimensionProbeAccess.left(screen) + 13, com.moakiee.pigmeecraft.client.PigmeeDimensionProbeAccess.top(screen) + 47, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT, 0)));
                    stroke(1, 2, 1, 2);
                    choose(DyeColor.LIME); stroke(2, 2, 2, 2);
                }
                case 17 -> {
                    capture("pigmee-custom-editor.png");
                    press("done");
                    press("edit_pattern");
                    choose(DyeColor.RED); stroke(3, 3, 3, 3);
                    press("cancel");
                }
                case 18 -> {
                    capture("pigmee-custom-create.png");
                    setName("自定义工厂");
                    press("create");
                }
                case 19 -> {
                    require(menu().bound() == 3, "custom created through actual editor controls");
                    verifyCustom(menu().entries().getLast().palette());
                    var pattern = PigmeeDimensionPattern.encode(menu().entries().getLast().palette().cells());
                    net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new PigmeeDimensionActionPacket(menu().containerId, PigmeeDimensionActionPacket.CONFIGURE,
                            3, "forged-grid", PigmeeDimensionKind.CUSTOM, 0, 0, 1, false, "", (byte) 0, new byte[255]));
                    pattern[255] = (byte) 255;
                    net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new PigmeeDimensionActionPacket(menu().containerId, PigmeeDimensionActionPacket.CONFIGURE,
                            3, "forged-grid", PigmeeDimensionKind.CUSTOM, 0, 0, 1, false, "", (byte) 0, pattern));
                }
                case 20 -> {
                    onServer(() -> {
                        var entry = PigmeeDimensionData.get(player().level().getServer()).find(3);
                        require(entry.access().getName().equals("自定义工厂"), "malformed grid requests cannot mutate metadata");
                        verifyCustom(entry.palette());
                    });
                    capture("pigmee-list.png");
                    press("settings");
                }
                case 21 -> {
                    capture("pigmee-custom-settings.png");
                    press("list");
                    pressLabel("#1  奇数工厂");
                }
                case 22 -> {
                    capture("pigmee-bind.png");
                    press("bind");
                }
                case 23 -> {
                    require(menu().bound() == 1, "custom entrance rebinds to odd");
                    pressLabel("#3  自定义工厂");
                    press("bind");
                }
                case 24 -> {
                    require(menu().bound() == 3, "entrance rebinds to custom");
                    mc.getWindow().setWindowed(1000, 800); mc.resizeGui();
                    press("enter");
                }
                case 26 -> {
                    capture("pigmee-custom-world.png");
                    Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-dimension-stage1.txt"), "PASS: stage one; restart required\n");
                    done = true;
                    mc.stop();
                }
            }
            phase++;
        } catch (Throwable error) {
            report("FAIL phase " + phase + ": " + error);
            error.printStackTrace();
            done = true;
            mc.stop();
        }
    }

    private static PigmeeDimensionMenu menu() { return (PigmeeDimensionMenu) Minecraft.getInstance().player.containerMenu; }

    private static void verifyCustom(PigmeeChunkGenerator.Palette palette) {
        require(palette.custom() && palette.cells().size() == 256, "custom surface has 256 cells");
        require(palette.cells().get(2 * 16 + 2).is(PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.LIME).get()), "selected cell color retained");
        require(palette.cells().get(2 * 16 + 1).is(PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.CYAN).get()), "right click picked the existing color");
        require(palette.cells().get(3 * 16 + 3).equals(PigmeeDimensionMaterials.floor()), "cancel discards unconfirmed edits");
        for (int x = 0; x < 16; x++) require(palette.cells().get(x).is(PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.CYAN).get()), "drag covers every cell along the stroke");
    }

    private static void setName(String value) {
        Minecraft.getInstance().gui.screen().children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                .map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow().setValue(value);
    }

    private static void press(String key) {
        pressLabel(net.minecraft.network.chat.Component.translatable("gui.pigmeecraft.pigmee_dimension." + key).getString());
    }

    private static void pressLabel(String label) {
        var mc = Minecraft.getInstance();
        var button = mc.gui.screen().children().stream().filter(widget -> widget instanceof net.minecraft.client.gui.components.AbstractButton b
                && b.visible && b.active && b.getMessage().getString().equals(label))
                .map(net.minecraft.client.gui.components.AbstractButton.class::cast).findFirst().orElseThrow();
        mc.gui.screen().mouseClicked(new net.minecraft.client.input.MouseButtonEvent(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        mc.gui.screen().mouseReleased(new net.minecraft.client.input.MouseButtonEvent(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)));
    }

    private static void choose(DyeColor color) {
        pressLabel(PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(color).get().getName().getString());
    }

    private static void stroke(int x0, int z0, int x1, int z1) {
        var screen = (PigmeeDimensionScreen) Minecraft.getInstance().gui.screen();
        int left = com.moakiee.pigmeecraft.client.PigmeeDimensionProbeAccess.left(screen) + 13, top = com.moakiee.pigmeecraft.client.PigmeeDimensionProbeAccess.top(screen) + 47;
        screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(left + x0 * 10, top + z0 * 10, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        screen.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(left + x1 * 10, top + z1 * 10, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), (x1 - x0) * 10, (z1 - z0) * 10);
        screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(left + x1 * 10, top + z1 * 10, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)));
    }
    private static ServerPlayer player() {
        var mc = Minecraft.getInstance();
        return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
    }
    private static void invalidConfigure(int offset, PigmeeDimensionKind kind, int fill) {
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new PigmeeDimensionActionPacket(menu().containerId + offset, PigmeeDimensionActionPacket.CONFIGURE,
                1, "forged", kind, 0, 0, fill, false, "", (byte) 0, new byte[0]));
    }
    private static void onServer(Runnable action) {
        Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { action.run(); } catch (Throwable error) { failure = error; } });
    }
    private static void capture(String name) {
        var mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1, text -> {});
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void report(String message) {
        System.out.println("PIGMEE_DIMENSION_CLIENT_PROBE " + message);
        try { Files.writeString(Minecraft.getInstance().gameDirectory.toPath().resolve("pigmee-dimension-client-probe.txt"), message + "\n"); }
        catch (Exception error) { error.printStackTrace(); }
    }
}

package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.blockentity.PigmeeDimensionBlockEntity;
import com.moakiee.pigmeecraft.client.PigmeeDimensionScreen;
import com.moakiee.pigmeecraft.client.gui.PigmeeButton;
import com.moakiee.pigmeecraft.dimension.*;
import com.moakiee.pigmeecraft.menu.PigmeeDimensionMenu;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Opt-in visual & geometry audit probe for PigmeeDimensionScreen and PigmeeDimensionBlock. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeDimensionUiProbe {
    private static final String WORLD = "PigmeeUiInspect";
    private static final BlockPos ENTRANCE = new BlockPos(0, -59, 0);
    private static int phase, ticks;
    private static boolean opening, done, langReloading;
    private static volatile Throwable failure;
    private static final List<String> REPORT = new ArrayList<>();

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeDimensionUiProbe") || done) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        try {
            if (mc.gui.overlay() != null) return;
            if (!opening && mc.gui.screen() instanceof TitleScreen) {
                opening = true;
                if (Files.exists(mc.gameDirectory.toPath().resolve("saves/" + WORLD + "/level.dat"))) {
                    mc.createWorldOpenFlows().openWorld(WORLD, () -> finish("FAIL: world open"));
                } else {
                    mc.createWorldOpenFlows().createFreshLevel(WORLD,
                            new LevelSettings(WORLD, GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT),
                            new WorldOptions(71232, false, false),
                            registries -> registries.lookupOrThrow(Registries.WORLD_PRESET)
                                    .getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.gui.screen());
                }
                return;
            }
            if (mc.player == null || mc.getSingleplayerServer() == null || ++ticks % 25 != 0) return;
            if (ticks > 3600) throw new AssertionError("UI probe timed out at phase " + phase);
            if (failure != null) throw new AssertionError("server step failed at phase " + phase, failure);
            if (langReloading) {
                langReloading = false;
                onServer(() -> PigmeeDimensionMenu.open(player(), ENTRANCE));
                return;
            }

            switch (phase) {
                case 0 -> {
                    mc.options.guiScale().set(2);
                    mc.options.renderDistance().set(6);
                    mc.options.fov().set(50);
                    if (mc.gui.hud.isHidden() != true) mc.gui.hud.toggle();
                    mc.getWindow().setWindowed(1000, 800);
                    mc.resizeGui();
                    onServer(() -> {
                        var player = player();
                        var level = player.level();
                        level.getServer().clockManager().setTotalTicks(level.dimensionType().defaultClock().orElseThrow(), 6000);
                        player().level().getServer().getWeatherData().setRaining(false);
                        level.getGameRules().set(GameRules.RESPAWN_RADIUS, 0, player.level().getServer());
                        for (int x = -5; x <= 5; x++) {
                            for (int z = -4; z <= 5; z++) {
                                level.setBlockAndUpdate(new BlockPos(x, -60, z), Blocks.SMOOTH_STONE.defaultBlockState());
                                level.setBlockAndUpdate(new BlockPos(x, -59, z), Blocks.AIR.defaultBlockState());
                            }
                        }
                        // Showcase row: Bank, Building Block, Dimension Entrance (center), Return Point, Tank
                        level.setBlockAndUpdate(new BlockPos(-2, -59, 0), PigmeeBlocks.PIGMEE_BANK.get().defaultBlockState());
                        level.setBlockAndUpdate(new BlockPos(-1, -59, 0), PigmeeBlocks.PIGMEE_BUILDING_BLOCK.get().defaultBlockState());
                        level.setBlockAndUpdate(ENTRANCE, PigmeeBlocks.PIGMEE_DIMENSION.get().defaultBlockState());
                        level.setBlockAndUpdate(new BlockPos(1, -59, 0), PigmeeBlocks.PIGMEE_DIMENSION_RETURN.get().defaultBlockState());
                        level.setBlockAndUpdate(new BlockPos(2, -59, 0), PigmeeBlocks.PIGMEE_TANK.get().defaultBlockState());
                        ((PigmeeDimensionBlockEntity) level.getBlockEntity(ENTRANCE)).setPlacer(player.getUUID());
                        player.setGameMode(GameType.SPECTATOR);
                        player.teleportTo(level, 0.5, -56.4, 3.8, Set.of(), 180f, 32f, true);
                    });
                }
                case 1 -> {
                    var entrance = PigmeeBlocks.PIGMEE_DIMENSION.get();
                    var model = mc.getModelManager().getBlockStateModelSet().get(entrance.defaultBlockState());
                    var sprite = model.particleMaterial(mc.level, ENTRANCE, entrance.defaultBlockState()).sprite().contents().name().toString();
                    if (!sprite.endsWith("block/pigmee_dimension_side") || sprite.contains("missingno")) {
                        throw new AssertionError("Unexpected entrance sprite: " + sprite);
                    }
                    require(mc.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("pigmeecraft:items/pigmee_dimension.json")).isPresent(), "entrance item definition");
                    var returnSprite = mc.getModelManager().getBlockStateModelSet().get(PigmeeBlocks.PIGMEE_DIMENSION_RETURN.get().defaultBlockState())
                            .particleMaterial(mc.level, ENTRANCE, PigmeeBlocks.PIGMEE_DIMENSION_RETURN.get().defaultBlockState()).sprite().contents().name().toString();
                    if (!returnSprite.endsWith("block/pigmee_dimension_return_side") || returnSprite.contains("missingno")) {
                        throw new AssertionError("Unexpected return sprite: " + returnSprite);
                    }
                    capture("00-block-row.png");
                    onServer(() -> {
                        var player = player();
                        player.teleportTo(player.level(), 1.9, -57.1, 1.9, Set.of(), 135f, 35f, true);
                    });
                }
                case 2 -> {
                    capture("00-block-closeup.png");
                    if (mc.gui.hud.isHidden() != false) mc.gui.hud.toggle();
                    onServer(() -> {
                        var player = player();
                        player.setGameMode(GameType.CREATIVE);
                        player.getInventory().setItem(0, new ItemStack(PigmeeBlocks.PIGMEE_DIMENSION.get()));
                        player.getInventory().setSelectedSlot(0);
                        player.teleportTo(player.level(), 0.5, -58.2, 2.6, Set.of(), 180f, 24f, true);
                        if (!Boolean.getBoolean("pigmeecraft.pigmeeDimensionUiProbe.blocksOnly")) {
                            PigmeeDimensionMenu.open(player, ENTRANCE);
                        }
                    });
                }
                case 3 -> {
                    if (Boolean.getBoolean("pigmeecraft.pigmeeDimensionUiProbe.blocksOnly")) {
                        capture("00-block-hotbar.png");
                        finish("PASS: verified new pigmee_dimension 16x16 textures and block/item rendering");
                        return;
                    }
                    if (!(mc.gui.screen() instanceof PigmeeDimensionScreen)) return;
                    auditScreen("01-zh-create-odd");
                    capture("01-zh-create-odd.png");
                    press("center");
                    choosePlain(DyeColor.YELLOW);
                    press("floor");
                    choosePlain(DyeColor.LIGHT_BLUE);
                    setEditBox("奇数工厂");
                }
                case 4 -> {
                    auditScreen("02-zh-create-odd-styled");
                    capture("02-zh-create-odd-styled.png");
                    press("even");
                }
                case 5 -> {
                    auditScreen("03-zh-create-even");
                    capture("03-zh-create-even.png");
                    press("custom");
                }
                case 6 -> {
                    auditScreen("04-zh-create-custom");
                    capture("04-zh-create-custom.png");
                    press("edit_pattern");
                }
                case 7 -> {
                    choosePlain(DyeColor.WHITE);
                    press("fill");
                    choosePlain(DyeColor.CYAN);
                    stroke(0, 0, 15, 0); stroke(15, 0, 15, 15); stroke(15, 15, 0, 15); stroke(0, 15, 0, 0);
                    choosePlain(DyeColor.PINK);
                    stroke(4, 5, 6, 5); stroke(9, 5, 11, 5); stroke(4, 6, 11, 6); stroke(5, 7, 10, 7); stroke(6, 8, 9, 8); stroke(7, 9, 8, 9);
                    // Select one of the longest material names to verify word-wrap clearance.
                    chooseFramed(DyeColor.LIGHT_GRAY);
                }
                case 8 -> {
                    auditScreen("05-zh-editor-longname");
                    capture("05-zh-editor-longname.png");
                    mc.getWindow().setWindowed(640, 480);
                    mc.resizeGui();
                }
                case 9 -> {
                    auditScreen("06-zh-editor-minres");
                    capture("06-zh-editor-minres.png");
                    press("done");
                }
                case 10 -> {
                    auditScreen("07-zh-create-custom-minres");
                    capture("07-zh-create-custom-minres.png");
                    mc.gui.setScreen(null);
                    mc.getWindow().setWindowed(1000, 800);
                    mc.resizeGui();
                    onServer(PigmeeDimensionUiProbe::populateFixtureWorlds);
                }
                case 11 -> {
                    if (!(mc.gui.screen() instanceof PigmeeDimensionScreen)) return;
                    // Select entry #2 so both Bind and Enter buttons are visible.
                    pressLabel("#2  偶数生产线");
                }
                case 12 -> {
                    auditScreen("08-zh-list-page1");
                    capture("08-zh-list-page1.png");
                    pressLabel(">");
                }
                case 13 -> {
                    auditScreen("09-zh-list-page2");
                    capture("09-zh-list-page2.png");
                    pressLabel("<");
                    pressLabel("#1  奇数工厂");
                    press("settings");
                }
                case 14 -> {
                    auditScreen("10-zh-settings-odd");
                    capture("10-zh-settings-odd.png");
                    press("list");
                    pressLabel("#3  自定义工厂");
                    press("settings");
                }
                case 15 -> {
                    auditScreen("11-zh-settings-custom");
                    capture("11-zh-settings-custom.png");
                    press("list");
                    pressLabel("#1  奇数工厂");
                    press("members");
                }
                case 16 -> {
                    // Click second member row to populate edit box and activate Apply button.
                    pressLabel("AdminPigmee");
                }
                case 17 -> {
                    auditScreen("12-zh-members-page1");
                    capture("12-zh-members-page1.png");
                    pressLabel(">");
                }
                case 18 -> {
                    auditScreen("13-zh-members-page2");
                    capture("13-zh-members-page2.png");
                    // Switch language to English for full bilingual UI audit.
                    mc.gui.setScreen(null);
                    mc.options.languageCode = "en_us";
                    mc.getLanguageManager().setSelected("en_us");
                    mc.reloadResourcePacks();
                    langReloading = true;
                }
                case 19 -> {
                    if (!(mc.gui.screen() instanceof PigmeeDimensionScreen)) return;
                    pressLabel("#2  偶数生产线");
                }
                case 20 -> {
                    auditScreen("14-en-list-page1");
                    capture("14-en-list-page1.png");
                    press("new");
                }
                case 21 -> {
                    auditScreen("15-en-create-odd");
                    capture("15-en-create-odd.png");
                    press("list");
                    pressLabel("#3  自定义工厂");
                    press("settings");
                }
                case 22 -> {
                    auditScreen("16-en-settings-custom");
                    capture("16-en-settings-custom.png");
                    press("edit_pattern");
                }
                case 23 -> {
                    chooseFramed(DyeColor.LIGHT_GRAY);
                }
                case 24 -> {
                    auditScreen("17-en-editor-longname");
                    capture("17-en-editor-longname.png");
                    press("cancel");
                    press("list");
                    pressLabel("#1  奇数工厂");
                    press("members");
                }
                case 25 -> {
                    pressLabel("AdminPigmee");
                }
                case 26 -> {
                    auditScreen("18-en-members-page1");
                    capture("18-en-members-page1.png");
                    // Fill quota to 8/8 to inspect disabled New tab state.
                    mc.gui.setScreen(null);
                    onServer(PigmeeDimensionUiProbe::fillRemainingQuota);
                }
                case 27 -> {
                    if (!(mc.gui.screen() instanceof PigmeeDimensionScreen)) return;
                    auditScreen("19-en-quota-full");
                    capture("19-en-quota-full.png");
                    finish("PASS: captured 20 screenshots and geometry audit");
                }
            }
            phase++;
        } catch (Throwable error) {
            error.printStackTrace();
            finish("FAIL phase " + phase + ": " + error);
        }
    }

    private static void populateFixtureWorlds() {
        var player = player();
        var data = PigmeeDimensionData.get(player.level().getServer());
        if (data.entries().isEmpty()) {
            var oddPalette = new PigmeeChunkGenerator.Palette(
                    PigmeeDimensionMaterials.defaultFrame(),
                    PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.YELLOW).get().defaultBlockState(),
                    PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.LIGHT_BLUE).get().defaultBlockState(),
                    List.of());
            var e1 = data.create(player, "奇数工厂", PigmeeDimensionKind.ODD, oddPalette, true);
            // Add 4 synthetic members via NBT round-trip so the 3-row member pager is exercised.
            injectSyntheticMembers(e1.access());
            data.setDirty();

            var evenPalette = new PigmeeChunkGenerator.Palette(
                    PigmeeBlocks.PIGMEE_FRAMED_BUILDING_PANELS.get(DyeColor.PURPLE).get().defaultBlockState(),
                    PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.PINK).get().defaultBlockState(),
                    PigmeeDimensionMaterials.floor(),
                    List.of());
            data.create(player, "偶数生产线", PigmeeDimensionKind.EVEN, evenPalette, false);

            var customCells = PigmeeDimensionPattern.template(false,
                    PigmeeBlocks.PIGMEE_FRAMED_BUILDING_PANELS.get(DyeColor.CYAN).get().defaultBlockState(),
                    PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(DyeColor.PINK).get().defaultBlockState(),
                    PigmeeDimensionMaterials.floor());
            var customPalette = new PigmeeChunkGenerator.Palette(
                    PigmeeDimensionMaterials.defaultFrame(),
                    PigmeeDimensionMaterials.defaultCenter(),
                    PigmeeDimensionMaterials.floor(),
                    customCells);
            data.create(player, "自定义工厂", PigmeeDimensionKind.CUSTOM, customPalette, true);

            data.create(player, "超长名称猪咪自动化工业流水线测试区", PigmeeDimensionKind.ODD, oddPalette, false);
            data.create(player, "Pigmee Industrial Hub", PigmeeDimensionKind.EVEN, evenPalette, true);
            data.create(player, "备用仓库世界", PigmeeDimensionKind.ODD, oddPalette, false);

            var be = (PigmeeDimensionBlockEntity) player.level().getBlockEntity(ENTRANCE);
            be.bind(e1.id());
        }
        PigmeeDimensionMenu.open(player, ENTRANCE);
    }

    private static void fillRemainingQuota() {
        var player = player();
        var data = PigmeeDimensionData.get(player.level().getServer());
        var palette = new PigmeeChunkGenerator.Palette(
                PigmeeDimensionMaterials.defaultFrame(),
                PigmeeDimensionMaterials.defaultCenter(),
                PigmeeDimensionMaterials.floor(),
                List.of());
        while (data.countOwned(player.getUUID()) < 8) {
            data.create(player, "QuotaWorld-" + (data.entries().size() + 1), PigmeeDimensionKind.ODD, palette, false);
        }
        PigmeeDimensionMenu.open(player, ENTRANCE);
    }

    private static void injectSyntheticMembers(PigmeeDimensionAccess access) {
        var tag = new CompoundTag();
        access.writeToTag(tag);
        ListTag list = tag.getListOrEmpty("members");
        addMember(list, UUID.fromString("11111111-1111-1111-1111-111111111111"), "AdminPigmee", PigmeeDimensionAccess.AccessLevel.ADMIN);
        addMember(list, UUID.fromString("22222222-2222-2222-2222-222222222222"), "BuilderAlice", PigmeeDimensionAccess.AccessLevel.USER);
        addMember(list, UUID.fromString("33333333-3333-3333-3333-333333333333"), "SuperLongPlayerName12345", PigmeeDimensionAccess.AccessLevel.USER);
        tag.put("members", list);
        access.readFromTag(tag);
    }

    private static void addMember(ListTag list, UUID uuid, String name, PigmeeDimensionAccess.AccessLevel level) {
        var m = new CompoundTag();
        m.store("uuid", net.minecraft.core.UUIDUtil.CODEC, uuid);
        m.putString("name", name);
        m.putByte("level", level.getId());
        list.add(m);
    }

    private static void auditScreen(String tag) {
        var mc = Minecraft.getInstance();
        var font = mc.font;
        var screen = (PigmeeDimensionScreen) mc.gui.screen();
        int gl = com.moakiee.pigmeecraft.client.PigmeeDimensionProbeAccess.left(screen), gt = com.moakiee.pigmeecraft.client.PigmeeDimensionProbeAccess.top(screen);
        int gw = screen.getXSize(), gh = screen.getYSize();
        var sb = new StringBuilder();
        sb.append("=== ").append(tag)
                .append(" [lang=").append(mc.options.languageCode)
                .append(" win=").append(screen.width).append("x").append(screen.height)
                .append(" gui=").append(gw).append("x").append(gh)
                .append(" pos=(").append(gl).append(",").append(gt).append(")] ===\n");

        if (gl < 0 || gt < 0 || gl + gw > screen.width || gt + gh > screen.height) {
            sb.append("  [WARN] GUI out of viewport bounds!\n");
        }

        List<AbstractWidget> widgets = screen.children().stream()
                .filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast)
                .filter(w -> w.visible)
                .toList();

        int oobCount = 0;
        for (var w : widgets) {
            int rx = w.getX() - gl, ry = w.getY() - gt;
            if (rx < 0 || ry < 0 || rx + w.getWidth() > gw || ry + w.getHeight() > gh) {
                oobCount++;
                sb.append(String.format("  [OOB] %s (%d,%d %dx%d) msg='%s'%n",
                        w.getClass().getSimpleName(), rx, ry, w.getWidth(), w.getHeight(), w.getMessage().getString()));
            }
            // Skip 256 grid cells (10x10) and palette swatches (<=18x18) when checking button text clipping.
            if (w instanceof AbstractButton btn && !(w.getWidth() <= 18 && w.getHeight() <= 18)) {
                String msg = btn.getMessage().getString();
                int textW = font.width(msg);
                int avail;
                if (ry == 0 && w.getHeight() == 22) {
                    avail = 42; // tab label width
                } else if (w instanceof PigmeeButton) {
                    avail = w.getWidth() - 6;
                } else if (w.getWidth() == 268 && (w.getHeight() == 25 || w.getHeight() == 20)) {
                    avail = w.getHeight() == 25 ? 129 : 184; // list row / member row name column
                } else if (w.getWidth() == 196 && w.getHeight() == 20) {
                    avail = 36; // part button prefix label ("Border"/"Center"/"Fill")
                } else {
                    avail = w.getWidth() - 4;
                }
                if (textW > avail) {
                    sb.append(String.format("  [CLIP] (%d,%d %dx%d) msg='%s' textW=%d > avail=%d%n",
                            rx, ry, w.getWidth(), w.getHeight(), msg, textW, avail));
                }
            }
        }

        // Check pairwise overlaps among all visible widgets.
        int overlaps = 0;
        for (int i = 0; i < widgets.size(); i++) {
            var a = widgets.get(i);
            for (int j = i + 1; j < widgets.size(); j++) {
                var b = widgets.get(j);
                int ox = Math.min(a.getX() + a.getWidth(), b.getX() + b.getWidth()) - Math.max(a.getX(), b.getX());
                int oy = Math.min(a.getY() + a.getHeight(), b.getY() + b.getHeight()) - Math.max(a.getY(), b.getY());
                if (ox > 0 && oy > 0) {
                    overlaps++;
                    sb.append(String.format("  [OVERLAP] (%d,%d %dx%d '%s') <-> (%d,%d %dx%d '%s') by %dx%d%n",
                            a.getX() - gl, a.getY() - gt, a.getWidth(), a.getHeight(), a.getMessage().getString(),
                            b.getX() - gl, b.getY() - gt, b.getWidth(), b.getHeight(), b.getMessage().getString(), ox, oy));
                }
            }
        }

        // Check editor long-name word wrap height vs "plain" label at y=72 (width=111 beside swatch).
        if (gw == 318) {
            var longName = PigmeeBlocks.PIGMEE_FRAMED_BUILDING_PANELS.get(DyeColor.LIGHT_GRAY).get().getName();
            int lines = font.split(longName, 111).size();
            int bottomY = 42 + lines * 9;
            sb.append(String.format("  [EDITOR_WRAP] '%s' -> %d lines, bottomY=%d (plain label at y=72)%n",
                    longName.getString(), lines, bottomY));
        }

        // Check default border material fit in part button (avail=132px).
        var defaultFrame = PigmeeDimensionMaterials.defaultFrame().getBlock().getName().getString();
        if (font.width(defaultFrame) > 132) {
            sb.append(String.format("  [PART_CLIP] '%s' w=%d > 132%n", defaultFrame, font.width(defaultFrame)));
        }

        // Check settings dynamic badge + sizeLabel clearance.
        for (var kind : PigmeeDimensionKind.values()) {
            String k = Component.translatable("gui.pigmeecraft.pigmee_dimension." + kind.name().toLowerCase()).getString();
            String s = Component.translatable("gui.pigmeecraft.pigmee_dimension." + kind.name().toLowerCase() + "_size").getString();
            int sizeX = 48 + font.width(k) + 12 + 8;
            if (sizeX + font.width(s) > 278) {
                sb.append(String.format("  [SIZE_CLIP] '%s' endX=%d > 278%n", s, sizeX + font.width(s)));
            }
        }

        sb.append(String.format("  summary: widgets=%d oob=%d overlaps=%d%n", widgets.size(), oobCount, overlaps));
        REPORT.add(sb.toString());
        System.out.print(sb);
    }

    private static void setEditBox(String value) {
        Minecraft.getInstance().gui.screen().children().stream()
                .filter(EditBox.class::isInstance)
                .map(EditBox.class::cast)
                .findFirst().orElseThrow().setValue(value);
    }

    private static void press(String key) {
        pressLabel(Component.translatable("gui.pigmeecraft.pigmee_dimension." + key).getString());
    }

    private static void pressLabel(String label) {
        var mc = Minecraft.getInstance();
        var button = mc.gui.screen().children().stream()
                .filter(widget -> widget instanceof AbstractButton b && b.visible && b.active
                        && b.getMessage().getString().equals(label))
                .map(AbstractButton.class::cast)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Button not found: " + label));
        mc.gui.screen().mouseClicked(new net.minecraft.client.input.MouseButtonEvent(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        mc.gui.screen().mouseReleased(new net.minecraft.client.input.MouseButtonEvent(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)));
    }

    private static void choosePlain(DyeColor color) {
        pressLabel(PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(color).get().getName().getString());
    }

    private static void chooseFramed(DyeColor color) {
        pressLabel(PigmeeBlocks.PIGMEE_FRAMED_BUILDING_PANELS.get(color).get().getName().getString());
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

    private static void onServer(Runnable action) {
        Minecraft.getInstance().getSingleplayerServer().execute(() -> {
            try { action.run(); } catch (Throwable error) { failure = error; }
        });
    }

    private static void capture(String name) {
        var mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1, text -> {});
    }

    private static void finish(String status) {
        done = true;
        System.out.println("PIGMEE_UI_PROBE " + status);
        try {
            var dir = Minecraft.getInstance().gameDirectory.toPath();
            var out = dir.resolve("pigmee-ui-audit.txt");
            var content = String.join("\n", REPORT) + "\nRESULT: " + status + "\n";
            Files.writeString(out, content, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (Exception e) {
            e.printStackTrace();
        }
        Minecraft.getInstance().stop();
    }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}

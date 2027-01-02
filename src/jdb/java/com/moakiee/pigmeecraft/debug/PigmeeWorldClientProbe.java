package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.client.story.BookScreen;
import com.moakiee.pigmeecraft.client.story.FinderScreen;
import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.moakiee.pigmeecraft.story.*;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeWorldClientProbe {
    private static final boolean TERRAIN = Boolean.getBoolean("pigmeecraft.worldTerrain");
    private static final String WORLD = TERRAIN ? "PigmeeTerrainReview" : "PigmeeWorldReview";
    private static int phase, ticks;
    private static boolean opening, done;
    private static volatile Throwable failure;
    private static volatile BlockPos before;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.worldProbe") || done) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        try {
            if (!opening && mc.gui.screen() instanceof TitleScreen) {
                opening = true;
                if (Files.exists(mc.gameDirectory.toPath().resolve("saves/" + WORLD + "/level.dat"))) {
                    mc.createWorldOpenFlows().openWorld(WORLD, () -> report("FAIL: world open"));
                } else {
                    mc.createWorldOpenFlows().createFreshLevel(WORLD,
                            new LevelSettings(WORLD, GameType.SURVIVAL, new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                            new WorldOptions(71231, true, false),
                            registries -> registries.lookupOrThrow(Registries.WORLD_PRESET)
                                    .getOrThrow(TERRAIN ? WorldPresets.NORMAL : WorldPresets.FLAT).value().createWorldDimensions(), mc.gui.screen());
                }
                return;
            }
            if (mc.player == null || mc.getSingleplayerServer() == null || ++ticks % 28 != 0) return;
            if (failure != null) throw new AssertionError("server acceptance", failure);
            if (TERRAIN) {
                terrain(mc);
                return;
            }
            switch (phase++) {
                case 0 -> {
                    mc.options.guiScale().set(2);
                    mc.options.renderDistance().set(5);
                    mc.getWindow().setWindowed(960, 680);
                    mc.resizeGui();
                    onServer(() -> {
                        var p = player();
                        p.teleportTo(p.level(), 3.5, -60, 6.5, java.util.Set.of(), 0, 0, true);
                        if (Files.exists(mc.gameDirectory.toPath().resolve("saves/" + WORLD + "/verified-order.txt"))) {
                            require(story().sent && story().endless, "order and endless state survived a restart");
                        }
                        p.getInventory().clearContent();
                        p.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG).remove("pigmeecraft:story");
                        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeItems.STORY_BOOK.get()));
                        p.inventoryMenu.broadcastChanges();
                        p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
                    });
                }
                case 1 -> {
                    require(mc.gui.screen() instanceof BookScreen, "book screen");
                    capture("farm.png");
                    press("pick");
                }
                case 2 -> {
                    mc.gui.screen().onClose();
                    onServer(() -> {
                        var p = player();
                        require(story().picked, "client action reached server");
                        Story s = new Story();
                        s.population = 12000;
                        s.carrots = 40;
                        s.wisdom = 16;
                        s.bought[5] = 5;
                        s.tech = 4;
                        s.pages = 1;
                        s.memories = 4000;
                        s.worlds = 4;
                        s.laws = 4;
                        s.tiles = 175;
                        p.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG).put("pigmeecraft:story", s.save());
                        StoryServer.open(p);
                    });
                }
                case 3 -> press("jobs");
                case 4 -> { capture("jobs.png"); press("tech"); }
                case 5 -> { capture("tech.png"); press("memory"); }
                case 6 -> { capture("memory.png"); press("cosmos"); }
                case 7 -> { capture("space.png"); press("album"); }
                case 8 -> {
                    capture("album.png");
                    onServer(() -> {
                        var p = player();
                        var s = story();
                        require(s.tiles > 175, "online");
                        s.tiles = 256;
                        p.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG).put("pigmeecraft:story", s.save());
                        for (int i = 0; i < 36; i++) if (p.getInventory().getNonEquipmentItems().get(i).isEmpty())
                            p.getInventory().setItem(i, new ItemStack(Items.STONE));
                    });
                }
                case 9 -> { capture("order.png"); press("send"); }
                case 10 -> onServer(() -> {
                    var p = player();
                    require(!story().sent, "full inventory");
                    for (int i = 0; i < 36; i++) if (p.getInventory().getNonEquipmentItems().get(i).is(Items.STONE))
                        p.getInventory().setItem(i, ItemStack.EMPTY);
                });
                case 11 -> press("send");
                case 12 -> {
                    capture("ending.png");
                    net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new StoryPackets.Move(Story.Action.SEND, 0, 0));
                }
                case 13 -> {
                    press("endless");
                    onServer(() -> {
                        var p = player();
                        require(story().sent && p.getInventory().countItem(PigmeeFumos.WORLD_PIGMEE_ITEM.get()) == 1
                                && p.getInventory().countItem(PigmeeItems.HONEY_GLAZED_CARROT.get()) == 3
                                && p.getInventory().countItem(Items.FIREWORK_ROCKET) == 3, "one payout");
                    });
                }
                case 14 -> {
                    press("album");
                }
                case 15 -> {
                    capture("album-endless.png");
                    press("reviewEnding");
                }
                case 16 -> {
                    press("backAlbum");
                    mc.gui.screen().onClose();
                    onServer(() -> {
                        var p = player();
                        require(story().endless, "endless");
                        var doll = p.getInventory().getNonEquipmentItems().stream().filter(i -> i.is(PigmeeFumos.WORLD_PIGMEE_ITEM.get())).findFirst().orElseThrow();
                        p.setItemInHand(InteractionHand.MAIN_HAND, doll.copy());
                        doll.setCount(0);
                        p.inventoryMenu.broadcastChanges();
                        before = p.blockPosition();
                        p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
                    });
                }
                case 17 -> {
                    require(mc.gui.screen() instanceof FinderScreen, "finder");
                    click("minecraft:plains");
                }
                case 18 -> { capture("biome.png"); press("go"); }
                case 19 -> {
                    require(mc.gui.screen() == null, "finder closed after biome travel");
                    capture("arrival.png");
                    onServer(() -> WorldFinder.open(player()));
                }
                case 20 -> {
                    require(mc.gui.screen() instanceof FinderScreen, "finder reopened");
                    press("structures");
                }
                case 21 -> { capture("structures.png"); click("village_plains"); }
                case 22 -> {
                    capture("village.png");
                    // Clicking another target within the 5 s cooldown must keep the located village ready to travel.
                    click("stronghold");
                }
                case 23 -> press("go");
                case 24 -> {
                    require(mc.gui.screen() == null, "finder closed after structure travel");
                    capture("arrived.png");
                    onServer(() -> {
                        var p = player();
                        require(p.blockPosition().distSqr(before) > 16 && p.level().getBlockState(p.blockPosition()).isAir(),
                                "structure travel " + before + " -> " + p.blockPosition());
                        require(PigmeeCommonConfig.worldMode() == PigmeeCommonConfig.WorldMode.FULL, "default config");
                    });
                }
                case 25 -> onServer(() -> {
                    var p = player();
                    before = p.blockPosition();
                    mode(PigmeeCommonConfig.WorldMode.LOCATE_ONLY);
                    WorldFinder.open(p);
                });
                case 26 -> click("minecraft:plains");
                case 27 -> {
                    capture("only.png");
                    require(mc.gui.screen().children().stream().anyMatch(w -> w instanceof AbstractButton b && !b.active &&
                            b.getMessage().getString().equals(Component.translatable("story.pigmeecraft.only").getString())), "locate only");
                    net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new StoryPackets.Request(StoryPackets.Search.TELEPORT, ""));
                }
                case 28 -> {
                    mc.gui.screen().onClose();
                    onServer(() -> {
                        var p = player();
                        require(p.blockPosition().equals(before), "locate only did not travel");
                        mode(PigmeeCommonConfig.WorldMode.DISABLED);
                        WorldFinder.open(p);
                    });
                }
                case 29 -> {
                    require(!(mc.gui.screen() instanceof FinderScreen), "disabled");
                    net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new StoryPackets.Request(StoryPackets.Search.STRUCTURE, "minecraft:village_plains"));
                    net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new StoryPackets.Request(StoryPackets.Search.TELEPORT, ""));
                }
                case 30 -> onServer(() -> {
                    require(player().blockPosition().equals(before), "disabled did not travel");
                    mode(PigmeeCommonConfig.WorldMode.FULL);
                });
                case 31 -> onServer(() -> {
                    var p = player();
                    p.teleportTo(p.level(), 3.5, -60, 6.5, java.util.Set.of(), 0, 26, true);
                    var doll = new BlockPos(3, -60, 9);
                    p.level().setBlockAndUpdate(doll, PigmeeFumos.WORLD_PIGMEE.get().defaultBlockState());
                    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                });
                case 32 -> capture("world-doll.png");
                case 33 -> {
                    Files.writeString(mc.gameDirectory.toPath().resolve("saves/" + WORLD + "/verified-order.txt"), "sent");
                    report("PASS book, buttons, full inventory retry, one reward, endless, review, biome/structure locate+cooldown+travel, locate-only and disabled");
                    done = true;
                    mc.stop();
                }
            }
        } catch (Throwable error) {
            error.printStackTrace();
            report("FAIL phase " + phase + " " + error);
            done = true;
            mc.stop();
        }
    }

    private static void terrain(Minecraft mc) {
        switch (phase++) {
            case 0 -> onServer(() -> {
                var p = player();
                p.teleportTo(p.level(), 9.5, 65, -5.5, java.util.Set.of(), 0, 0, true);
                before = p.blockPosition();
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeFumos.WORLD_PIGMEE_ITEM.get()));
                p.inventoryMenu.broadcastChanges();
                WorldFinder.open(p);
            });
            case 1 -> choose("minecraft:desert");
            case 2 -> {
                if (!ready("go")) { phase--; return; }
                capture("desert.png");
                press("go");
            }
            case 3 -> {
                if (mc.gui.screen() != null) { phase--; return; }
                capture("desert-arrival.png");
            }
            case 4 -> onServer(() -> {
                var p = player();
                System.out.println("PIGMEE_TERRAIN " + before + " -> " + p.blockPosition() + " "
                        + p.level().getBiome(p.blockPosition()).getRegisteredName());
                require(p.blockPosition().distSqr(before) > 256
                        && p.level().getBiome(p.blockPosition()).is(net.minecraft.world.level.biome.Biomes.DESERT),
                        "desert destination");
                WorldFinder.open(p);
            });
            case 5 -> {
                require(mc.gui.screen() instanceof FinderScreen, "finder reopened for stronghold");
                press("structures");
            }
            case 6 -> choose("minecraft:stronghold");
            case 7 -> {
                if (!ready("go")) { phase--; return; }
                capture("stronghold.png");
                press("go");
            }
            case 8 -> {
                if (mc.gui.screen() != null) { phase--; return; }
                capture("stronghold-arrival.png");
            }
            case 9 -> onServer(() -> {
                var p = player();
                var pos = p.blockPosition();
                System.out.println("PIGMEE_TERRAIN stronghold " + pos);
                var level = p.level();
                var stronghold = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                        .get(net.minecraft.resources.Identifier.withDefaultNamespace("stronghold")).orElseThrow().value();
                require(level.structureManager().getStructureAt(pos, stronghold).isValid()
                        && level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir(), "stronghold interior");
            });
            case 10 -> {
                report("PASS normal terrain desert and stronghold");
                done = true;
                mc.stop();
            }
        }
    }

    private static void choose(String id) {
        var screen = Minecraft.getInstance().gui.screen();
        screen.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                .map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow().setValue(id);
        click(id);
    }

    private static void mode(PigmeeCommonConfig.WorldMode mode) {
        net.neoforged.neoforge.common.ModConfigSpec.EnumValue<PigmeeCommonConfig.WorldMode> setting =
                PigmeeCommonConfig.SPEC.getValues().get("worldPigmee.mode");
        setting.set(mode);
    }

    private static Story story() {
        return Story.load(player().getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG).getCompoundOrEmpty("pigmeecraft:story"));
    }
    private static boolean ready(String key) {
        var screen = Minecraft.getInstance().gui.screen();
        String label = Component.translatable("story.pigmeecraft." + key).getString();
        return screen != null && screen.children().stream().anyMatch(w -> w instanceof AbstractButton b
                && b.visible && b.active && b.getMessage().getString().contains(label));
    }
    private static void press(String key) { click(Component.translatable("story.pigmeecraft." + key).getString()); }
    private static void click(String label) {
        var screen = Minecraft.getInstance().gui.screen();
        var button = screen.children().stream().filter(w -> w instanceof AbstractButton b && b.visible && b.active
                && b.getMessage().getString().contains(label)).map(AbstractButton.class::cast).findFirst().orElseThrow(() -> new AssertionError(label));
        screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(button.getX() + 4, button.getY() + 4, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(button.getX() + 4, button.getY() + 4, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)));
    }
    private static ServerPlayer player() {
        var mc = Minecraft.getInstance();
        return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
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
        System.out.println("PIGMEE_WORLD_CLIENT_PROBE " + message);
        try { Files.writeString(Minecraft.getInstance().gameDirectory.toPath().resolve(TERRAIN ? "pigmee-terrain-client-probe.txt" : "pigmee-world-client-probe.txt"), message + "\n"); }
        catch (Exception error) { error.printStackTrace(); }
    }
}

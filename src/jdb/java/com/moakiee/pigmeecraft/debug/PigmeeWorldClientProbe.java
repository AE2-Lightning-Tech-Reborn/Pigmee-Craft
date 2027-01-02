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
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.PacketDistributor;

@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeWorldClientProbe {
    private static final boolean TERRAIN = Boolean.getBoolean("pigmeecraft.worldTerrain");
    private static final String WORLD = TERRAIN ? "PigmeeTerrainReview" : "PigmeeWorldReview";
    private static int phase, ticks;
    private static boolean opening, done;
    private static volatile Throwable failure;
    private static volatile BlockPos before;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!Boolean.getBoolean("pigmeecraft.worldProbe") || done) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        try {
            if (!opening && mc.screen instanceof TitleScreen) {
                opening = true;
                if (Files.exists(mc.gameDirectory.toPath().resolve("saves/" + WORLD + "/level.dat"))) {
                    mc.createWorldOpenFlows().loadLevel(mc.screen, WORLD);
                } else {
                    var rules = new GameRules();
                    rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                    mc.createWorldOpenFlows().createFreshLevel(WORLD,
                            new LevelSettings(WORLD, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                            new WorldOptions(71231, true, false),
                            registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                                    .getHolderOrThrow(TERRAIN ? WorldPresets.NORMAL : WorldPresets.FLAT).value().createWorldDimensions());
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
                    mc.resizeDisplay();
                    onServer(() -> {
                        var p = player();
                        mode(PigmeeCommonConfig.WorldMode.FULL);
                        p.teleportTo(p.serverLevel(), 3.5, -60, 6.5, 0, 0);
                        if (Files.exists(mc.gameDirectory.toPath().resolve("saves/" + WORLD + "/verified-order.txt"))) {
                            require(story().sent && story().endless, "order and endless state survived a restart");
                        }
                        p.getInventory().clearContent();
                        p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).remove("pigmeecraft:story");
                        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeItems.STORY_BOOK.get()));
                        p.inventoryMenu.broadcastChanges();
                        p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
                    });
                }
                case 1 -> {
                    require(mc.screen instanceof BookScreen, "book screen");
                    capture("farm.png");
                    press("pick");
                }
                case 2 -> {
                    mc.screen.onClose();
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
                        p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).put("pigmeecraft:story", s.save());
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
                        p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).put("pigmeecraft:story", s.save());
                        for (int i = 0; i < 36; i++) if (p.getInventory().items.get(i).isEmpty())
                            p.getInventory().setItem(i, new ItemStack(Items.STONE));
                    });
                }
                case 9 -> { capture("order.png"); press("send"); }
                case 10 -> onServer(() -> {
                    var p = player();
                    require(!story().sent, "full inventory");
                    for (int i = 0; i < 36; i++) if (p.getInventory().items.get(i).is(Items.STONE))
                        p.getInventory().setItem(i, ItemStack.EMPTY);
                });
                case 11 -> press("send");
                case 12 -> {
                    capture("ending.png");
                    com.moakiee.pigmeecraft.network.PigmeeNetwork.sendToServer(new StoryPackets.Move(Story.Action.SEND, 0, 0));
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
                    mc.screen.onClose();
                    onServer(() -> {
                        var p = player();
                        require(story().endless, "endless");
                        var doll = p.getInventory().items.stream().filter(i -> i.is(PigmeeFumos.WORLD_PIGMEE_ITEM.get())).findFirst().orElseThrow();
                        p.setItemInHand(InteractionHand.MAIN_HAND, doll.copy());
                        doll.setCount(0);
                        p.inventoryMenu.broadcastChanges();
                        before = p.blockPosition();
                        p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
                    });
                }
                case 17 -> {
                    require(mc.screen instanceof FinderScreen, "finder");
                    click("minecraft:plains");
                }
                case 18 -> { capture("biome.png"); press("go"); }
                case 19 -> {
                    require(mc.screen == null, "finder closed after biome travel");
                    capture("arrival.png");
                    onServer(() -> WorldFinder.open(player()));
                }
                case 20 -> {
                    require(mc.screen instanceof FinderScreen, "finder reopened");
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
                    require(mc.screen == null, "finder closed after structure travel");
                    capture("arrived.png");
                    onServer(() -> {
                        var p = player();
                        require(p.blockPosition().distSqr(before) > 16 && p.level().getBlockState(p.blockPosition()).isAir(),
                                "structure travel " + before + " -> " + p.blockPosition());
                        require(PigmeeCommonConfig.worldMode() == PigmeeCommonConfig.WorldMode.FULL, "default config");
                    });
                }
                case 25 -> {
                    // Freeze player motion while checking rejected teleport requests.
                    mc.player.setNoGravity(true);
                    mc.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    onServer(() -> {
                        var p = player();
                        p.setNoGravity(true);
                        p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                        before = p.blockPosition();
                        mode(PigmeeCommonConfig.WorldMode.LOCATE_ONLY);
                        WorldFinder.open(p);
                    });
                }
                case 26 -> click("minecraft:plains");
                case 27 -> {
                    capture("only.png");
                    require(mc.screen.children().stream().anyMatch(w -> w instanceof AbstractButton b && !b.active &&
                            b.getMessage().getString().equals(Component.translatable("story.pigmeecraft.only").getString())), "locate only");
                    com.moakiee.pigmeecraft.network.PigmeeNetwork.sendToServer(new StoryPackets.Request(StoryPackets.Search.TELEPORT, ""));
                }
                case 28 -> {
                    mc.screen.onClose();
                    onServer(() -> {
                        var p = player();
                        require(p.blockPosition().equals(before), "locate only did not travel: " + before + " -> " + p.blockPosition());
                        mode(PigmeeCommonConfig.WorldMode.DISABLED);
                        WorldFinder.open(p);
                    });
                }
                case 29 -> {
                    require(!(mc.screen instanceof FinderScreen), "disabled");
                    com.moakiee.pigmeecraft.network.PigmeeNetwork.sendToServer(new StoryPackets.Request(StoryPackets.Search.STRUCTURE, "minecraft:village_plains"));
                    com.moakiee.pigmeecraft.network.PigmeeNetwork.sendToServer(new StoryPackets.Request(StoryPackets.Search.TELEPORT, ""));
                }
                case 30 -> onServer(() -> {
                    require(player().blockPosition().equals(before), "disabled did not travel");
                    mode(PigmeeCommonConfig.WorldMode.FULL);
                });
                case 31 -> onServer(() -> {
                    var p = player();
                    p.setNoGravity(false);
                    p.teleportTo(p.serverLevel(), 3.5, -60, 6.5, 0, 26);
                    var doll = new BlockPos(3, -60, 9);
                    p.serverLevel().setBlockAndUpdate(doll, PigmeeFumos.WORLD_PIGMEE.get().defaultBlockState());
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
                p.teleportTo(p.serverLevel(), 9.5, 65, -5.5, 0, 0);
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
                if (mc.screen != null) { phase--; return; }
                capture("desert-arrival.png");
            }
            case 4 -> onServer(() -> {
                var p = player();
                System.out.println("PIGMEE_TERRAIN " + before + " -> " + p.blockPosition() + " "
                        + p.level().getBiome(p.blockPosition()).unwrapKey().orElseThrow().location().toString());
                require(p.blockPosition().distSqr(before) > 256
                        && p.level().getBiome(p.blockPosition()).is(net.minecraft.world.level.biome.Biomes.DESERT),
                        "desert destination");
                WorldFinder.open(p);
            });
            case 5 -> {
                require(mc.screen instanceof FinderScreen, "finder reopened for stronghold");
                press("structures");
            }
            case 6 -> choose("minecraft:stronghold");
            case 7 -> {
                if (!ready("go")) { phase--; return; }
                capture("stronghold.png");
                press("go");
            }
            case 8 -> {
                if (mc.screen != null) { phase--; return; }
                capture("stronghold-arrival.png");
            }
            case 9 -> onServer(() -> {
                var p = player();
                var pos = p.blockPosition();
                System.out.println("PIGMEE_TERRAIN stronghold " + pos);
                var level = p.serverLevel();
                var stronghold = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                        .get(new net.minecraft.resources.ResourceLocation("stronghold"));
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
        var screen = Minecraft.getInstance().screen;
        screen.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                .map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow().setValue(id);
        click(id);
    }

    private static void mode(PigmeeCommonConfig.WorldMode mode) {
        net.minecraftforge.common.ForgeConfigSpec.EnumValue<PigmeeCommonConfig.WorldMode> setting =
                PigmeeCommonConfig.SPEC.getValues().get("worldPigmee.mode");
        setting.set(mode);
    }

    private static Story story() {
        return Story.load(player().getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound("pigmeecraft:story"));
    }
    private static boolean ready(String key) {
        var screen = Minecraft.getInstance().screen;
        String label = Component.translatable("story.pigmeecraft." + key).getString();
        return screen != null && screen.children().stream().anyMatch(w -> w instanceof AbstractButton b
                && b.visible && b.active && b.getMessage().getString().contains(label));
    }
    private static void press(String key) { click(Component.translatable("story.pigmeecraft." + key).getString()); }
    private static void click(String label) {
        var screen = Minecraft.getInstance().screen;
        var button = screen.children().stream().filter(w -> w instanceof AbstractButton b && b.visible && b.active
                && b.getMessage().getString().contains(label)).map(AbstractButton.class::cast).findFirst().orElseThrow(() -> new AssertionError(label));
        screen.mouseClicked(button.getX() + 4, button.getY() + 4, 0);
        screen.mouseReleased(button.getX() + 4, button.getY() + 4, 0);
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
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), text -> {});
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void report(String message) {
        System.out.println("PIGMEE_WORLD_CLIENT_PROBE " + message);
        try { Files.writeString(Minecraft.getInstance().gameDirectory.toPath().resolve(TERRAIN ? "pigmee-terrain-client-probe.txt" : "pigmee-world-client-probe.txt"), message + "\n"); }
        catch (Exception error) { error.printStackTrace(); }
    }
}

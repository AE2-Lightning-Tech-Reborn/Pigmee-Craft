package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import java.nio.file.Files;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Real client packet and rendering probe; excluded from release jars. */
@EventBusSubscriber(modid = PigmeeCraft.MODID, value = Dist.CLIENT)
public final class HakimiClientProbe {
    private static final BlockPos FLOOR = new BlockPos(0, 100, 0);
    private static final AtomicInteger SERVER_SPITS = new AtomicInteger();
    private static final AtomicInteger CLIENT_SPITS = new AtomicInteger();
    private static final AtomicInteger HAKIMI_SOUNDS = new AtomicInteger();
    private static final AtomicInteger PIGLIN_SAMPLES = new AtomicInteger();
    private static final AtomicInteger LLAMA_SOUNDS = new AtomicInteger();
    private static int ticks, phase;
    private static boolean done;
    private static volatile Throwable serverFailure;

    @SubscribeEvent
    public static void soundPlayed(PlaySoundSourceEvent event) {
        if (!Boolean.getBoolean("pigmee.hakimiClientProbe")) return;
        var id = event.getSound().getLocation();
        if (id.equals(PigmeeCraft.id("hakimi_hiss"))) {
            HAKIMI_SOUNDS.incrementAndGet();
            var sample = event.getSound().getSound().getLocation();
            if (sample.getNamespace().equals("minecraft") && sample.getPath().matches("mob/piglin/angry[1-4]")) {
                PIGLIN_SAMPLES.incrementAndGet();
            }
        }
        if (id.equals(net.minecraft.sounds.SoundEvents.LLAMA_SPIT.getLocation())) LLAMA_SOUNDS.incrementAndGet();
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (Boolean.getBoolean("pigmee.hakimiClientProbe") && event.getEntity() instanceof LlamaSpit) {
            (event.getLevel().isClientSide() ? CLIENT_SPITS : SERVER_SPITS).incrementAndGet();
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmee.hakimiClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (mc.player == null || mc.getSingleplayerServer() == null || ++ticks % 20 != 0) return;
        try {
            require(ticks < 600, "Timed out at phase " + phase);
            if (serverFailure != null) throw new AssertionError("Server fixture", serverFailure);
            switch (phase) {
                case 0 -> {
                    mc.getWindow().setWindowed(1000, 800);
                    mc.options.guiScale().set(3);
                    mc.resizeDisplay();
                    mc.getSingleplayerServer().execute(() -> {
                        try { setup(mc); } catch (Throwable failure) { serverFailure = failure; }
                    });
                }
                case 1 -> {
                    mc.player.getInventory().selected = 0;
                    if (!mc.player.getMainHandItem().is(PigmeeFumos.HAKIMI_FUMO_ITEM)) return;
                    checkModels(mc);
                    require(mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND).consumesAction(), "Main-hand use rejected");
                }
                case 2 -> {
                    require(SERVER_SPITS.get() == 1 && CLIENT_SPITS.get() == 1, "One server spit must reach the client");
                    require(mc.gameMode.useItem(mc.player, InteractionHand.OFF_HAND).consumesAction(), "Offhand use rejected");
                }
                case 3 -> {
                    require(SERVER_SPITS.get() == 2 && CLIENT_SPITS.get() == 2, "Offhand spit did not synchronize");
                    require(mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit()).consumesAction(), "Block use rejected");
                }
                case 4 -> {
                    require(SERVER_SPITS.get() == 3 && CLIENT_SPITS.get() == 3, "Block click must emit one spit");
                    require(mc.level.getBlockState(FLOOR.above()).isAir(), "Normal click unexpectedly placed a doll");
                    mc.options.keyShift.setDown(true);
                }
                case 5 -> {
                    require(mc.player.isShiftKeyDown(), "Sneak input did not apply");
                    require(mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit()).consumesAction(), "Sneak placement rejected");
                }
                case 6 -> {
                    mc.options.keyShift.setDown(false);
                    require(mc.level.getBlockState(FLOOR.above()).is(PigmeeFumos.HAKIMI_FUMO.get()), "Placed doll did not synchronize");
                    require(mc.level.getBlockEntity(FLOOR.above()) instanceof FumoBlockEntity, "Placed doll lost its renderer entity");
                    require(SERVER_SPITS.get() == 3, "Placement unexpectedly fired");
                    require(HAKIMI_SOUNDS.get() == 3 && PIGLIN_SAMPLES.get() == 3 && LLAMA_SOUNDS.get() == 0,
                            "Each shot must play one vanilla angry Piglin sample; sounds=" + HAKIMI_SOUNDS.get()
                                    + "; Piglin samples=" + PIGLIN_SAMPLES.get());
                    require(mc.player.getMainHandItem().getCount() == 1 && mc.player.getOffhandItem().getCount() == 1,
                            "Only placement should consume one doll");
                }
                case 7 -> Screenshot.grab(mc.gameDirectory, "hakimi-review.png", mc.getMainRenderTarget(), ignored -> {});
                case 8 -> finish(mc, "PASS: item/block models, honey tint, real main/offhand and block-use packets, "
                        + "three server-only projectiles synchronized once each, three decoded vanilla angry Piglin samples and no llama sound, "
                        + "sneak placement, block entity and item counts.");
                default -> throw new AssertionError("Unexpected phase " + phase);
            }
            phase++;
        } catch (Throwable failure) {
            failure.printStackTrace();
            finish(mc, "FAIL phase=" + phase + ": " + failure);
        }
    }

    private static BlockHitResult hit() {
        return new BlockHitResult(FLOOR.getCenter().add(0, 0.5, 0), Direction.UP, FLOOR, false);
    }

    private static void setup(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        var player = server.getPlayerList().getPlayer(mc.player.getUUID());
        var level = player.serverLevel();
        level.setDayTime(6000);
        level.setWeatherParameters(6000, 0, false, false);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        for (int x = -4; x <= 4; x++) for (int z = -5; z <= 5; z++) {
            level.setBlockAndUpdate(new BlockPos(x, 100, z), Blocks.SMOOTH_STONE.defaultBlockState());
            for (int y = 101; y <= 105; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
        }
        level.setBlockAndUpdate(new BlockPos(-1, 101, 1), PigmeeFumos.PIGMEE_FUMO.get().defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(1, 101, 1), PigmeeFumos.HAKIMI_FUMO.get().defaultBlockState());
        player.getInventory().clearContent();
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, PigmeeFumos.HAKIMI_FUMO_ITEM.toStack(2));
        player.setItemInHand(InteractionHand.OFF_HAND, PigmeeFumos.HAKIMI_FUMO_ITEM.toStack());
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, 0.5, 101, -2.5, Set.of(), 0, 20);
    }

    private static void checkModels(Minecraft mc) {
        var state = PigmeeFumos.HAKIMI_FUMO.get().defaultBlockState();
        var item = mc.getModelManager().getModel(ModelResourceLocation.inventory(PigmeeCraft.id("hakimi_fumo")));
        var block = mc.getBlockRenderer().getBlockModel(state);
        for (var model : new net.minecraft.client.resources.model.BakedModel[]{item, block}) {
            require(model != mc.getModelManager().getMissingModel(), "Missing Hakimi model");
            var quads = new java.util.ArrayList<>(model.getQuads(state, null, RandomSource.create(42)));
            for (var direction : Direction.values()) quads.addAll(model.getQuads(state, direction, RandomSource.create(42)));
            require(!quads.isEmpty() && quads.stream().noneMatch(q -> q.getSprite().contents().name().getPath().equals("missingno")),
                    "Missing Hakimi geometry/texture");
        }
        int itemColor = mc.getItemColors().getColor(PigmeeFumos.HAKIMI_FUMO_ITEM.toStack(), 0);
        require(itemColor != -1 && itemColor == mc.getBlockColors().getColor(state, null, null, 0), "Honey color must match on item and block");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void finish(Minecraft mc, String result) {
        done = true;
        mc.options.keyShift.setDown(false);
        try { Files.writeString(mc.gameDirectory.toPath().resolve("hakimi-client-result.txt"), result + "\n"); }
        catch (Exception failure) { throw new RuntimeException(failure); }
        mc.stop();
    }
}

package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import dev.dubhe.anvilcraft.client.gui.screen.EmberSmithingScreen;
import dev.dubhe.anvilcraft.inventory.EmberSmithingMenu;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;

@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeAnvilCraftClientProbe {
    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (Boolean.getBoolean("pigmee.anvilCraftClientProbe")) Probe.tick(Minecraft.getInstance());
    }

    private static final class Probe {
        private record ForgeCase(String template, String material, int inputSize) {}

        private enum Phase { TITLE, JOIN, CURIO, OPEN_FORGE, CHECK_FORGE, DONE }

        private static final BlockPos FORGE = new BlockPos(2, 81, 0);
        private static final List<ForgeCase> FORGE_CASES = List.of(
                new ForgeCase("two_to_one_smithing_template", "multiphase_transcendium", 2),
                new ForgeCase("four_to_one_smithing_template", "heavy_halberd_core", 4),
                new ForgeCase("eight_to_one_smithing_template", "multiphase_matter", 8));
        private static final long DEADLINE = Util.getMillis() + 120_000;
        private static Phase phase = Phase.TITLE;
        private static int forgeCase;
        private static int visibleTicks;
        private static CompletableFuture<Void> serverTask = CompletableFuture.completedFuture(null);

        private static void tick(Minecraft mc) {
            if (phase == Phase.DONE) return;
            try {
                require(Util.getMillis() < DEADLINE, "Timed out during " + phase);
                if (!serverTask.isDone()) return;
                serverTask.join();
                switch (phase) {
                    case TITLE -> createWorld(mc);
                    case JOIN -> {
                        // A newly joined player has 60 ticks of spawn protection.
                        if (mc.player == null || mc.getSingleplayerServer() == null || mc.player.tickCount < 80) return;
                        setup(mc);
                        phase = Phase.CURIO;
                    }
                    case CURIO -> checkCurio(mc);
                    case OPEN_FORGE -> {
                        if (!(mc.screen instanceof EmberSmithingScreen)) return;
                        visibleTicks = 0;
                        selectTemplate(mc, FORGE_CASES.getFirst());
                        phase = Phase.CHECK_FORGE;
                    }
                    case CHECK_FORGE -> checkForge(mc);
                    case DONE -> {}
                }
            } catch (Exception | AssertionError failure) {
                failure.printStackTrace();
                finish(mc, "FAIL during " + phase + ": " + failure);
            }
        }

        private static void createWorld(Minecraft mc) {
            if (!(mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen)
                    || mc.getOverlay() != null) return;
            require(AnvilPigmees.loaded() && ModList.get().isLoaded("curios"), "Probe requires AnvilCraft and Curios");
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(4);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            var settings = new LevelSettings("Pigmee AnvilCraft probe", GameType.SURVIVAL, false,
                    Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("AnvilCraftProbe-" + System.currentTimeMillis(), settings,
                    new WorldOptions(0L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT)
                            .createWorldDimensions(), mc.screen);
            phase = Phase.JOIN;
        }

        private static void setup(Minecraft mc) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            onServer(mc, player -> {
                var level = player.serverLevel();
                level.setDayTime(6000);
                for (BlockPos pos : BlockPos.betweenClosed(-3, 80, -3, 3, 80, 3)) {
                    level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
                }
                level.setBlockAndUpdate(FORGE, forgeBlock().defaultBlockState());
                player.connection.teleport(0.5, 81.0, 0.5, 0.0F, 0.0F);
                var head = CuriosApi.getCuriosInventory(player)
                        .flatMap(inventory -> inventory.getStacksHandler("head")).orElseThrow();
                ItemStack frost = AnvilPigmees.item(Variant.FROST).getDefaultInstance();
                require(head.getStacks().isItemValid(0, frost), "Curios head slot rejected Frost Pigmee");
                float health = player.getHealth();
                var freeze = level.damageSources().freeze();
                require(player.hurt(freeze, 2.0F) && player.getHealth() < health, "Control hit did not cause freeze damage");
                player.setHealth(health);
                player.invulnerableTime = 0;
                head.getStacks().setStackInSlot(0, frost);
                player.hurt(freeze, 2.0F);
                require(player.getHealth() == health, "Curios-equipped Frost Pigmee did not protect against freezing");
            });
        }

        private static void checkCurio(Minecraft mc) throws Exception {
            var head = CuriosApi.getCuriosInventory(mc.player).flatMap(inventory -> inventory.getStacksHandler("head"));
            if (head.isEmpty() || !PigmeeStackData.is(head.get().getStacks().getStackInSlot(0), Variant.FROST)
                    || !mc.level.getBlockState(FORGE).is(forgeBlock())) return;
            require(head.get().getRenders().getFirst(), "Curios head rendering is disabled");
            require(mc.player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "Frost Pigmee should be wearing through Curios");
            if (++visibleTicks < 10) return;
            var models = mc.getModelManager();
            var original = models.getModel(ModelResourceLocation.inventory(BuiltInRegistries.ITEM.getKey(PigmeeFumos.PIGMEE_FUMO_ITEM.get())));
            var headTransform = original.getTransforms().getTransform(ItemDisplayContext.HEAD);
            for (Variant variant : Variant.values()) {
                var item = AnvilPigmees.item(variant);
                require(CuriosRendererRegistry.getRenderer(item).isPresent(), "Missing Curios renderer for " + variant);
                var model = models.getModel(ModelResourceLocation.inventory(BuiltInRegistries.ITEM.getKey(item)));
                require(model != models.getMissingModel()
                                && model.getTransforms().getTransform(ItemDisplayContext.HEAD).equals(headTransform),
                        "Incorrect head model for " + variant);
            }
            capture(mc, "curios-frost");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            var hit = new BlockHitResult(Vec3.atCenterOf(FORGE).add(0, 0.5, 0), Direction.UP, FORGE, false);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            phase = Phase.OPEN_FORGE;
        }

        private static void selectTemplate(Minecraft mc, ForgeCase test) {
            onServer(mc, player -> {
                var menu = (EmberSmithingMenu) player.containerMenu;
                menu.getSlot(0).set(ItemStack.EMPTY);
                ItemStack pigmee = AnvilPigmees.item(Variant.TRANSCENDENT).getDefaultInstance();
                require(PigmeeSmithing.bindTemplate(pigmee, anvilItem(test.template()), player.level()), "Failed to bind " + test.template());
                menu.getSlot(0).set(pigmee);
                menu.getSlot(1).set(anvilItem(test.material()));
                require(menu.getInputSize() == test.inputSize(), "Incorrect server input count for " + test.template());
            });
        }

        private static void checkForge(Minecraft mc) throws Exception {
            var screen = (EmberSmithingScreen) mc.screen;
            var menu = screen.getMenu();
            ForgeCase test = FORGE_CASES.get(forgeCase);
            if (!PigmeeStackData.template(menu.getSlot(0).getItem()).is(anvilItem(test.template()).getItem())
                    || !menu.getSlot(1).getItem().is(anvilItem(test.material()).getItem())) return;
            if (++visibleTicks < 3) return;
            require(menu.getInputSize() == test.inputSize(), "Incorrect client input count for " + test.template());
            var slotEnabled = EmberSmithingScreen.class.getDeclaredMethod("isSlotEnabled", int.class);
            slotEnabled.setAccessible(true);
            var shears = Items.SHEARS.getDefaultInstance();
            for (int slot = 2; slot < 10; slot++) {
                boolean active = slot - 2 < test.inputSize();
                require((boolean) slotEnabled.invoke(screen, slot) == active && menu.getSlot(slot).mayPlace(shears) == active,
                        "Incorrect screen or slot state for " + test.template() + " at slot " + slot);
            }
            capture(mc, "ember-forge-" + test.inputSize());
            visibleTicks = 0;
            forgeCase++;
            if (forgeCase == FORGE_CASES.size()) {
                finish(mc, "PASS: Curios head sync, Frost protection, Pigmee head models and all three Ember forge layouts.");
            } else {
                selectTemplate(mc, FORGE_CASES.get(forgeCase));
            }
        }

        private static ItemStack anvilItem(String path) {
            return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("anvilcraft", path)).getDefaultInstance();
        }

        private static Block forgeBlock() {
            return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("anvilcraft", "ember_smithing_table"))
                    .orElseThrow();
        }

        private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
            var id = mc.player.getUUID();
            var server = mc.getSingleplayerServer();
            serverTask = server.submit(() -> action.accept(server.getPlayerList().getPlayer(id)));
        }

        private static void capture(Minecraft mc, String name) throws Exception {
            try (var pixels = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                pixels.writeToFile(mc.gameDirectory.toPath().resolve(name + ".png"));
            }
        }

        private static void finish(Minecraft mc, String report) {
            phase = Phase.DONE;
            System.out.println("PIGMEE_ANVILCRAFT_CLIENT " + report);
            try {
                Files.writeString(mc.gameDirectory.toPath().resolve("probe-result.txt"), report);
            } catch (Exception failure) {
                throw new IllegalStateException("Could not write probe result", failure);
            } finally {
                mc.stop();
            }
        }

        private static void require(boolean valid, String detail) {
            if (!valid) throw new AssertionError(detail);
        }
    }
}

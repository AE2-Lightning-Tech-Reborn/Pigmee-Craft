package com.moakiee.pigmeecraft.debug;

import com.moakiee.ae2lt.item.ClosedLoopPatternItem;
import com.moakiee.pigmeecraft.blockentity.BigPigmeeMentalmathUnitBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeBankBlockEntity;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.menu.BigMentalmathMenu;
import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import java.nio.file.Files;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent;

@EventBusSubscriber(modid="pigmeecraft", value=Dist.CLIENT)
public final class BigMentalmathClientProbe {
    private static final BlockPos CPU = new BlockPos(0, 101, 0);
    private static final BlockPos BANK = CPU.east();
    private static int ticks, phase;
    private static boolean opening;
    private static volatile Throwable failure;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("pigmee.biClientProbe")) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.getToasts().clear();
        if (!opening && mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen) {
            opening = true;
            mc.options.renderDistance().set(4);
            PigmeeClientTestWorld.open(mc, "PigmeeBiReview");
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || ++ticks % 20 != 0) return;
        try {
            if (failure != null || ticks > 600) throw new AssertionError("phase " + phase, failure);
            switch (phase) {
                case 0 -> {
                    mc.getWindow().setWindowed(1000, 800);
                    mc.options.guiScale().set(3);
                    mc.resizeDisplay();
                    mc.getSingleplayerServer().execute(() -> {
                        try {
                            var level = mc.getSingleplayerServer().overworld();
                            var player = level.getServer().getPlayerList().getPlayers().get(0);
                            for (int x = -3; x <= 3; x++) for (int z = -4; z <= 3; z++)
                                level.setBlockAndUpdate(new BlockPos(x, 100, z), Blocks.STONE.defaultBlockState());
                            player.setGameMode(GameType.SURVIVAL);
                            player.getInventory().clearContent();
                            player.teleportTo(level, .5, 101, -2.5, Set.of(), 0, 18);
                            level.setBlockAndUpdate(CPU, Blocks.AIR.defaultBlockState());
                            level.setBlockAndUpdate(BANK, Blocks.AIR.defaultBlockState());
                            level.setBlockAndUpdate(CPU, Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get().defaultBlockState());
                            level.setBlockAndUpdate(BANK, PigmeeBlocks.PIGMEE_BANK.get().defaultBlockState());
                            var cpu = (BigPigmeeMentalmathUnitBlockEntity) level.getBlockEntity(CPU);
                            var outputs = new net.minecraft.world.item.Item[] {Items.PAPER, Items.GOLD_INGOT, Items.HONEY_BOTTLE};
                            for (int i = 0; i < 39; i++) cpu.getClosedLoopPatternRepository()
                                    .add(BigMentalmathGameTests.loop(level, outputs[i % outputs.length]));
                            cpu.closedLoopPatternsChanged();
                            ((PigmeeBankBlockEntity) level.getBlockEntity(BANK)).insertMentalmath(Long.MAX_VALUE, false);
                        } catch (Throwable ex) { failure = ex; }
                    });
                }
                case 1 -> {
                    if (mc.level.getBlockEntity(CPU) == null) return;
                    open(mc, CPU);
                }
                case 2 -> {
                    var menu = (BigMentalmathMenu) mc.player.containerMenu;
                    if (menu.pages() != 2) throw new AssertionError("pattern sync");
                    mc.gameMode.handleInventoryButtonClick(menu.containerId, 1);
                }
                case 3 -> {
                    var menu = (BigMentalmathMenu) mc.player.containerMenu;
                    if (menu.page() != 1 || !menu.getSlot(3).getItem().isEmpty()) throw new AssertionError("page sync");
                    Screenshot.grab(mc.gameDirectory, "bi-patterns.png", mc.getMainRenderTarget(), ignored -> {});
                    mc.gameMode.handleInventoryMouseClick(menu.containerId, 0, 0, ClickType.PICKUP, mc.player);
                }
                case 4 -> {
                    if (!(mc.player.getInventory().getItem(8).getItem() instanceof ClosedLoopPatternItem))
                        throw new AssertionError("pattern withdrawal");
                    mc.player.closeContainer();
                }
                case 5 -> open(mc, BANK);
                case 6 -> {
                    var menu = (PigmeeBankMenu) mc.player.containerMenu;
                    if (!menu.getSlot(0).getItem().is(Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get().asItem()))
                        throw new AssertionError("bank reward sync");
                    Screenshot.grab(mc.gameDirectory, "bi-bank.png", mc.getMainRenderTarget(), ignored -> {});
                    mc.gameMode.handleInventoryMouseClick(menu.containerId, 0, 0, ClickType.QUICK_MOVE, mc.player);
                }
                case 7 -> {
                    if (mc.player.getInventory().countItem(Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get().asItem()) != 1)
                        throw new AssertionError("bank withdrawal");
                    mc.player.closeContainer();
                    var slot = mc.player.inventoryMenu.slots.stream()
                            .filter(s -> s.getItem().is(Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get().asItem()))
                            .findFirst().orElseThrow();
                    // Hover over the withdrawn unit without moving the system cursor.
                    mc.setScreen(new InventoryScreen(mc.player) {
                        @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                            super.render(graphics, leftPos + slot.x + 8, topPos + slot.y + 8, partialTick);
                        }
                    });
                }
                case 8 -> {
                    Screenshot.grab(mc.gameDirectory, "bi-tooltip.png", mc.getMainRenderTarget(), ignored -> {});
                    finish(mc, "PASS: pattern pagination and withdrawal, bank reward sync and withdrawal, tooltip rendering");
                }
            }
            phase++;
        } catch (Throwable ex) {
            System.out.println("PIGMEE_BI_CLIENT FAIL phase=" + phase);
            ex.printStackTrace();
            finish(mc, "FAIL: phase=" + phase + "; " + ex);
        }
    }

    private static void finish(Minecraft mc, String result) {
        System.out.println("PIGMEE_BI_CLIENT " + result);
        try {
            Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-bi-client-result.txt"), result);
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot write BI client result", ex);
        } finally {
            mc.stop();
        }
    }

    private static void open(Minecraft mc, BlockPos pos) {
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false));
    }
}

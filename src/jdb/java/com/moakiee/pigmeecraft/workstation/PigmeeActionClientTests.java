package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Opt-in connected-client action and hotbar smoke test in a disposable copied world. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeActionClientTests {
    private static int ticks, phase;
    private static boolean done;
    private static volatile Throwable failure;
    private static volatile UUID id;
    private static volatile UUID cowId;
    private static volatile net.minecraft.nbt.ListTag ownerInventory;
    private static final BlockPos TARGET = new BlockPos(0, 101, 3);
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeActionClientProbe") || done) return;
        var mc = Minecraft.getInstance(); mc.options.pauseOnLostFocus = false;
        if (++ticks > 1800) { finish(new AssertionError("timeout phase " + phase)); return; }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || ticks % 30 != 0) return;
        try {
            if (failure != null) throw new AssertionError(failure);
            switch (phase) {
                case 0 -> {
                    mc.getWindow().setTitle("Pigmee action QA - disposable world");
                    mc.getWindow().setWindowed(1100, 800); mc.options.guiScale().set(2); mc.resizeDisplay();
                    mc.options.gamma().set(1.0); mc.options.renderDistance().set(4);
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); var level = p.serverLevel();
                        var manager = PigmeeWorkstationRuntime.manager(p.server);
                        for (var existing : manager.ids()) manager.deactivate(existing);
                        for (int x = -10; x <= 10; x++) for (int z = -5; z <= 8; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState());
                            for (int y = 100; y <= 104; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                        }
                        level.setDayTime(6000); level.setBlockAndUpdate(TARGET, Blocks.STONE.defaultBlockState());
                        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                        p.teleportTo(level, -1.5, 100, .5, java.util.Set.of(), 0, 0);
                        p.getInventory().clearContent(); p.getInventory().selected = 0;
                        p.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
                        p.getInventory().setItem(2, new ItemStack(Items.STICK, 19));
                        var actor = manager.create(p.getUUID(), level, new Vec3(.5, 100, .5), 0); id = actor.getUUID();
                        actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
                        actor.getInventory().setItem(1, new ItemStack(Items.STONE, 3));
                        PigmeeRemoteControlItem.bind(p, p.getMainHandItem(), actor);
                        p.teleportTo(level, -4.5, 100, .5, java.util.Set.of(), 0, 0);
                        ownerInventory = p.getInventory().save(new net.minecraft.nbt.ListTag());
                    });
                }
                case 1 -> {
                    mc.setWindowActive(true);
                    mc.player.getInventory().selected = 0; mc.gameMode.tick();
                    if (id == null || mc.level.getPlayerByUUID(id) == null
                            || !id.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem()))) return;
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                case 2 -> {
                    if (!(mc.screen instanceof PigmeeControlScreen)) return;
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_2, 0, 0);
                    mc.screen.keyReleased(org.lwjgl.glfw.GLFW.GLFW_KEY_2, 0, 0);
                }
                case 3 -> {
                    require(state().selected() == 1 && state().hotbar().get(1).getCount() == 3, "server hotbar selection and inventory synchronized");
                    require(mc.getCameraEntity() == mc.player && mc.gameRenderer.getMainCamera().getEntity() == mc.level.getPlayerByUUID(id), "camera identity isolation");
                    mc.screen.mouseClicked(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                }
                case 4 -> {
                    require(state().hotbar().get(1).getCount() == 2, "native placement consumption returned through action snapshot");
                    require(mc.level.getBlockState(TARGET.north()).is(Blocks.STONE), "native placement tracked to client");
                    try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(mc.gameDirectory.toPath().resolve("pigmee-action-hotbar.png")); }
                    mc.screen.mouseReleased(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        require(p.getInventory().save(new net.minecraft.nbt.ListTag()).equals(ownerInventory), "real player inventory unchanged");
                        PigmeeWorkstationRuntime.manager(p.server).active(id).getInventory().setItem(1, new ItemStack(Items.DIAMOND_PICKAXE));
                    });
                }
                case 5 -> {
                    require(state().hotbar().get(1).is(Items.DIAMOND_PICKAXE), "tool update synchronized to the remote hotbar");
                    mc.screen.mouseClicked(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
                }
                case 6 -> {
                    mc.screen.mouseReleased(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
                    require(mc.level.isEmptyBlock(TARGET) && mc.level.isEmptyBlock(TARGET.north()), "held left mines two consecutive blocks through real packets");
                    require(state().hotbar().get(1).getDamageValue() == 2, "two native tool uses synchronized");
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); var level = p.serverLevel();
                        var actor = PigmeeWorkstationRuntime.manager(p.server).active(id);
                        actor.getInventory().setItem(1, new ItemStack(Items.BUCKET));
                        var cow = net.minecraft.world.entity.EntityType.COW.create(level); cow.setNoAi(true);
                        cow.moveTo(.5, 100, 2.5, 0, 0); level.addFreshEntity(cow); cowId = cow.getUUID();
                    });
                }
                case 7 -> {
                    require(state().hotbar().get(1).is(Items.BUCKET), "bucket synchronized");
                    mc.screen.mouseDragged(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_MIDDLE, 0, 60);
                    mc.screen.mouseClicked(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                }
                case 8 -> {
                    require(state().hotbar().get(1).is(Items.MILK_BUCKET), "native entity interaction result synchronized");
                    try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(mc.gameDirectory.toPath().resolve("pigmee-tools-hotbar.png")); }
                    mc.screen.mouseReleased(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_I, 0, 0); mc.screen.keyReleased(org.lwjgl.glfw.GLFW.GLFW_KEY_I, 0, 0);
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        require(p.getInventory().save(new net.minecraft.nbt.ListTag()).equals(ownerInventory), "owner inventory remains separate after mining and milking");
                        p.serverLevel().getEntity(cowId).discard();
                    });
                }
                case 9 -> {
                    require(menu() != null && menu().visible(), "proxy inventory opens through real action packet");
                    verifyMenuLayout();
                    mc.screen.resize(mc, 320, 240);
                    int diamondSlot = -1;
                    for (int slot = 0; slot < menu().slots().size(); slot++) if (menu().slots().get(slot).inventoryIndex() == 0) diamondSlot = slot;
                    require(diamondSlot >= 0 && menu().slots().get(diamondSlot).stack().is(Items.DIAMOND), "inventory mirror uses proxy slots");
                    clickMenuSlot(diamondSlot, 0);
                }
                case 10 -> {
                    require(menu().carried().is(Items.DIAMOND) && menu().carried().getCount() == 7, "native cursor pickup synchronized");
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE, 0, 0);
                }
                case 11 -> {
                    require(mc.screen instanceof PigmeeControlScreen && menu() == null && state().hotbar().get(0).getCount() == 7, "Esc closes inventory and returns cursor to proxy while retaining control");
                    mc.screen.resize(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); var level = p.serverLevel();
                        level.setBlockAndUpdate(TARGET, Blocks.CHEST.defaultBlockState());
                        ((net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(TARGET)).setItem(0, new ItemStack(Items.REDSTONE, 13));
                    });
                }
                case 12 -> {
                    mc.screen.mouseDragged(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_MIDDLE, 0, -60);
                    mc.screen.mouseClicked(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                }
                case 13 -> {
                    require(menu() != null && menu().slots().get(0).stack().is(Items.REDSTONE), "native remote chest opens with server slots");
                    clickMenuSlot(0, 1);
                }
                case 14 -> {
                    require(menu().carried().getCount() == 7 && menu().slots().get(0).stack().getCount() == 6, "native chest half-stack pickup synchronized");
                    try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(mc.gameDirectory.toPath().resolve("pigmee-menu-cursor.png")); }
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE, 0, 0);
                }
                case 15 -> {
                    require(menu() == null && state().hotbar().stream().filter(i -> i.is(Items.REDSTONE)).mapToInt(ItemStack::getCount).sum() == 7, "chest cursor returned to proxy hotbar");
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        require(p.getInventory().save(new net.minecraft.nbt.ListTag()).equals(ownerInventory), "menu interactions preserve owner inventory");
                        require(PigmeeWorkstationRuntime.manager(p.server).active(id).containerMenu == PigmeeWorkstationRuntime.manager(p.server).active(id).inventoryMenu, "native menu closed");
                        PigmeeWorkstationRuntime.manager(p.server).active(id).setItemInHand(InteractionHand.OFF_HAND, Items.SHIELD.getDefaultInstance());
                    });
                }
                case 16 -> {
                    require(state().inventory().get(40).is(Items.SHIELD), "offhand shield synchronized");
                    mc.screen.mouseDragged(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_MIDDLE, 0, -240);
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_R, 0, 0);
                }
                case 17 -> {
                    require(mc.level.getPlayerByUUID(id).isUsingItem(), "native offhand shield is held");
                    mc.screen.mouseClicked(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
                    mc.screen.mouseReleased(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
                }
                case 18 -> {
                    require(mc.level.getPlayerByUUID(id).isUsingItem(), "left click and release keep the held shield");
                    mc.screen.mouseReleased(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
                    mc.screen.keyReleased(org.lwjgl.glfw.GLFW.GLFW_KEY_R, 0, 0);
                }
                case 19 -> {
                    require(!mc.level.getPlayerByUUID(id).isUsingItem(), "same-client-tick mining and item releases both reach the server");
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); var level = p.serverLevel();
                        var actor = PigmeeWorkstationRuntime.manager(p.server).active(id);
                        if (level.getBlockEntity(TARGET) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) chest.clearContent();
                        level.setBlockAndUpdate(TARGET, Blocks.AIR.defaultBlockState());
                        for (var cow : level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class, actor.getBoundingBox().inflate(4))) cow.discard();
                        var cow = net.minecraft.world.entity.EntityType.COW.create(level); cow.setNoAi(true); cow.setNoGravity(true);
                        cow.moveTo(actor.getX(), actor.getY(), actor.getZ() + 2, 0, 0); level.addFreshEntity(cow);
                        actor.getInventory().setItem(7, Items.BOW.getDefaultInstance());
                        actor.getInventory().setItem(8, Items.ARROW.getDefaultInstance());
                    });
                }
                case 20 -> {
                    if (!state().hotbar().get(7).is(Items.BOW)) return;
                    var yaw = PigmeeControlScreen.class.getDeclaredField("yaw"); yaw.setAccessible(true);
                    var pitch = PigmeeControlScreen.class.getDeclaredField("pitch"); pitch.setAccessible(true);
                    mc.screen.mouseDragged(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_MIDDLE,
                            -yaw.getFloat(mc.screen) * 4, (15 - pitch.getFloat(mc.screen)) * 4);
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_8, 0, 0);
                    mc.screen.keyReleased(org.lwjgl.glfw.GLFW.GLFW_KEY_8, 0, 0);
                }
                case 21 -> {
                    if (state().selected() != 7 || !(mc.crosshairPickEntity instanceof net.minecraft.world.entity.animal.Cow)) return;
                    mc.screen.mouseClicked(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                }
                case 22 -> {
                    require(mc.level.getPlayerByUUID(id).isUsingItem() && state().hotbar().get(8).getCount() == 1,
                            "native entity-target bow draw keeps the arrow until release");
                    mc.screen.mouseReleased(100, 100, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                }
                case 23 -> {
                    require(!mc.level.getPlayerByUUID(id).isUsingItem() && state().hotbar().get(8).isEmpty()
                            && state().hotbar().get(7).getDamageValue() == 1, "native bow release spends one actor arrow and one durability");
                    server(() -> {
                        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        require(p.getInventory().save(new net.minecraft.nbt.ListTag()).equals(ownerInventory), "bow draw and release preserve owner inventory");
                    });
                    mc.screen.onClose();
                }
                case 24 -> {
                    require(mc.screen == null, "control screen exits");
                    finish(null); return;
                }
            }
            phase++;
        } catch (Throwable problem) { finish(problem); }
    }
    private static PigmeeControlStatePacket state() throws Exception {
        var field = PigmeeControlScreen.class.getDeclaredField("state"); field.setAccessible(true);
        return (PigmeeControlStatePacket) field.get(Minecraft.getInstance().screen);
    }
    private static PigmeeMenuStatePacket menu() throws Exception {
        var field = PigmeeControlScreen.class.getDeclaredField("menu"); field.setAccessible(true);
        return (PigmeeMenuStatePacket) field.get(Minecraft.getInstance().screen);
    }
    private static void clickMenuSlot(int slot, int button) throws Exception {
        var screen = Minecraft.getInstance().screen;
        int columns = net.minecraft.util.Mth.clamp((screen.width - 24) / 22, 1, 9);
        int rows = net.minecraft.util.Mth.clamp((screen.height - 140) / 22, 1, 8), size = columns * rows;
        var pageField = PigmeeControlScreen.class.getDeclaredField("menuPage"); pageField.setAccessible(true);
        int targetPage = slot / size;
        while (pageField.getInt(screen) != targetPage) screen.mouseScrolled(0, 0, 0, pageField.getInt(screen) < targetPage ? -1 : 1);
        int offset = slot % size;
        screen.mouseClicked((screen.width - columns * 22) / 2 + offset % columns * 22 + 8, 96 + offset / columns * 22 + 8, button);
    }
    private static void verifyMenuLayout() throws Exception {
        var mc = Minecraft.getInstance(); var screen = mc.screen;
        var slotAt = PigmeeControlScreen.class.getDeclaredMethod("menuSlot", double.class, double.class); slotAt.setAccessible(true);
        var pageField = PigmeeControlScreen.class.getDeclaredField("menuPage"); pageField.setAccessible(true);
        for (int[] size : new int[][] {{320, 240}, {480, 270}, {550, 400}, {1280, 720}}) {
            screen.resize(mc, size[0], size[1]); pageField.setInt(screen, 0);
            int columns = net.minecraft.util.Mth.clamp((screen.width - 24) / 22, 1, 9);
            int rows = net.minecraft.util.Mth.clamp((screen.height - 140) / 22, 1, 8), perPage = columns * rows;
            for (int i = 0; i < menu().slots().size(); i++) {
                pageField.setInt(screen, i / perPage); int offset = i % perPage;
                int x = (screen.width - columns * 22) / 2 + offset % columns * 22 + 8, y = 96 + offset / columns * 22 + 8;
                require((int) slotAt.invoke(screen, (double) x, (double) y) == i && x < screen.width && y < screen.height, "every native slot remains reachable after resize and pagination");
            }
            require((int) slotAt.invoke(screen, -1.0, -1.0) == -1, "outside coordinates never target a native slot");
            pageField.setInt(screen, 0); screen.mouseScrolled(0, 0, 0, 100);
            require(pageField.getInt(screen) == 0, "scrolling before first page is bounded");
            for (int i = 0; i < 10; i++) screen.mouseScrolled(0, 0, 0, -100);
            require(pageField.getInt(screen) == (menu().slots().size() - 1) / perPage, "scrolling after last page is bounded");
        }
        screen.resize(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()); pageField.setInt(screen, 0);
    }
    private static void server(Runnable action) { Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { action.run(); } catch (Throwable t) { failure = t; } }); }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static void finish(Throwable problem) {
        done = true; String result = problem == null ? "PIGMEE_ACTION_CLIENT_PASS: real packets, camera/body isolation, placement/mining/milking, proxy inventory/chest/cursor sync, independent shield/mining releases, entity-target bow draw and one-arrow release, Esc closes only menu, unchanged owner inventory and screen exit"
                : "PIGMEE_ACTION_CLIENT_FAIL phase=" + phase + " focus=" + Minecraft.getInstance().isWindowActive()
                        + " screen=" + Minecraft.getInstance().screen + ": " + problem;
        System.out.println(result); if (problem != null) problem.printStackTrace();
        try { java.nio.file.Files.writeString(Minecraft.getInstance().gameDirectory.toPath().resolve("pigmee-action-result.txt"), result); } catch (Exception ignored) {}
        Minecraft.getInstance().stop();
    }
}

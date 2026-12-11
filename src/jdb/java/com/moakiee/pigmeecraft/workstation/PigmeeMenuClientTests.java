package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

/** Consecutive native mouse events; no artificial spacing between pickup and place. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeMenuClientTests {
    private static int ticks, phase;
    private static boolean done;
    private static UUID id;
    private static UUID leaseToken;
    private static ListTag ownerInventory;
    private static ItemStack firstCreativeStack, secondCreativeStack;
    private static UUID catalogGeneration;
    private static double flightStart, flightApex;
    private static CompletableFuture<Void> pending;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeMenuClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        try {
            if (++ticks > 4000) throw new AssertionError("menu client timeout phase=" + phase);
            if (ticks % 100 == 0) System.out.println("PIGMEE_MENU_CLIENT_PROGRESS phase=" + phase
                    + " active=" + mc.isWindowActive() + " screen=" + mc.screen);
            if (pending != null) { if (!pending.isDone()) return; pending.join(); pending = null; }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || ticks % 20 != 0) return;
            switch (phase) {
                case 0 -> {
                    mc.options.pauseOnLostFocus = false; mc.getWindow().setWindowed(1100, 800); mc.options.guiScale().set(2); mc.resizeDisplay();
                    server(() -> {
                        var player = owner(); var level = player.serverLevel(); var manager = PigmeeWorkstationRuntime.manager(player.server);
                        for (UUID old : manager.ids()) manager.deactivate(old);
                        for (int x = -6; x <= 12; x++) for (int z = -6; z <= 12; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState());
                            for (int y = 100; y <= 104; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                        }
                        player.setGameMode(GameType.SURVIVAL); player.getInventory().clearContent(); player.getInventory().selected = 0;
                        player.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get())); player.getInventory().setItem(2, new ItemStack(Items.STICK, 19));
                        var actor = manager.create(player.getUUID(), level, new Vec3(.5, 100, .5), 0); id = actor.getUUID();
                        actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
                        player.teleportTo(level, .5, 100, -2.5, java.util.Set.of(), 0, 0); PigmeeRemoteControlItem.bind(player, player.getMainHandItem(), actor);
                        ownerInventory = player.getInventory().save(new ListTag());
                    });
                }
                case 1 -> {
                    mc.setWindowActive(true);
                    mc.player.getInventory().selected = 0; mc.gameMode.tick();
                    if (!id.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem()))) return;
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                case 2 -> { if (!(mc.screen instanceof PigmeeControlScreen)) return; mc.screen.keyPressed(GLFW.GLFW_KEY_I, 0, 0); }
                case 3 -> {
                    if (menu() == null) return;
                    leaseToken = menu().token();
                    clickInventory(0); clickInventory(1);
                }
                case 4 -> server(() -> {
                    var actor = actor();
                    require(actor.getInventory().getItem(1).is(Items.DIAMOND) && actor.getInventory().getItem(1).getCount() == 7 && actor.containerMenu.getCarried().isEmpty(), "same-client-tick pickup and placement both execute without losing the second click");
                    require(actor.getInventory().countItem(Items.DIAMOND) == 7 && owner().getInventory().save(new ListTag()).equals(ownerInventory), "rapid transfer keeps seven diamonds and separate owner inventory");
                });
                case 5 -> {
                    for (int i = 0; i < 8; i++) { clickInventory(1); clickInventory(0); clickInventory(0); clickInventory(1); }
                    clickInventory(1);
                    require("queue_full".equals(queue().notice()), "33rd native click is visibly bounded");
                }
                case 6 -> {
                    if (!queueIdle()) return;
                    server(() -> require(actor().getInventory().getItem(1).getCount() == 7 && actor().containerMenu.getCarried().isEmpty()
                            && actor().getInventory().countItem(Items.DIAMOND) == 7, "32-click FIFO finishes; overflow pickup never executes"));
                }
                case 7 -> { mc.getWindow().setWindowed(640, 480); mc.options.guiScale().set(2); mc.resizeDisplay(); }
                case 8 -> {
                    require(mc.screen.width <= 330 && mc.screen.height <= 250, "small scaled window exercises inventory pagination");
                    clickInventory(1); clickInventory(2);
                }
                case 9 -> {
                    if (!queueIdle()) return;
                    server(() -> require(actor().getInventory().getItem(2).getCount() == 7 && actor().containerMenu.getCarried().isEmpty(), "paged hotbar transfer executes in small window"));
                }
                case 10 -> {
                    clickInventory(2); invoke("tickMenuQueue");
                    mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0); mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
                }
                case 11 -> {
                    if (menu() != null) return;
                    require(mc.screen instanceof PigmeeControlScreen, "Esc closes native menu and keeps control screen");
                    server(() -> require(PigmeeWorkstationRuntime.manager(owner().server).controls().isCurrent(owner(), leaseToken)
                            && actor().containerMenu.getCarried().isEmpty() && actor().getInventory().countItem(Items.DIAMOND) == 7
                            && owner().getInventory().save(new ListTag()).equals(ownerInventory), "sent pickup followed by double Esc settles cursor once under same lease"));
                }
                case 12 -> { mc.screen.keyPressed(GLFW.GLFW_KEY_I, 0, 0); }
                case 13 -> {
                    if (menu() == null) return;
                    require(menu().token().equals(leaseToken), "new menu retains lease");
                    clickInventory(0); clickInventory(1); mc.screen.onClose();
                }
                case 14 -> {
                    require(mc.screen == null, "control screen closes"); server(() -> {
                        require(PigmeeWorkstationRuntime.manager(owner().server).controls().count() == 0 && actor().getInventory().countItem(Items.DIAMOND) == 7, "exit preserves rapid transfer and ends lease");
                        PigmeeWorkstationRuntime.manager(owner().server).deactivate(id);
                    });
                }
                case 15 -> server(() -> {
                    var player = owner(); var manager = PigmeeWorkstationRuntime.manager(player.server);
                    var creative = manager.activate(manager.prepare(player.getUUID(), player.serverLevel(), new Vec3(.5, 100, .5), 0, PigmeeVariant.CREATIVE).id);
                    id = creative.getUUID(); creative.getInventory().setItem(0, new ItemStack(Items.STONE, 3)); creative.getInventory().setItem(40, new ItemStack(Items.DIAMOND, 7));
                    PigmeeRemoteControlItem.bind(player, player.getMainHandItem(), creative); ownerInventory = player.getInventory().save(new ListTag());
                });
                case 16 -> {
                    mc.setWindowActive(true);
                    if (!id.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem())) || mc.level.getPlayerByUUID(id) == null) return;
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                case 17 -> { if (!(mc.screen instanceof PigmeeControlScreen)) return; mc.screen.keyPressed(GLFW.GLFW_KEY_F, 0, 0); mc.screen.keyReleased(GLFW.GLFW_KEY_F, 0, 0); }
                case 18 -> server(() -> require(actor().getMainHandItem().is(Items.DIAMOND) && actor().getMainHandItem().getCount() == 7
                        && actor().getOffhandItem().is(Items.STONE) && actor().getOffhandItem().getCount() == 3, "F swaps only proxy hands through native event"));
                case 19 -> { mc.screen.keyPressed(GLFW.GLFW_KEY_Q, 0, 0); mc.screen.keyReleased(GLFW.GLFW_KEY_Q, 0, 0); }
                case 20 -> server(() -> require(actor().getMainHandItem().getCount() == 6 && droppedDiamonds() == 1, "Q creates one native dropped item and debits proxy hand once"));
                case 21 -> { mc.screen.keyPressed(GLFW.GLFW_KEY_Q, 0, GLFW.GLFW_MOD_SHIFT); mc.screen.keyReleased(GLFW.GLFW_KEY_Q, 0, GLFW.GLFW_MOD_SHIFT); }
                case 22 -> server(() -> require(actor().getMainHandItem().isEmpty() && droppedDiamonds() == 7, "Shift Q drops remaining native stack"));
                case 23 -> {
                    mc.getWindow().setWindowed(1100, 800); mc.options.guiScale().set(2); mc.resizeDisplay();
                    mc.screen.keyPressed(GLFW.GLFW_KEY_C, 0, 0); mc.screen.keyReleased(GLFW.GLFW_KEY_C, 0, 0);
                }
                case 24 -> {
                    if (menu() == null || menu().slots().stream().noneMatch(view -> view.inventoryIndex() == -2)) return;
                    require(menu().slots().size() == 95, "real client receives bounded virtual catalog and proxy inventory");
                    firstCreativeStack = menu().slots().getFirst().stack().copyWithCount(menu().slots().getFirst().stack().getMaxStackSize());
                    require(!firstCreativeStack.isEmpty(), "native catalog first source present");
                    try (var image = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(mc.gameDirectory.toPath().resolve("pigmee-creative-catalog.png")); }
                    clickSlot(0, 0);
                }
                case 25 -> {
                    if (!queueIdle()) return;
                    require(ItemStack.matches(menu().carried(), firstCreativeStack), "left source click creates one authoritative maximum stack"); clickInventory(1);
                }
                case 26 -> {
                    if (!queueIdle()) return;
                    server(() -> require(ItemStack.matches(actor().getInventory().getItem(1), firstCreativeStack) && actor().containerMenu.getCarried().isEmpty(), "catalog stack transfers into proxy inventory with components"));
                }
                case 27 -> { catalogGeneration = menu().menuToken(); mc.screen.keyPressed(GLFW.GLFW_KEY_PAGE_DOWN, 0, 0); }
                case 28 -> {
                    if (menu() == null || menu().menuToken().equals(catalogGeneration)) return;
                    secondCreativeStack = menu().slots().getFirst().stack().copyWithCount(menu().slots().getFirst().stack().getMaxStackSize());
                    require(!secondCreativeStack.isEmpty(), "next native catalog page synchronized"); clickSlot(0, 1);
                }
                case 29 -> {
                    if (!queueIdle()) return;
                    require(ItemStack.matches(menu().carried(), secondCreativeStack.copyWithCount(1)), "right source click creates exactly one item on new page");
                    mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
                }
                case 30 -> {
                    if (menu() != null) return;
                    require(mc.screen instanceof PigmeeControlScreen && !mc.player.isCreative(), "catalog close preserves proxy control and survival body mode");
                    server(() -> {
                        require(actor().getInventory().contains(secondCreativeStack.copyWithCount(1)) && actor().containerMenu.getCarried().isEmpty(), "close returns generated cursor to proxy inventory");
                        require(!owner().isCreative() && owner().getInventory().save(new ListTag()).equals(ownerInventory), "creative source and dropped items do not alter survival owner's inventory");
                    });
                }
                case 31 -> server(() -> flightStart = actor().getY());
                case 32 -> {
                    mc.screen.keyPressed(GLFW.GLFW_KEY_G, 0, 0);
                    mc.screen.keyPressed(GLFW.GLFW_KEY_G, 0, 0);
                    mc.screen.keyReleased(GLFW.GLFW_KEY_G, 0, 0);
                    mc.screen.keyPressed(GLFW.GLFW_KEY_SPACE, 0, 0);
                }
                case 33 -> {
                    var state = PigmeeControlScreen.renderState();
                    require(state != null && (state.render().abilities() & 2) != 0, "client sees creative flight after repeated key press");
                    mc.screen.keyReleased(GLFW.GLFW_KEY_SPACE, 0, 0);
                    mc.screen.keyPressed(GLFW.GLFW_KEY_LEFT_SHIFT, 0, 0);
                    server(() -> {
                        flightApex = actor().getY();
                        require(flightApex > flightStart + 0.8 && actor().getAbilities().flying, "Space lifts only the proxy");
                        require(!owner().mayFly() && !owner().getAbilities().flying, "operator stays in survival without flight");
                    });
                }
                case 34 -> {
                    mc.screen.keyReleased(GLFW.GLFW_KEY_LEFT_SHIFT, 0, 0);
                    server(() -> require(actor().getY() < flightApex - 0.5, "Shift lowers the proxy"));
                }
                case 35 -> {
                    mc.screen.keyPressed(GLFW.GLFW_KEY_G, 0, 0);
                    mc.screen.keyReleased(GLFW.GLFW_KEY_G, 0, 0);
                }
                case 36 -> {
                    var state = PigmeeControlScreen.renderState();
                    require(state != null && (state.render().abilities() & 2) == 0, "client sees flight exit");
                    mc.screen.onClose();
                }
                case 37 -> server(() -> {
                    var manager = PigmeeWorkstationRuntime.manager(owner().server); var inventory = actor().getInventory().save(new ListTag());
                    manager.deactivate(id); var restored = manager.activate(id);
                    require(restored.variant() == PigmeeVariant.CREATIVE && restored.isCreative() && restored.getInventory().save(new ListTag()).equals(inventory)
                            && manager.controls().count() == 0, "stop and restore retain exact creative inventory with no control lease");
                    manager.deactivate(id);
                });
                case 38 -> server(() -> {
                    var player = owner();
                    var manager = PigmeeWorkstationRuntime.manager(player.server);
                    var level = player.serverLevel();
                    for (int x = -2; x <= 2; x++) for (int y = 100; y <= 103; y++) {
                        level.setBlockAndUpdate(new BlockPos(x, y, 2), Blocks.STONE.defaultBlockState());
                    }
                    var hyper = manager.activate(manager.prepare(player.getUUID(), level, new Vec3(.5, 100, .5), 0, PigmeeVariant.HYPERDIMENSIONAL).id);
                    id = hyper.getUUID();
                    PigmeeRemoteControlItem.bind(player, player.getMainHandItem(), hyper);
                });
                case 39 -> {
                    mc.setWindowActive(true);
                    if (!id.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem())) || mc.level.getPlayerByUUID(id) == null) return;
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                case 40 -> {
                    if (!(mc.screen instanceof PigmeeControlScreen)) return;
                    mc.screen.keyPressed(GLFW.GLFW_KEY_G, 0, 0);
                    mc.screen.keyReleased(GLFW.GLFW_KEY_G, 0, 0);
                    mc.screen.keyPressed(GLFW.GLFW_KEY_W, 0, 0);
                }
                case 41 -> {
                    var state = PigmeeControlScreen.renderState();
                    require(state != null && state.noPhysics() && (state.render().abilities() & 2) != 0,
                            "client receives intrinsic phase flight");
                    var view = mc.level.getPlayerByUUID(id);
                    if (view == null || view.getZ() < 3.4) return;
                    mc.screen.keyReleased(GLFW.GLFW_KEY_W, 0, 0);
                    server(() -> {
                        require(actor().getZ() > 3.4 && actor().serverLevel().getBlockState(new BlockPos(0, 100, 2)).is(Blocks.STONE),
                                "native movement passes through the intact wall");
                        require(!owner().mayFly() && owner().getZ() < 0, "the owner stays on the original side");
                    });
                }
                case 42 -> {
                    mc.screen.keyPressed(GLFW.GLFW_KEY_G, 0, 0);
                    mc.screen.keyReleased(GLFW.GLFW_KEY_G, 0, 0);
                }
                case 43 -> {
                    var state = PigmeeControlScreen.renderState();
                    require(state != null && !state.noPhysics() && (state.render().abilities() & 2) == 0, "client sees phase exit");
                    mc.screen.onClose();
                    server(() -> PigmeeWorkstationRuntime.manager(owner().server).deactivate(id));
                }
                case 44 -> {
                    if (!net.neoforged.fml.ModList.get().isLoaded("curios")) { finish(null); return; }
                    server(() -> {
                        var player = owner(); var manager = PigmeeWorkstationRuntime.manager(player.server);
                        var survival = manager.create(player.getUUID(), player.serverLevel(), new Vec3(.5, 100, .5), 0);
                        id = survival.getUUID();
                        survival.getInventory().setItem(0, com.moakiee.pigmeecraft.registry.PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get().getDefaultInstance());
                        PigmeeRemoteControlItem.bind(player, player.getMainHandItem(), survival);
                        ownerInventory = player.getInventory().save(new ListTag());
                    });
                }
                case 45 -> {
                    mc.setWindowActive(true);
                    if (!id.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem())) || mc.level.getPlayerByUUID(id) == null) return;
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                case 46 -> {
                    if (!(mc.screen instanceof PigmeeControlScreen)) return;
                    mc.screen.keyPressed(GLFW.GLFW_KEY_O, 0, 0);
                    mc.screen.keyReleased(GLFW.GLFW_KEY_O, 0, 0);
                }
                case 47 -> {
                    if (menu() == null) return;
                    require(menu().slots().size() >= 47 && menu().slots().get(46).stack().isEmpty(), "client receives native Curios head slot");
                    clickInventory(0);
                    clickSlot(46, 0);
                }
                case 48 -> {
                    if (!queueIdle()) return;
                    var item = com.moakiee.pigmeecraft.registry.PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get();
                    require(menu().carried().isEmpty() && menu().slots().get(46).stack().is(item), "native slots reflect the completed equip clicks");
                    var body = mc.level.getPlayerByUUID(id);
                    require(body != null && com.moakiee.pigmeecraft.item.PigmeeEquipment.isWearingFlyingPigmee(body), "Curios tracks equipped contents for the real client");
                    try (var image = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                        image.writeToFile(mc.gameDirectory.toPath().resolve("pigmee-curios-menu.png"));
                    }
                    mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
                }
                case 49 -> {
                    if (menu() != null) return;
                    mc.screen.keyPressed(GLFW.GLFW_KEY_G, 0, 0);
                    mc.screen.keyReleased(GLFW.GLFW_KEY_G, 0, 0);
                }
                case 50 -> {
                    var state = PigmeeControlScreen.renderState();
                    require(state != null && (state.render().abilities() & 2) != 0 && !state.noPhysics(), "client sees equipped survival flight");
                    mc.screen.onClose();
                    server(() -> {
                        var manager = PigmeeWorkstationRuntime.manager(owner().server);
                        manager.deactivate(id);
                        var restored = manager.activate(id);
                        require(com.moakiee.pigmeecraft.item.PigmeeEquipment.isWearingFlyingPigmee(restored)
                                && owner().getInventory().save(new ListTag()).equals(ownerInventory), "restored body retains curio and operator inventory is unchanged");
                        manager.deactivate(id);
                    });
                }
                case 51 -> { finish(null); return; }
            }
            phase++;
        } catch (Throwable failure) { finish(failure); }
    }
    private static net.minecraft.server.level.ServerPlayer owner() { var mc = Minecraft.getInstance(); return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); }
    private static PigmeeServerPlayer actor() { return PigmeeWorkstationRuntime.manager(owner().server).active(id); }
    private static PigmeeMenuStatePacket menu() throws Exception { if (!(Minecraft.getInstance().screen instanceof PigmeeControlScreen screen)) return null; var field = PigmeeControlScreen.class.getDeclaredField("menu"); field.setAccessible(true); return (PigmeeMenuStatePacket) field.get(screen); }
    private static PigmeeMenuQueue queue() throws Exception { var field = PigmeeControlScreen.class.getDeclaredField("menuQueue"); field.setAccessible(true); return (PigmeeMenuQueue) field.get(Minecraft.getInstance().screen); }
    private static boolean queueIdle() throws Exception {
        var queue = queue(); var pending = PigmeeMenuQueue.class.getDeclaredField("pending"); var waiting = PigmeeMenuQueue.class.getDeclaredField("queue"); pending.setAccessible(true); waiting.setAccessible(true);
        return pending.get(queue) == null && ((java.util.Collection<?>) waiting.get(queue)).isEmpty();
    }
    private static void invoke(String name) throws Exception { var method = PigmeeControlScreen.class.getDeclaredMethod(name); method.setAccessible(true); method.invoke(Minecraft.getInstance().screen); }
    private static void clickInventory(int index) throws Exception {
        var snapshot = menu(); int slot = -1;
        for (int i = 0; i < snapshot.slots().size(); i++) if (snapshot.slots().get(i).inventoryIndex() == index) slot = i;
        require(slot >= 0, "native proxy slot present"); clickSlot(slot, 0);
    }
    private static void clickSlot(int slot, int button) throws Exception {
        var screen = Minecraft.getInstance().screen;
        int columns = Math.clamp((screen.width - 24) / 22, 1, 9), rows = Math.clamp((screen.height - 140) / 22, 1, 8);
        var page = PigmeeControlScreen.class.getDeclaredField("menuPage"); page.setAccessible(true); page.setInt(screen, slot / (columns * rows)); slot %= columns * rows;
        screen.mouseClicked((screen.width - columns * 22) / 2 + slot % columns * 22 + 8, 96 + slot / columns * 22 + 8, button);
    }
    private static int droppedDiamonds() { return owner().serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
            new net.minecraft.world.phys.AABB(new BlockPos(0, 100, 0)).inflate(12)).stream().filter(e -> e.getItem().is(Items.DIAMOND)).mapToInt(e -> e.getItem().getCount()).sum(); }
    private static void server(Runnable work) { pending = new CompletableFuture<>(); var result = pending; Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { work.run(); result.complete(null); } catch (Throwable failure) { result.completeExceptionally(failure); } }); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void finish(Throwable failure) {
        done = true; var mc = Minecraft.getInstance();
        String result = failure == null ? "PIGMEE_MENU_CLIENT_PASS: paging, cursor settlement, native swap and drops, creative catalog and flight, hyperdimensional traversal, exact actor inventory restore, survival owner isolation"
                + (phase == 51 ? ", Curios menu, tracked equipment, equipped flight and restore" : "") : "PIGMEE_MENU_CLIENT_FAIL phase=" + phase + ": " + failure;
        System.out.println(result); if (failure != null) failure.printStackTrace();
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-menu-client-result.txt"), result); } catch (Exception ignored) { }
        mc.stop();
    }
}

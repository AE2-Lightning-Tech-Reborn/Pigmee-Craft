package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.client.workstation.PigmeeRemoteChunkAccess;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

/** Native view changes, resource reload, range boundary and screen/input teardown. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeViewLifecycleClientTests {
    private static final Vec3 SITE = new Vec3(160.5, 100, .5);
    private static final BlockPos MARKER = new BlockPos(163, 100, 3);
    private static int ticks, phase;
    private static boolean done;
    private static UUID actorId, token;
    private static ListTag bodyInventory;
    private static CompletableFuture<Void> pending;
    private static PigmeeControlScreen replaced;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeViewLifecycleProbe") || done) return;
        var mc = Minecraft.getInstance();
        try {
            if (++ticks > 6000) throw new AssertionError("view lifecycle timeout phase=" + phase);
            if (pending != null) { if (!pending.isDone()) return; pending.join(); pending = null; }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || ticks % 20 != 0) return;
            if (ticks % 100 == 0) System.out.println("PIGMEE_VIEW_LIFECYCLE_PROGRESS phase=" + phase + " chunks=" + cache().pigmeecraft$remoteChunks().count());
            switch (phase) {
                case 0 -> {
                    mc.options.pauseOnLostFocus = false; mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                    mc.getWindow().setWindowed(1100, 800); mc.options.guiScale().set(2); mc.resizeDisplay();
                    server(() -> {
                        var player = owner(); var level = player.serverLevel(); var manager = PigmeeWorkstationRuntime.manager(player.server);
                        for (UUID id : manager.ids()) manager.deactivate(id);
                        for (int start : new int[] {-870, -8, 150}) for (int x = start; x < start + 28; x++) for (int z = -8; z <= 8; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.BLUE_CONCRETE.defaultBlockState());
                            for (int y = 100; y <= 104; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                        }
                        level.setBlockAndUpdate(MARKER, Blocks.EMERALD_BLOCK.defaultBlockState());
                        level.setBlockAndUpdate(MARKER.above(), Blocks.SEA_LANTERN.defaultBlockState());
                        player.setGameMode(GameType.SURVIVAL); player.getInventory().clearContent(); player.getInventory().selected = 0;
                        player.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
                        player.getInventory().setItem(2, new ItemStack(Items.STICK, 19));
                        var actor = manager.create(player.getUUID(), level, SITE, -90); actorId = actor.getUUID();
                        actor.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 7));
                        actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                        actor.getInventory().setItem(40, new ItemStack(Items.SHIELD));
                        player.teleportTo(level, SITE.x - 2, 100, .5, java.util.Set.of(), 0, 0);
                        PigmeeRemoteControlItem.bind(player, player.getMainHandItem(), actor);
                        player.teleportTo(level, .5, 100, .5, java.util.Set.of(), 0, 0);
                        bodyInventory = player.getInventory().save(new ListTag());
                    });
                }
                case 1 -> { mc.player.getInventory().selected = 0; mc.gameMode.tick(); if (!actorId.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem()))) return; useRemote(); }
                case 2 -> {
                    if (!(mc.screen instanceof PigmeeControlScreen) || !rendered()) return;
                    token = state().token(); require(cache().pigmeecraft$nativeChunk(10, 0) == null, "site initially outside native body view");
                    distance(12);
                }
                case 3 -> {
                    current(); if (cache().pigmeecraft$nativeChunk(10, 0) == null) return;
                    require(cache().pigmeecraft$remoteChunks().get(10, 0) == cache().pigmeecraft$nativeChunk(10, 0), "expanded native view shares remote object");
                    pending = mc.reloadResourcePacks();
                }
                case 4 -> {
                    current(); if (!rendered()) return;
                    require(mc.level.getBrightness(LightLayer.BLOCK, MARKER.above()) == 15, "resource reload preserves remote block light");
                    distance(2);
                }
                case 5 -> {
                    current(); if (cache().pigmeecraft$nativeChunk(10, 0) != null || !rendered()) return;
                    require(mc.level.getBrightness(LightLayer.BLOCK, MARKER.above()) == 15, "native view shrink preserves remote light");
                    mc.levelRenderer.allChanged(); mc.options.guiScale().set(4); mc.resizeDisplay();
                }
                case 6 -> {
                    current(); if (!rendered()) return;
                    require(mc.options.getCameraType() == CameraType.FIRST_PERSON && mc.getCameraEntity() == mc.player, "renderer and screen rebuild keep independent camera routing");
                    server(() -> {
                        var player = owner(); var actor = actor();
                        player.teleportTo(player.serverLevel(), actor.getX() - 1024, actor.getY(), actor.getZ(), java.util.Set.of(), 0, 0);
                        require(player.distanceToSqr(actor) == 1024 * 1024 && PigmeeRemoteView.allowed(player, actor), "exact remote distance boundary is inclusive");
                    });
                }
                case 7 -> {
                    current(); server(() -> {
                        var player = owner(); var actor = actor();
                        require(PigmeeWorkstationRuntime.manager(player.server).controls().isCurrent(player, token), "exact boundary retains lease");
                        player.teleportTo(player.serverLevel(), actor.getX() - 1024.01, actor.getY(), actor.getZ(), java.util.Set.of(), 0, 0);
                    });
                }
                case 8 -> {
                    cleared(); server(() -> {
                        require(PigmeeWorkstationRuntime.manager(owner().server).controls().count() == 0 && !actor().hasControlInput(), "outside boundary clears server lease and movement");
                        owner().teleportTo(owner().serverLevel(), .5, 100, .5, java.util.Set.of(), 0, 0);
                    });
                }
                case 9 -> useRemote();
                case 10 -> { if (!(mc.screen instanceof PigmeeControlScreen) || !rendered()) return; token = state().token(); mc.screen.keyPressed(GLFW.GLFW_KEY_I, 0, 0); }
                case 11 -> { if (menu() == null) return; clickInventory(9); }
                case 12 -> {
                    if (menu() == null || menu().carried().getCount() != 7) return;
                    mc.setWindowActive(false);
                }
                case 13 -> {
                    mc.setWindowActive(true); cleared();
                    server(() -> { require(actor().inventoryMenu.getCarried().isEmpty() && actor().getInventory().countItem(Items.DIAMOND) == 7, "focus loss returns seven cursor diamonds once"); isolated(); });
                }
                case 14 -> useRemote();
                case 15 -> {
                    if (!(mc.screen instanceof PigmeeControlScreen) || !rendered()) return;
                    token = state().token(); mc.screen.keyPressed(GLFW.GLFW_KEY_R, 0, 0); mc.screen.keyPressed(GLFW.GLFW_KEY_W, 0, 0);
                }
                case 16 -> {
                    current(); server(() -> { require(actor().isUsingItem() && actor().hasControlInput(), "native use and movement precede replacement teardown"); });
                }
                case 17 -> {
                    replaced = (PigmeeControlScreen) mc.screen;
                    mc.setScreen(new Screen(Component.literal("Lifecycle replacement")) { @Override public boolean isPauseScreen() { return false; } });
                    mc.setScreen(null);
                }
                case 18 -> {
                    cleared(); require(((java.util.Set<?>) field(replaced, "held")).isEmpty() && !(boolean) field(replaced, "miningHeld"), "replaced screen clears held keys and mining");
                    server(() -> { require(!actor().isUsingItem() && !actor().hasControlInput() && PigmeeWorkstationRuntime.manager(owner().server).controls().count() == 0, "replacement cancels native use and movement"); isolated(); });
                }
                case 19 -> { server(() -> PigmeeWorkstationRuntime.manager(owner().server).deactivate(actorId)); }
                case 20 -> { finish(null); return; }
            }
            phase++;
        } catch (Throwable failure) { finish(failure); }
    }
    private static void distance(int value) { var mc = Minecraft.getInstance(); mc.options.renderDistance().set(value); mc.options.broadcastOptions(); }
    private static void useRemote() {
        var mc = Minecraft.getInstance();
        GLFW.glfwFocusWindow(mc.getWindow().getWindow());
        mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
    }
    private static boolean rendered() { var mc = Minecraft.getInstance(); var actor = mc.level.getPlayerByUUID(actorId); return actor != null && mc.gameRenderer.getMainCamera().getEntity() == actor && mc.level.getBlockState(MARKER).is(Blocks.EMERALD_BLOCK) && mc.levelRenderer.countRenderedSections() > 0; }
    private static void current() throws Exception {
        var mc = Minecraft.getInstance(); require(mc.screen instanceof PigmeeControlScreen && state().token().equals(token), "view changes retain lease generation"); require(cache().pigmeecraft$remoteChunks().count() <= 25, "remote cache stays bounded");
        var view = ((com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer();
        require(view != null && view.getUUID().equals(actorId) && view.getMainHandItem().is(Items.DIAMOND_SWORD) && view.getOffhandItem().is(Items.SHIELD)
                && view.getInventory().items.stream().filter(stack -> stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum() == 7
                && com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderScope.current() == null, "resource, distance and GUI rebuild preserve isolated actor hand state");
    }
    private static void cleared() {
        var mc = Minecraft.getInstance(); require(mc.screen == null && cache().pigmeecraft$remoteChunks().count() == 0 && mc.getCameraEntity() == mc.player && mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT, "teardown clears remote state and restores prior third-person camera");
        require(((com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer() == null
                && com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderScope.current() == null, "focus, range and screen teardown clear actor hand state");
    }
    private static void isolated() { require(owner().getInventory().save(new ListTag()).equals(bodyInventory) && actor().getInventory().countItem(Items.DIAMOND) == 7, "body and actor inventories stay independent"); }
    private static net.minecraft.server.level.ServerPlayer owner() { var mc = Minecraft.getInstance(); return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); }
    private static PigmeeServerPlayer actor() { return PigmeeWorkstationRuntime.manager(owner().server).active(actorId); }
    private static PigmeeRemoteChunkAccess cache() { return (PigmeeRemoteChunkAccess) Minecraft.getInstance().level.getChunkSource(); }
    private static Object field(Object instance, String name) throws Exception { var f = PigmeeControlScreen.class.getDeclaredField(name); f.setAccessible(true); return f.get(instance); }
    private static PigmeeControlStatePacket state() throws Exception { return (PigmeeControlStatePacket) field(Minecraft.getInstance().screen, "state"); }
    private static PigmeeMenuStatePacket menu() throws Exception { return Minecraft.getInstance().screen instanceof PigmeeControlScreen screen ? (PigmeeMenuStatePacket) field(screen, "menu") : null; }
    private static void clickInventory(int inventory) throws Exception {
        var snapshot = menu(); int slot = -1;
        for (int i = 0; i < snapshot.slots().size(); i++) if (snapshot.slots().get(i).inventoryIndex() == inventory) slot = i;
        require(slot >= 0, "inventory slot present"); var screen = Minecraft.getInstance().screen;
        int columns = Math.clamp((screen.width - 24) / 22, 1, 9), rows = Math.clamp((screen.height - 140) / 22, 1, 8);
        var page = PigmeeControlScreen.class.getDeclaredField("menuPage"); page.setAccessible(true); page.setInt(screen, slot / (columns * rows));
        slot %= columns * rows; screen.mouseClicked((screen.width - columns * 22) / 2 + slot % columns * 22 + 8, 96 + slot / columns * 22 + 8, 0);
    }
    private static void server(Runnable work) { pending = new CompletableFuture<>(); var result = pending; Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { work.run(); result.complete(null); } catch (Throwable failure) { result.completeExceptionally(failure); } }); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void finish(Throwable failure) {
        done = true; var mc = Minecraft.getInstance(); mc.setWindowActive(true);
        String result = failure == null ? "PIGMEE_VIEW_LIFECYCLE_PASS: native view expansion/shrink, resource and renderer reload, GUI rebuild, inclusive 1024 boundary, cursor settlement on focus loss, native input cleanup on screen replacement, separate inventories" : "PIGMEE_VIEW_LIFECYCLE_FAIL phase=" + phase + ": " + failure;
        System.out.println(result); if (failure != null) failure.printStackTrace();
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-view-lifecycle-result.txt"), result); } catch (Exception ignored) { }
        mc.stop();
    }
}

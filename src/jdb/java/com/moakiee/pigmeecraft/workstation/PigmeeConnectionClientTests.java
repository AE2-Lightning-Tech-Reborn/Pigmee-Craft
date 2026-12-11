package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.client.workstation.PigmeeRemoteChunkAccess;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** No UI automation: drives this real client's native screen and packet APIs inside the game. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeConnectionClientTests {
    private static int ticks, phase;
    private static boolean done, challengeDone, reopened, largeState, largeMenu;
    private static boolean largeReopenRequested, largeReopenOpened, largeReopenVerified, largeMaxVerified;
    private static boolean pressureSent, pressureNoopQueued;
    private static boolean openedFromNether;
    private static int pressureNoopSequence;
    private static UUID largeOldToken;
    private static UUID initialToken, shutdownToken;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        String role = System.getProperty("pigmeecraft.pigmeeConnectionRole", "");
        if (role.isEmpty() || done) return;
        var mc = Minecraft.getInstance(); var root = Path.of(System.getProperty("pigmeecraft.pigmeeConnectionDirectory"));
        try {
            if (++ticks > 9000) throw new AssertionError("client timeout role=" + role + " phase=" + phase);
            if (Files.exists(root.resolve("server-fail"))) throw new AssertionError(Files.readString(root.resolve("server-fail")));
            if (mc.player == null || mc.level == null || mc.getConnection() == null) {
                if (role.equals("reconnect") && phase == 4 && ready(root, "server-pass")) { finish(role, null); return; }
                if (phase >= 3 && mc.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen) throw new AssertionError("native socket disconnected before probe completion: " + mc.screen);
                return;
            }
            if (role.equals("reconnect") && phase == 4 && ready(root, "server-pass")) {
                PacketDistributor.sendToServer(new PigmeeControlReadyPacket(shutdownToken));
                PacketDistributor.sendToServer(new PigmeeControlInputPacket(shutdownToken, 300000 + ticks, 0, 0, 0, false));
                PacketDistributor.sendToServer(new PigmeeControlActionPacket(shutdownToken, 300000 + ticks, PigmeeNativeActions.CLOSE_MENU, 0, 0, 0));
                PacketDistributor.sendToServer(new PigmeeMenuClickPacket(shutdownToken, UUID.randomUUID(), 0, 300000 + ticks, 0, 0, ClickType.PICKUP.ordinal()));
                write(root, "shutdown-packets-sent", "input/action/menu packets while dedicated server halts");
            }
            if (ticks % 100 == 0) System.out.println("PIGMEE_CONNECTION_CLIENT_PROGRESS role=" + role + " phase=" + phase
                    + " active=" + mc.isWindowActive() + " screen=" + mc.screen + " dimension=" + mc.level.dimension().location());
            if (phase == 0) {
                mc.options.pauseOnLostFocus = false; mc.getWindow().setWindowed(1000, 720); mc.options.guiScale().set(2); mc.resizeDisplay();
                mc.getWindow().setTitle("Pigmee connected QA - " + role); phase = 1;
            }
            if (ticks % 10 != 0) return;
            if (role.equals("intruder")) intruder(mc, root);
            else if (role.equals("owner")) owner(mc, root);
            else if (role.equals("reconnect")) reconnect(mc, root);
            else throw new AssertionError("unknown connection role");
        } catch (Throwable failure) { finish(role, failure); }
    }
    private static void intruder(Minecraft mc, Path root) throws Exception {
        switch (phase) {
            case 1 -> {
                if (!ready(root, "intruder-ready") || !ready(root, "owner-bootstrap") || !(mc.player.getMainHandItem().getItem() instanceof PigmeeRemoteControlItem)) return;
                var token = UUID.fromString(Files.readString(root.resolve("owner-bootstrap")));
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                PacketDistributor.sendToServer(new PigmeeControlReadyPacket(token));
                PacketDistributor.sendToServer(new PigmeeControlInputPacket(token, 100000, 1, 90, 0, false));
                PacketDistributor.sendToServer(new PigmeeControlActionPacket(token, 100000, PigmeeNativeActions.OPEN_INVENTORY, 0, 0, 0));
                PacketDistributor.sendToServer(new PigmeeControlInputPacket(token, 100001, 0, 0, 0, true));
                write(root, "intruder-attacked", "real copied remote and forged socket packets"); phase++;
            }
            case 2 -> {
                if (!ready(root, "intruder-denied")) return;
                require(!(mc.screen instanceof PigmeeControlScreen), "other owner's copied remote opens no control screen");
                if (!ready(root, "owner-challenge-complete")) return;
                focus(mc);
                mc.player.getInventory().selected = 1; mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); phase++;
            }
            case 3 -> {
                if (!(mc.screen instanceof PigmeeControlScreen)) return;
                write(root, "intruder-own-control", state().token().toString()); phase++;
            }
            case 4 -> {
                if (!ready(root, "intruder-pass")) return;
                finish("intruder", null);
            }
        }
    }
    private static void owner(Minecraft mc, Path root) throws Exception {
        switch (phase) {
            case 1 -> {
                if (!ready(root, "owner-ready")) return;
                write(root, "owner-heartbeat", "ready for second client"); phase++;
            }
            case 2 -> {
                if (!ready(root, "owner-ui-ready")) return;
                focus(mc); mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); phase++;
            }
            case 3 -> {
                if (!challengeDone) {
                    if (!(mc.screen instanceof PigmeeControlScreen) || remoteCount() == 0 || PigmeeControlScreen.renderState() == null) return;
                    initialToken = state().token(); write(root, "owner-bootstrap", initialToken.toString());
                    if (!ready(root, "intruder-denied")) return;
                    var actor = mc.level.getPlayerByUUID(state().actor());
                    if (actor == null || !actor.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION)) return;
                    var view = ((com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer();
                    require(view != null && view.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION) && !mc.player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION), "native effect update reaches remote body over real TCP and preserves owner effect state");
                    require(view.getFoodData().getFoodLevel() == 12 && view.getFoodData().getSaturationLevel() == 3.75F && view.getFoodData().getExhaustionLevel() == 1.5F
                            && view.experienceLevel == 8 && view.totalExperience == 100 && view.experienceProgress == .4F && view.getAbsorptionAmount() == 3
                            && view.getAbilities().getFlyingSpeed() == .07F && view.getAbilities().getWalkingSpeed() == .115F && mc.player.experienceLevel == 0,
                            "authoritative remote resource fields decode over TCP without replacing owner XP: food=" + view.getFoodData().getFoodLevel()
                                    + ", render=" + state().render() + ", view absorption=" + view.getAbsorptionAmount() + ", owner XP=" + mc.player.experienceLevel);
                    mc.screen.onClose(); write(root, "owner-challenge-complete", "normal owner exit"); challengeDone = true; return;
                }
                if (!reopened) {
                    if (!ready(root, "owner-ui-continue")) return;
                    focus(mc); mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); reopened = true; return;
                }
                if (!(mc.screen instanceof PigmeeControlScreen) || remoteCount() == 0 || PigmeeControlScreen.renderState() == null) return;
                require(!state().token().equals(initialToken) && mc.getCameraEntity() == mc.player, "native remote use renews token and retains logical body camera");
                if (PigmeeLargeSnapshotTests.enabled() && !largeState) {
                    write(root, "owner-large-request", "load 41 independent large NBT items");
                    if (!ready(root, "server-large-ready") || !PigmeeLargeSnapshotTests.large(state().inventory().getFirst())) return;
                    var view = ((com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer();
                    for (int slot = 0; slot < 41; slot++) { PigmeeLargeSnapshotTests.verify(state().inventory().get(slot), slot); PigmeeLargeSnapshotTests.verify(view.getInventory().getItem(slot), slot); }
                    write(root, "owner-large-state", "41 slots and render snapshot preserve every byte"); largeState = true;
                }
                mc.screen.keyPressed(GLFW.GLFW_KEY_I, 0, 0); mc.screen.keyReleased(GLFW.GLFW_KEY_I, 0, 0); phase++;
            }
            case 4 -> {
                if (largeReopenRequested && !largeReopenOpened) {
                    if (!(mc.screen instanceof PigmeeControlScreen)) { focus(mc); mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); return; }
                    if (PigmeeControlScreen.renderState() == null) return;
                    require(!state().token().equals(largeOldToken), "large fragmented opening starts a fresh lease");
                    var view = ((com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$prepareRenderPlayer();
                    for (int slot = 0; slot < 41; slot++) { PigmeeLargeSnapshotTests.verify(state().inventory().get(slot), slot, slot == 40 ? 1 : 0); PigmeeLargeSnapshotTests.verify(view.getInventory().getItem(slot), slot, slot == 40 ? 1 : 0); }
                    mc.screen.keyPressed(GLFW.GLFW_KEY_I, 0, 0); mc.screen.keyReleased(GLFW.GLFW_KEY_I, 0, 0); largeReopenOpened = true;
                }
                if (menu() == null) return;
                if (PigmeeLargeSnapshotTests.enabled()) {
                    if (!largeMenu) {
                        if (!menu().visible() || menu().slots().stream().noneMatch(slot -> PigmeeLargeSnapshotTests.large(slot.stack()))) return;
                        boolean[] found = new boolean[41];
                        for (var slot : menu().slots()) if (slot.inventoryIndex() >= 0) { PigmeeLargeSnapshotTests.verify(slot.stack(), slot.inventoryIndex()); found[slot.inventoryIndex()] = true; }
                        for (int slot = 0; slot < 41; slot++) require(found[slot], "all inventory indices in native inventory menu slot=" + slot);
                        write(root, "owner-large-menu", "41 native slot views preserve every byte"); largeMenu = true;
                    }
                    if (!largeReopenRequested) {
                        var offhand = menu().slots().stream().filter(slot -> slot.inventoryIndex() == 40).findFirst();
                        if (!ready(root, "server-large-mutated") || !PigmeeLargeSnapshotTests.revision(state().inventory().get(40), 1)
                                || offhand.isEmpty() || !PigmeeLargeSnapshotTests.revision(offhand.get().stack(), 1)) return;
                        PigmeeLargeSnapshotTests.verify(state().inventory().get(40), 40, 1); PigmeeLargeSnapshotTests.verify(offhand.get().stack(), 40, 1);
                        var view = ((com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$prepareRenderPlayer();
                        PigmeeLargeSnapshotTests.verify(view.getInventory().getItem(40), 40, 1);
                        write(root, "owner-large-mutated", "single-byte component change reaches state, render inventory and menu");
                        largeOldToken = state().token(); largeReopenRequested = true; mc.screen.onClose(); return;
                    }
                    if (!largeReopenVerified) {
                        for (var slot : menu().slots()) if (slot.inventoryIndex() >= 0) PigmeeLargeSnapshotTests.verify(slot.stack(), slot.inventoryIndex(), slot.inventoryIndex() == 40 ? 1 : 0);
                        write(root, "owner-large-reopened", "new large opening and native menu both complete"); largeReopenVerified = true;
                    }
                    if (!largeMaxVerified) {
                        if (!ready(root, "server-large-max") || menu().slots().size() != 128 || !menu().title().getString().equals("Pigmee TCP maximum menu")) return;
                        for (int slot = 0; slot < 128; slot++) { require(menu().slots().get(slot).inventoryIndex() == -1, "native container index stays distinct from player inventory"); PigmeeLargeSnapshotTests.verify(menu().slots().get(slot).stack(), slot); }
                        PigmeeLargeSnapshotTests.verify(menu().carried(), 128);
                        write(root, "owner-large-max", "128 native slots and cursor preserve every byte over TCP"); largeMaxVerified = true;
                    }
                    if (Boolean.getBoolean("pigmeecraft.pigmeeMenuPressure") && !ready(root, "large-snapshots-pass")) {
                        if (!ready(root, "server-menu-pressure-ready")) return;
                        if (!pressureSent) {
                            var snapshot = menu();
                            for (int request = 0; request < 12; request++) PacketDistributor.sendToServer(new PigmeeMenuClickPacket(
                                    snapshot.token(), snapshot.menuToken(), snapshot.revision(), 2000 + request, -998, 0, ClickType.PICKUP.ordinal()));
                            write(root, "owner-menu-pressure-sent", "12 invalid requests in one client tick"); pressureSent = true; return;
                        }
                        if (!ready(root, "menu-pressure-pass")) {
                            if (menu().replySequence() != 2011) return;
                            require(menu().replyStatus() == PigmeeMenuStatePacket.REJECTED || menu().replyStatus() == PigmeeMenuStatePacket.BUSY, "last rejection is authoritatively acknowledged");
                            write(root, "owner-menu-pressure-confirmed", "matching last reply"); return;
                        }
                        if (!pressureNoopQueued) {
                            var counter = PigmeeControlScreen.class.getDeclaredField("actionSequence"); counter.setAccessible(true); pressureNoopSequence = counter.getInt(mc.screen);
                            require(pressureNoopSequence < 2000, "legitimate queued sequence remains independent of rejected forged requests");
                            var click = PigmeeControlScreen.class.getDeclaredMethod("menuClick", int.class, int.class, ClickType.class); click.setAccessible(true);
                            click.invoke(mc.screen, 0, 0, ClickType.QUICK_MOVE); pressureNoopQueued = true; return;
                        }
                        if (menu().replySequence() != pressureNoopSequence || menu().replyStatus() != PigmeeMenuStatePacket.ACCEPTED) return;
                        var queueField = PigmeeControlScreen.class.getDeclaredField("menuQueue"); queueField.setAccessible(true);
                        var pendingField = PigmeeMenuQueue.class.getDeclaredField("pending"); pendingField.setAccessible(true);
                        require(pendingField.get(queueField.get(mc.screen)) == null, "compact accepted reply settles actual client queue");
                        for (int slot = 0; slot < 128; slot++) PigmeeLargeSnapshotTests.verify(menu().slots().get(slot).stack(), slot);
                        PigmeeLargeSnapshotTests.verify(menu().carried(), 128);
                        write(root, "owner-menu-noop-confirmed", "legitimate no-op accepted after rejection burst; all native slot and cursor bytes unchanged");
                    }
                    if (!ready(root, "large-snapshots-pass") || !state().inventory().getFirst().is(net.minecraft.world.item.Items.DIAMOND)
                            || menu().slots().stream().noneMatch(slot -> slot.inventoryIndex() == 0 && slot.stack().is(net.minecraft.world.item.Items.DIAMOND))) return;
                }
                clickDiamond(); phase++;
            }
            case 5 -> {
                if (menu() == null || menu().carried().getCount() != 7) return;
                write(root, "owner-menu", state().token() + "\n" + menu().menuToken() + "\n" + menu().revision());
                write(root, "owner-dimension-request", "native dimension transfer with cursor"); phase++;
            }
            case 6 -> {
                if (!mc.level.dimension().equals(Level.NETHER)) return;
                if (!openedFromNether) {
                    require(!(mc.screen instanceof PigmeeControlScreen) && remoteCount() == 0 && mc.getCameraEntity() == mc.player,
                            "native world transfer closes remote UI and replaces remote cache");
                    if (mc.screen != null) return;
                    focus(mc);
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    openedFromNether = true;
                    return;
                }
                var view = PigmeeControlScreen.dimensionLevel();
                var marker = PigmeeConnectionServerTests.CROSS_DIMENSION_MARKER;
                var block = net.minecraft.world.level.block.Blocks.LAPIS_BLOCK;
                if (view == null || !view.getBlockState(marker).is(block)) return;
                require(view.dimension() == Level.OVERWORLD && !mc.level.getBlockState(marker).is(block)
                        && mc.getCameraEntity() == mc.player && remoteCount() == 0,
                        "TCP terrain goes to the detached Overworld only");
                write(root, "owner-nether-observed", state().token().toString()); phase++;
            }
            case 7 -> {
                if (!ready(root, "owner-end-arrived") || mc.level.dimension() != Level.END || mc.screen != null) return;
                require(PigmeeControlScreen.dimensionLevel() == null, "native world change closes the detached renderer");
                focus(mc);
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); phase++;
            }
            case 8 -> {
                if (!hasDetachedTerrain()) return;
                mc.screen.keyPressed(GLFW.GLFW_KEY_I, 0, 0); mc.screen.keyReleased(GLFW.GLFW_KEY_I, 0, 0); phase++;
            }
            case 9 -> {
                if (menu() == null) return;
                clickDiamond(); phase++;
            }
            case 10 -> {
                if (menu() == null || menu().carried().getCount() != 7) return;
                write(root, "owner-disconnect-menu", state().token() + "\n" + menu().menuToken() + "\n" + menu().revision());
                write(root, "owner-disconnecting", "socket close while cursor active"); phase++;
            }
            case 11 -> {
                if (!ready(root, "owner-disconnect-approved")) return;
                // Closing the network socket exercises actual server logout rather than a fixture event.
                mc.getConnection().getConnection().disconnect(net.minecraft.network.chat.Component.literal("Pigmee QA socket disconnect"));
                finish("owner", null);
            }
        }
    }
    private static void reconnect(Minecraft mc, Path root) throws Exception {
        switch (phase) {
            case 1 -> {
                if (!ready(root, "reconnect-login")) return;
                var old = Files.readAllLines(root.resolve("owner-disconnect-menu")); var token = UUID.fromString(old.get(0));
                PacketDistributor.sendToServer(new PigmeeControlInputPacket(token, 200000, 1, 90, 0, false));
                PacketDistributor.sendToServer(new PigmeeMenuClickPacket(token, UUID.fromString(old.get(1)), Integer.parseInt(old.get(2)), 200000, 36, 0, ClickType.PICKUP.ordinal()));
                PacketDistributor.sendToServer(new PigmeeControlInputPacket(token, 200001, 0, 0, 0, true));
                write(root, "reconnect-stale-sent", "old packet epochs sent on new TCP connection"); phase++;
            }
            case 2 -> {
                if (!ready(root, "reconnect-stale-denied")) return;
                require(mc.screen == null && mc.level.dimension() == Level.END && remoteCount() == 0
                        && PigmeeControlScreen.dimensionLevel() == null, "new login starts with the End body view");
                focus(mc); mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); phase++;
            }
            case 3 -> {
                if (!hasDetachedTerrain()) return;
                require(state().hotbar().get(0).getCount() == 7, "reconnected remote inventory contains exactly seven diamonds");
                shutdownToken = state().token(); write(root, "reconnect-finish", shutdownToken.toString()); phase++;
            }
            case 4 -> { }
        }
    }
    private static boolean hasDetachedTerrain() {
        var view = PigmeeControlScreen.dimensionLevel();
        return view != null && view.dimension() == Level.OVERWORLD && view.getBlockState(PigmeeConnectionServerTests.CROSS_DIMENSION_MARKER)
                .is(net.minecraft.world.level.block.Blocks.LAPIS_BLOCK);
    }
    private static void focus(Minecraft mc) { GLFW.glfwFocusWindow(mc.getWindow().getWindow()); }
    private static PigmeeControlStatePacket state() throws Exception {
        var field = PigmeeControlScreen.class.getDeclaredField("state"); field.setAccessible(true); return (PigmeeControlStatePacket) field.get(Minecraft.getInstance().screen);
    }
    private static PigmeeMenuStatePacket menu() throws Exception {
        if (!(Minecraft.getInstance().screen instanceof PigmeeControlScreen)) return null;
        var field = PigmeeControlScreen.class.getDeclaredField("menu"); field.setAccessible(true); return (PigmeeMenuStatePacket) field.get(Minecraft.getInstance().screen);
    }
    private static void clickDiamond() throws Exception {
        var snapshot = menu(); int slot = -1;
        for (int i = 0; i < snapshot.slots().size(); i++) if (snapshot.slots().get(i).inventoryIndex() == 0) slot = i;
        require(slot >= 0, "proxy hotbar slot mirrored"); var mc = Minecraft.getInstance(); var screen = mc.screen;
        int columns = Math.clamp((screen.width - 24) / 22, 1, 9), rows = Math.clamp((screen.height - 140) / 22, 1, 8);
        var page = PigmeeControlScreen.class.getDeclaredField("menuPage"); page.setAccessible(true); page.setInt(screen, slot / (columns * rows));
        slot %= columns * rows; screen.mouseClicked((screen.width - columns * 22) / 2 + slot % columns * 22 + 8, 96 + slot / columns * 22 + 8, 0);
    }
    private static int remoteCount() { return ((PigmeeRemoteChunkAccess) Minecraft.getInstance().level.getChunkSource()).pigmeecraft$remoteChunks().count(); }
    private static boolean ready(Path root, String name) { return Files.isRegularFile(root.resolve(name)); }
    private static void write(Path root, String name, String value) throws Exception { Files.writeString(root.resolve(name), value); }
    private static void require(boolean condition, String reason) { if (!condition) throw new AssertionError(reason); }
    private static void finish(String role, Throwable failure) {
        done = true; var mc = Minecraft.getInstance();
        String message = failure == null ? "PIGMEE_CONNECTION_CLIENT_" + role.toUpperCase(java.util.Locale.ROOT) + "_PASS: actual socket client and native menus/dimension packets"
                : "PIGMEE_CONNECTION_CLIENT_FAIL role=" + role + " phase=" + phase + ": " + failure;
        System.out.println(message); if (failure != null) failure.printStackTrace();
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-connection-" + role + "-result.txt"), message); } catch (Exception ignored) { }
        mc.stop();
    }
}

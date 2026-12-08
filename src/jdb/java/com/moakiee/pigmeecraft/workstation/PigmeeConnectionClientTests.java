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
    private static boolean done, challengeDone, reopened;
    private static UUID initialToken, shutdownToken;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        String role = System.getProperty("pigmeecraft.pigmeeConnectionRole", "");
        if (role.isEmpty() || done) return;
        var mc = Minecraft.getInstance(); var root = Path.of(System.getProperty("pigmeecraft.pigmeeConnectionDirectory"));
        try {
            if (++ticks > 9000) throw new AssertionError("client timeout role=" + role + " phase=" + phase);
            if (Files.exists(root.resolve("server-fail"))) throw new AssertionError(Files.readString(root.resolve("server-fail")));
            if (mc.player == null || mc.level == null || mc.getConnection() == null) {
                if (role.equals("reconnect") && phase == 4 && ready(root, "server-pass")) finish(role, null);
                return;
            }
            if (role.equals("reconnect") && phase == 4 && ready(root, "server-pass")) {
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
                    if (!(mc.screen instanceof PigmeeControlScreen) || remoteCount() == 0) return;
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
                if (!(mc.screen instanceof PigmeeControlScreen) || remoteCount() == 0) return;
                require(!state().token().equals(initialToken) && mc.getCameraEntity() == mc.player, "native remote use renews token and retains logical body camera");
                mc.screen.keyPressed(GLFW.GLFW_KEY_I, 0, 0); mc.screen.keyReleased(GLFW.GLFW_KEY_I, 0, 0); phase++;
            }
            case 4 -> {
                if (menu() == null) return;
                clickDiamond(); phase++;
            }
            case 5 -> {
                if (menu() == null || menu().carried().getCount() != 7) return;
                write(root, "owner-menu", state().token() + "\n" + menu().menuToken() + "\n" + menu().revision());
                write(root, "owner-dimension-request", "native dimension transfer with cursor"); phase++;
            }
            case 6 -> {
                if (!mc.level.dimension().equals(Level.NETHER)) return;
                require(!(mc.screen instanceof PigmeeControlScreen) && remoteCount() == 0 && mc.getCameraEntity() == mc.player,
                        "native world transfer closes remote UI and replaces remote cache: screen=" + mc.screen + ", cache=" + remoteCount());
                if (mc.screen != null) return;
                write(root, "owner-nether-observed", "new client level received"); phase++;
            }
            case 7 -> {
                if (!ready(root, "owner-returned") || !mc.level.dimension().equals(Level.OVERWORLD) || mc.screen != null) return;
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); phase++;
            }
            case 8 -> {
                if (!(mc.screen instanceof PigmeeControlScreen) || remoteCount() == 0) return;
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
                require(mc.screen == null && remoteCount() == 0, "new login starts with body view and no remote window");
                focus(mc); mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); phase++;
            }
            case 3 -> {
                if (!(mc.screen instanceof PigmeeControlScreen) || remoteCount() == 0) return;
                require(state().hotbar().get(0).getCount() == 7, "reconnected remote inventory contains exactly seven diamonds");
                shutdownToken = state().token(); write(root, "reconnect-finish", shutdownToken.toString()); phase++;
            }
            case 4 -> { }
        }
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

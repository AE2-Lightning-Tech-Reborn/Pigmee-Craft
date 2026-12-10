package com.moakiee.pigmeecraft.client.workstation;

import com.moakiee.pigmeecraft.workstation.PigmeeControlActionPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeControlInputPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeControlStatePacket;
import com.moakiee.pigmeecraft.workstation.PigmeeDimensionFramePacket;
import com.moakiee.pigmeecraft.workstation.PigmeeDimensionViewPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeMenuStatePacket;
import com.moakiee.pigmeecraft.workstation.PigmeeMenuQueue;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** First-person movement bridge. Never replaces Minecraft.player or the server camera. */
public final class PigmeeControlScreen extends Screen {
    private PigmeeControlStatePacket state;
    private final Set<Integer> held = new HashSet<>();
    private int sequence, actionSequence;
    private float yaw, pitch;
    private boolean closed;
    private boolean ready;
    private boolean miningHeld;
    private boolean curiosKeyHeld;
    private PigmeeMenuStatePacket menu;
    private final PigmeeMenuQueue menuQueue = new PigmeeMenuQueue();
    private int menuPage;
    private double menuMouseX, menuMouseY;
    private int waitingTicks;
    private PigmeeDimensionClientView dimension;
    private net.minecraft.client.CameraType previousCameraType;
    private PigmeeControlScreen(PigmeeControlStatePacket state) { super(Component.translatable("screen.pigmeecraft.pigmee_control")); this.state = state; yaw = state.yaw(); pitch = state.pitch(); }
    public static void receive(PigmeeControlStatePacket packet) {
        PigmeeSnapshotReceiver.clear(com.moakiee.pigmeecraft.workstation.PigmeeSnapshotPacket.STATE);
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof PigmeeControlScreen screen && screen.state.token().equals(packet.token())) {
            if (!packet.active()) screen.onClose(); else screen.state = packet.inventory().isEmpty() ? packet.withInventory(screen.state.inventory()) : packet;
        } else if (packet.active() && packet.opening() && mc.level != null && mc.player != null) {
            mc.setScreen(new PigmeeControlScreen(packet));
        } else if (packet.active()) {
            PacketDistributor.sendToServer(new PigmeeControlInputPacket(packet.token(), 0, 0, 0, 0, true));
        }
    }
    public static net.minecraft.world.entity.Entity renderView(net.minecraft.world.entity.Entity original) {
        var mc = Minecraft.getInstance();
        if (original == mc.player && mc.screen instanceof PigmeeControlScreen screen && !screen.closed && mc.level != null) {
            var actor = screen.actor();
            if (actor != null) return actor;
        }
        return original;
    }
    private net.minecraft.world.entity.player.Player actor() {
        var level = dimension == null ? minecraft.level : dimension.level();
        return level == null ? null : level.getPlayerByUUID(state.actor());
    }
    public static net.minecraft.client.multiplayer.ClientLevel dimensionLevel() {
        var view = dimensionView();
        return view == null ? null : view.level();
    }
    public static void openDimension(PigmeeDimensionViewPacket packet) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof PigmeeControlScreen screen && !screen.closed && screen.state.token().equals(packet.token())
                && screen.dimension == null && mc.level != null && !mc.level.dimension().location().equals(packet.dimension())) {
            try { screen.dimension = new PigmeeDimensionClientView(mc, packet); }
            catch (RuntimeException failure) { screen.dimensionFailed(failure); }
        }
    }
    public static void receiveDimension(PigmeeDimensionFramePacket packet) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof PigmeeControlScreen screen && !screen.closed && screen.state.token().equals(packet.token())
                && screen.dimension != null && screen.dimension.current()) {
            try { screen.dimension.receive(packet); }
            catch (RuntimeException failure) { screen.dimensionFailed(failure); }
        }
    }
    private void dimensionFailed(RuntimeException failure) {
        com.mojang.logging.LogUtils.getLogger().warn("Pigmee dimension view closed", failure);
        onClose();
    }
    private static PigmeeDimensionClientView dimensionView() {
        return Minecraft.getInstance().screen instanceof PigmeeControlScreen screen && !screen.closed ? screen.dimension : null;
    }
    public static net.minecraft.client.renderer.LevelRenderer viewRenderer(net.minecraft.client.renderer.LevelRenderer original) {
        var view = dimensionView();
        return view == null || !view.current() ? original : view.renderer();
    }
    public static void renderDimension(Runnable render) {
        var view = dimensionView();
        if (view == null || !view.current()) render.run();
        else view.run(render);
    }
    public static PigmeeControlStatePacket renderState() {
        return Minecraft.getInstance().screen instanceof PigmeeControlScreen screen && !screen.closed ? screen.state : null;
    }
    public static net.minecraft.client.player.LocalPlayer renderPlayer(net.minecraft.client.player.LocalPlayer original) {
        var mc = Minecraft.getInstance();
        if (renderState() == null || mc.gameRenderer == null) return original;
        var view = ((PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$prepareRenderPlayer();
        return view == null ? original : view;
    }
    public static void receiveMenu(PigmeeMenuStatePacket packet) {
        PigmeeSnapshotReceiver.clear(com.moakiee.pigmeecraft.workstation.PigmeeSnapshotPacket.MENU);
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof PigmeeControlScreen screen && screen.state.token().equals(packet.token()) && !screen.closed) {
            if (packet.visible()) {
                if (screen.menu == null || !screen.menu.menuToken().equals(packet.menuToken())) screen.menuPage = 0;
                screen.menu = packet; screen.held.clear(); screen.miningHeld = false;
            } else screen.menu = null;
            screen.menuQueue.update(packet);
        }
    }
    public static void receiveMenuReply(com.moakiee.pigmeecraft.workstation.PigmeeMenuReplyPacket packet) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof PigmeeControlScreen screen && !screen.closed && screen.state.token().equals(packet.token())) {
            var updated = packet.apply(screen.menu);
            if (updated != null) { screen.menu = updated; screen.menuQueue.update(updated); }
        }
    }
    @Override protected void init() {
        var actor = actor();
        if (actor != null) { yaw = actor.getYRot(); pitch = actor.getXRot(); ready = true; }
        if (previousCameraType == null) previousCameraType = minecraft.options.getCameraType();
        minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        // Keep Minecraft.cameraEntity == the real player: LocalPlayer.sendPosition and
        // serverAiStep depend on that identity. Only Camera.setup's render subject changes.
        minecraft.player.xxa = 0; minecraft.player.zza = 0; minecraft.player.setJumping(false);
        minecraft.player.input.forwardImpulse = 0; minecraft.player.input.leftImpulse = 0;
        minecraft.player.input.jumping = false; minecraft.player.input.shiftKeyDown = false;
        net.minecraft.client.KeyMapping.releaseAll();
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        if (closed) return;
        if (minecraft.player == null || minecraft.level == null || !minecraft.player.isAlive()
                || !minecraft.isWindowActive()) { onClose(); return; }
        if (dimension != null) {
            if (!dimension.current()) { onClose(); return; }
            try { dimension.tick(state); }
            catch (RuntimeException failure) { dimensionFailed(failure); return; }
        }
        var actor = actor();
        if (actor == null) {
            if (ready || ++waitingTicks > 100) { onClose(); return; }
            PacketDistributor.sendToServer(new PigmeeControlInputPacket(state.token(), sequence++, 0, yaw, pitch, false));
            return;
        }
        if (!ready) { yaw = actor.getYRot(); pitch = actor.getXRot(); ready = true; }
        int flags = menu != null ? 0 : bit(GLFW.GLFW_KEY_W, 1) | bit(GLFW.GLFW_KEY_S, 2) | bit(GLFW.GLFW_KEY_A, 4) | bit(GLFW.GLFW_KEY_D, 8)
                | bit(GLFW.GLFW_KEY_SPACE, 16) | bit(GLFW.GLFW_KEY_LEFT_SHIFT, 32) | bit(GLFW.GLFW_KEY_LEFT_CONTROL, 64);
        yaw += bit(GLFW.GLFW_KEY_RIGHT, 4) - bit(GLFW.GLFW_KEY_LEFT, 4);
        pitch = Mth.clamp(pitch + bit(GLFW.GLFW_KEY_DOWN, 3) - bit(GLFW.GLFW_KEY_UP, 3), -90, 90);
        PacketDistributor.sendToServer(new PigmeeControlInputPacket(state.token(), sequence++, flags, yaw, pitch, false));
        if (miningHeld) action(5, 0);
        tickMenuQueue();
    }
    private int bit(int key, int value) { return held.contains(key) ? value : 0; }
    private void action(int action, int slot) {
        if (closed || !ready) return;
        PacketDistributor.sendToServer(new PigmeeControlActionPacket(
                state.token(), actionSequence++, action, slot, yaw, pitch));
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_O) {
            if (!curiosKeyHeld) action(PigmeeControlActionPacket.OPEN_CURIOS, 0);
            curiosKeyHeld = true;
            return true;
        }
        if (menu != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_I) closeMenu();
            if (key == GLFW.GLFW_KEY_C) action(12, 0);
            if (curiosMenu() || menu.slots().stream().anyMatch(view -> view.inventoryIndex() == -2)) {
                if (key == GLFW.GLFW_KEY_PAGE_UP) action(13, 0);
                if (key == GLFW.GLFW_KEY_PAGE_DOWN) action(14, 0);
            }
            int slot = menuSlot(menuMouseX, menuMouseY);
            if (slot >= 0 && key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) menuClick(slot, key - GLFW.GLFW_KEY_1, net.minecraft.world.inventory.ClickType.SWAP);
            if (slot >= 0 && key == GLFW.GLFW_KEY_Q) menuClick(slot, hasShiftDown() ? 1 : 0, net.minecraft.world.inventory.ClickType.THROW);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        if (!held.add(key)) return true;
        if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) action(0, key - GLFW.GLFW_KEY_1);
        if (key == GLFW.GLFW_KEY_E) action(1, 0);
        if (key == GLFW.GLFW_KEY_R) action(2, 0);
        if (key == GLFW.GLFW_KEY_I) action(7, 0);
        if (key == GLFW.GLFW_KEY_F) action(9, 0);
        if (key == GLFW.GLFW_KEY_G) action(PigmeeControlActionPacket.TOGGLE_FLIGHT, 0);
        if (key == GLFW.GLFW_KEY_Q) action((modifiers & GLFW.GLFW_MOD_SHIFT) != 0 || hasShiftDown() ? 11 : 10, 0);
        if (key == GLFW.GLFW_KEY_C) action(12, 0);
        return true;
    }
    @Override public boolean keyReleased(int key, int scan, int modifiers) {
        held.remove(key);
        if (key == GLFW.GLFW_KEY_O) curiosKeyHeld = false;
        if (key == GLFW.GLFW_KEY_E || key == GLFW.GLFW_KEY_R) action(3, 0);
        return true;
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (menu != null) {
            int slot = menuSlot(x, y);
            if (button == 0 || button == 1) menuClick(slot < 0 ? -999 : slot, button,
                    hasShiftDown() && slot >= 0 ? net.minecraft.world.inventory.ClickType.QUICK_MOVE : net.minecraft.world.inventory.ClickType.PICKUP);
            else if (button == 2 && slot >= 0) menuClick(slot, 2, net.minecraft.world.inventory.ClickType.CLONE);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) { miningHeld = true; action(5, 0); }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) action(1, 0);
        return true;
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (menu != null) return true;
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) action(3, 0);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) { miningHeld = false; action(6, 0); }
        return true;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (menu != null) return true;
        if (button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE) return true;
        yaw += (float) dx * .25F; pitch = Mth.clamp(pitch + (float) dy * .25F, -90, 90); return true;
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, 61, 0xC0000000);
        graphics.drawCenteredString(font, title, width / 2, 7, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("screen.pigmeecraft.pigmee_control_keys"), width / 2, 20, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("screen.pigmeecraft.pigmee_control_health", state.health(), state.food(), minecraft.player == null ? 0 : minecraft.player.getHealth()), width / 2, 33, 0xFFDD88);
        graphics.drawCenteredString(font, Component.translatable("screen.pigmeecraft.pigmee_control_actions"), width / 2, 46, 0xFFFFFF);
        if (menu != null) { renderMenu(graphics, mouseX, mouseY); return; }
        int left = width / 2 - 90, bottom = height - 25;
        graphics.fill(left - 6, bottom - 21, left + 186, height, 0xE0000000);
        String actionKey = switch (state.actionResult()) {
            case "selected", "released", "attacked", "used", "swapped", "dropped" -> "ready";
            default -> state.actionResult();
        };
        graphics.drawCenteredString(font, Component.translatable("screen.pigmeecraft.pigmee_action." + actionKey), width / 2, bottom - 16, 0xFFDD88);
        for (int slot = 0; slot < 9; slot++) {
            int x = left + slot * 20;
            graphics.renderOutline(x - 2, bottom - 2, 20, 20, slot == state.selected() ? 0xFFFFFF55 : 0xFF666666);
            var stack = state.hotbar().get(slot);
            graphics.renderItem(stack, x, bottom);
            graphics.renderItemDecorations(font, stack, x, bottom);
        }
        graphics.drawCenteredString(font, ready ? Component.literal("+") : Component.translatable("screen.pigmeecraft.pigmee_loading"), width / 2, height / 2 - 4, 0xFFFFFF);
    }
    private int menuColumns() { return Mth.clamp((width - 24) / 22, 1, 9); }
    private int menuRows() { return Mth.clamp((height - 140) / 22, 1, 8); }
    private int pageSize() { return menuColumns() * menuRows(); }
    private int menuSlot(double x, double y) {
        if (menu == null) return -1;
        int left = (width - menuColumns() * 22) / 2;
        int column = (int) Math.floor((x - left) / 22), row = (int) Math.floor((y - 96) / 22);
        if (column < 0 || column >= menuColumns() || row < 0 || row >= menuRows()) return -1;
        int slot = menuPage * pageSize() + row * menuColumns() + column;
        return slot < menu.slots().size() ? slot : -1;
    }
    private void menuClick(int slot, int button, net.minecraft.world.inventory.ClickType type) {
        if (!closed) menuQueue.offer(slot, button, type);
    }
    private void closeMenu() {
        if (menuQueue.close()) action(8, 0);
    }
    private void tickMenuQueue() {
        var packet = menuQueue.tick(actionSequence);
        if (packet != null) { actionSequence++; PacketDistributor.sendToServer(packet); }
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (menu != null) menuPage = Mth.clamp(menuPage + (vertical < 0 ? 1 : -1), 0, Math.max(0, (menu.slots().size() - 1) / pageSize()));
        return true;
    }
    private boolean curiosMenu() {
        return menu.title().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents title
                && (title.getKey().equals("screen.pigmeecraft.pigmee_curios_title")
                || title.getKey().equals("screen.pigmeecraft.pigmee_curios_cosmetic_title"));
    }
    private void renderMenu(GuiGraphics graphics, int mouseX, int mouseY) {
        menuMouseX = mouseX; menuMouseY = mouseY;
        int left = (width - menuColumns() * 22) / 2;
        int pages = Math.max(1, (menu.slots().size() + pageSize() - 1) / pageSize());
        menuPage = Mth.clamp(menuPage, 0, pages - 1);
        graphics.fill(left - 8, 65, left + menuColumns() * 22 + 8, 96 + menuRows() * 22 + 28, 0xEE111111);
        graphics.drawCenteredString(font, font.plainSubstrByWidth(menu.title().getString(), Math.max(20, width - 30)), width / 2, 69, 0xFFFFFF);
        boolean creative = menu.slots().stream().anyMatch(view -> view.inventoryIndex() == -2);
        String keys = creative ? "screen.pigmeecraft.pigmee_creative_keys"
                : curiosMenu() ? "screen.pigmeecraft.pigmee_curios_keys" : "screen.pigmeecraft.pigmee_menu_keys";
        graphics.drawCenteredString(font, Component.translatable(keys), width / 2, 82, 0xCCCCCC);
        int hovered = menuSlot(mouseX, mouseY);
        for (int offset = 0; offset < pageSize() && menuPage * pageSize() + offset < menu.slots().size(); offset++) {
            int slot = menuPage * pageSize() + offset;
            int x = left + offset % menuColumns() * 22, y = 96 + offset / menuColumns() * 22;
            var view = menu.slots().get(slot);
            graphics.renderOutline(x, y, 20, 20, slot == hovered ? 0xFFFFFF55 : view.inventoryIndex() == -2 ? 0xFFFFAA66 : view.inventoryIndex() < 0 ? 0xFFAAAAAA : 0xFF6699BB);
            graphics.renderItem(view.stack(), x + 2, y + 2); graphics.renderItemDecorations(font, view.stack(), x + 2, y + 2);
        }
        graphics.drawCenteredString(font, Component.translatable("screen.pigmeecraft.pigmee_menu_page", menuPage + 1, pages), width / 2, 100 + menuRows() * 22, 0xCCCCCC);
        if (menuQueue.notice() != null) graphics.drawCenteredString(font, Component.translatable("screen.pigmeecraft.pigmee_menu_" + menuQueue.notice()), width / 2, 111 + menuRows() * 22, 0xFFDD88);
        if (hovered >= 0) {
            var view = menu.slots().get(hovered);
            if (menuQueue.notice() == null) graphics.drawCenteredString(font, Component.translatable(view.inventoryIndex() == -2 ? "screen.pigmeecraft.pigmee_creative_source" : view.inventoryIndex() < 0 ? "screen.pigmeecraft.pigmee_menu_container_slot" : "screen.pigmeecraft.pigmee_menu_inventory_slot",
                    view.inventoryIndex() < 0 ? hovered + 1 : view.inventoryIndex() + 1), width / 2, 111 + menuRows() * 22, 0x88CCFF);
            if (menu.carried().isEmpty() && !view.stack().isEmpty()) graphics.renderTooltip(font, view.stack(), mouseX, mouseY);
        }
        if (!menu.carried().isEmpty()) {
            graphics.renderItem(menu.carried(), mouseX - 8, mouseY - 8); graphics.renderItemDecorations(font, menu.carried(), mouseX - 8, mouseY - 8);
        }
    }
    @Override public void onClose() { removed(); if (minecraft != null && minecraft.screen == this) minecraft.setScreen(null); }
    @Override public void removed() {
        PigmeeSnapshotReceiver.clear();
        if (closed) return; closed = true; held.clear(); miningHeld = false; menuQueue.clear();
        PigmeeHandRenderScope.clear();
        if (dimension != null) {
            try { dimension.close(); }
            catch (RuntimeException failure) { com.mojang.logging.LogUtils.getLogger().warn("Could not dispose Pigmee dimension view", failure); }
            finally { dimension = null; }
        }
        if (minecraft != null) {
            if (previousCameraType != null) minecraft.options.setCameraType(previousCameraType);
            if (minecraft.level != null && minecraft.player != null) minecraft.gameRenderer.pick(1F);
            if (minecraft.getConnection() != null) PacketDistributor.sendToServer(new PigmeeControlInputPacket(state.token(), sequence, 0, yaw, pitch, true));
            net.minecraft.client.KeyMapping.releaseAll();
        }
    }
}

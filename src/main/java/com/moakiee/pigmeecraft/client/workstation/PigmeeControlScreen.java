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
    private boolean showHelp;
    private PigmeeMenuStatePacket menu;
    private final PigmeeMenuQueue menuQueue = new PigmeeMenuQueue();
    private int menuPage;
    private int layoutRevision;
    private net.minecraft.client.gui.components.EditBox search;
    private net.minecraft.client.gui.components.Button previousPage, nextPage;
    private java.util.concurrent.CompletableFuture<com.google.gson.JsonObject> capture;
    private java.util.concurrent.CompletableFuture<com.google.gson.JsonObject> menuClosed;
    private UUID captureMenu;
    private int captureRevision, captureLayout, captureTicks;
    private double menuMouseX, menuMouseY;
    private int waitingTicks;
    private PigmeeDimensionClientView dimension;
    private net.minecraft.client.CameraType previousCameraType;
    private PigmeeControlScreen(PigmeeControlStatePacket state) { super(Component.translatable("screen.pigmeecraft.pigmee_control")); this.state = state; yaw = state.yaw(); pitch = state.pitch(); }
    public static void receive(PigmeeControlStatePacket packet) {
        PigmeeSnapshotReceiver.clear(com.moakiee.pigmeecraft.workstation.PigmeeSnapshotPacket.STATE);
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof PigmeeControlScreen screen && screen.state.token().equals(packet.token())) {
            if (!packet.active()) {
                screen.onClose();
                if ("actor_dead".equals(packet.actionResult())) {
                    if (mc.player != null) mc.player.displayClientMessage(Component.translatable("message.pigmeecraft.pigmee_control_exited_dead"), true);
                    var data = new com.google.gson.JsonObject();
                    data.addProperty("actor_id", packet.actor().toString());
                    data.addProperty("reason", "actor_dead");
                    PigmeeClientHttpGateway.publishClientEvent("death", packet.actor(), data);
                }
            } else {
                screen.state = packet.inventory().isEmpty() ? packet.withInventory(screen.state.inventory()) : packet;
            }
        } else if (packet.active() && packet.opening() && mc.level != null && mc.player != null) {
            mc.setScreen(new PigmeeControlScreen(packet));
        } else if (packet.active()) {
            PacketDistributor.sendToServer(new PigmeeControlInputPacket(packet.token(), 0, 0, 0, 0, true));
        }
    }
    public static net.minecraft.world.entity.Entity renderView(net.minecraft.world.entity.Entity original) {
        var mc = Minecraft.getInstance();
        if (original == mc.player && mc.screen instanceof PigmeeControlScreen screen && !screen.closed && screen.ready && mc.level != null) {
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
        return Minecraft.getInstance().screen instanceof PigmeeControlScreen screen && !screen.closed && screen.ready ? screen.dimension : null;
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
        return Minecraft.getInstance().screen instanceof PigmeeControlScreen screen && !screen.closed && screen.ready ? screen.state : null;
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
                if (screen.menu == null || !screen.menu.menuToken().equals(packet.menuToken())) { screen.menuPage = 0; screen.layoutRevision++; if (screen.search != null) screen.search.setValue(""); }
                screen.menu = packet; screen.held.clear(); screen.miningHeld = false;
            } else { screen.menu = null; if (screen.menuClosed != null) { var closedMenu = screen.menuClosed; screen.menuClosed = null; closedMenu.complete(uiResult("COMPLETED")); } }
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
        layoutRevision++;
        String filter = search == null ? "" : search.getValue();
        search = addRenderableWidget(new net.minecraft.client.gui.components.EditBox(font, width / 2 - 65, height - 23, 130, 18, Component.translatable("screen.pigmeecraft.pigmee_menu_search")));
        search.setMaxLength(128); search.setValue(filter); search.setHint(Component.translatable("screen.pigmeecraft.pigmee_menu_search"));
        search.setResponder(value -> { menuPage = 0; layoutRevision++; });
        previousPage = addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal("<"), button -> changePage(-1)).bounds(width / 2 - 91, height - 23, 20, 18).build());
        nextPage = addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal(">"), button -> changePage(1)).bounds(width / 2 + 71, height - 23, 20, 18).build());
        widgetsVisible();
        if (ready) {
            if (previousCameraType == null) previousCameraType = minecraft.options.getCameraType();
            minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        } else {
            tryCompleteReady();
        }
        // Keep Minecraft.cameraEntity == the real player: LocalPlayer.sendPosition and
        // serverAiStep depend on that identity. Only Camera.setup's render subject changes.
        minecraft.player.xxa = 0; minecraft.player.zza = 0; minecraft.player.setJumping(false);
        minecraft.player.input.forwardImpulse = 0; minecraft.player.input.leftImpulse = 0;
        minecraft.player.input.jumping = false; minecraft.player.input.shiftKeyDown = false;
        net.minecraft.client.KeyMapping.releaseAll();
    }
    private boolean viewReady(net.minecraft.world.entity.player.Player actor) {
        if (closed || state == null || state.inventory().size() != 41 || actor == null || minecraft == null) return false;
        net.minecraft.client.multiplayer.ClientLevel level;
        int radius;
        if (dimension != null) {
            if (!dimension.current()) return false;
            level = dimension.level();
            radius = 1;
        } else {
            level = minecraft.level;
            if (level == null) return false;
            radius = ((PigmeeRemoteChunkAccess) level.getChunkSource()).pigmeecraft$remoteChunks().activeFor(state.token()) ? 1 : 0;
        }
        var pos = actor.chunkPosition();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (level.getChunkSource().getChunk(pos.x + dx, pos.z + dz, false) == null) return false;
            }
        }
        return true;
    }
    private boolean tryCompleteReady() {
        if (ready) return true;
        var actor = actor();
        if (!viewReady(actor)) return false;
        yaw = actor.getYRot();
        pitch = actor.getXRot();
        ready = true;
        if (previousCameraType == null) previousCameraType = minecraft.options.getCameraType();
        minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        PacketDistributor.sendToServer(new com.moakiee.pigmeecraft.workstation.PigmeeControlReadyPacket(state.token()));
        return true;
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        if (closed) return;
        widgetsVisible();
        if (capture != null && (capture.isDone() || ++captureTicks > 60)) { capture.complete(uiResult("RESPONSE_UNKNOWN")); capture = null; }
        if (minecraft.player == null || minecraft.level == null || !minecraft.player.isAlive()
                || !minecraft.isWindowActive()) { onClose(); return; }
        if (dimension != null) {
            if (!dimension.current()) { onClose(); return; }
            try { dimension.tick(state); }
            catch (RuntimeException failure) { dimensionFailed(failure); return; }
        }
        if (!ready) {
            if (!tryCompleteReady()) {
                if (++waitingTicks > 100) onClose();
                return;
            }
        } else if (actor() == null) {
            onClose();
            return;
        }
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
        var exit = com.moakiee.pigmeecraft.client.PigmeeClientKeybinds.EXIT_WORKSTATION_CONTROL;
        if (!exit.isUnbound() && exit.matches(key, scan)) { onClose(); return true; }
        if (!ready) { if (key == GLFW.GLFW_KEY_ESCAPE) onClose(); return true; }
        if (menu != null && key != GLFW.GLFW_KEY_ESCAPE && search != null && search.isFocused()) return search.keyPressed(key, scan, modifiers);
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
        if (key == GLFW.GLFW_KEY_H) { showHelp = !showHelp; return true; }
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
        if (com.moakiee.pigmeecraft.client.PigmeeClientKeybinds.EXIT_WORKSTATION_CONTROL.matchesMouse(button)) {
            onClose();
            return true;
        }
        if (!ready) return true;
        if (menu != null) {
            widgetsVisible();
            if (search.mouseClicked(x, y, button)) { setFocused(search); return true; }
            search.setFocused(false);
            if (previousPage.mouseClicked(x, y, button) || nextPage.mouseClicked(x, y, button)) return true;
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
        if (!ready || menu != null) return true;
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) action(3, 0);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) { miningHeld = false; action(6, 0); }
        return true;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!ready || menu != null) return true;
        if (button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE) return true;
        yaw += (float) dx * .25F; pitch = Mth.clamp(pitch + (float) dy * .25F, -90, 90); return true;
    }
    private int variantAccent() {
        var variant = PigmeeClientIdentity.variant(state.actor());
        if (variant == null) return 0xFF7DD3FC;
        return switch (variant) {
            case NORMAL -> 0xFFF48FB1;
            case HYPERDIMENSIONAL -> 0xFF5CE1E6;
            case CREATIVE -> 0xFFFFD54F;
        };
    }

    private static void drawGlassPanel(GuiGraphics g, int x1, int y1, int x2, int y2, int bg, int border) {
        g.fill(x1, y1, x2, y2, bg);
        g.fill(x1, y1, x2, y1 + 1, border);
        g.fill(x1, y2 - 1, x2, y2, border);
        g.fill(x1, y1 + 1, x1 + 1, y2 - 1, border);
        g.fill(x2 - 1, y1 + 1, x2, y2 - 1, border);
    }

    private int effectColumns() {
        return Math.max(1, width / 96);
    }

    private int effectMargin() {
        return effectColumns() * 24 + 6;
    }

    private void renderTopPill(GuiGraphics graphics, int accent, boolean bodyDanger) {
        String idText = identity().getString();
        boolean flying = (state.render().abilities() & 2) != 0;
        String modeTag = state.noPhysics() ? Component.translatable("screen.pigmeecraft.pigmee_hud_phase").getString()
                : flying ? Component.translatable("screen.pigmeecraft.pigmee_hud_flying").getString() : "";
        String helpTag = menu == null
                ? Component.translatable(showHelp ? "screen.pigmeecraft.pigmee_hud_help_hide" : "screen.pigmeecraft.pigmee_hud_help_hint").getString()
                : "";
        var actor = actor();
        boolean hasEffects = actor != null && !actor.getActiveEffects().isEmpty();
        int maxPillW = hasEffects && menu == null ? width - 2 * effectMargin() : width - 16;
        int extraW = (modeTag.isEmpty() ? 0 : font.width(modeTag) + 12) + (helpTag.isEmpty() ? 0 : font.width(helpTag) + 12);
        int idMaxW = Math.max(40, maxPillW - 20 - extraW);
        String shownId = font.plainSubstrByWidth(idText, idMaxW);
        int contentW = 8 + font.width(shownId) + extraW + 8;
        int pillW = Math.min(maxPillW, contentW);
        int x1 = (width - pillW) / 2;
        int y1 = 6;
        int y2 = 24;
        drawGlassPanel(graphics, x1, y1, x1 + pillW, y2, 0x9A10141D, 0x9938465E);
        graphics.fill(x1 + 2, y1 + 3, x1 + 4, y2 - 3, accent);
        int cursor = x1 + 8;
        graphics.drawString(font, shownId, cursor, y1 + 5, 0xFFF1F5F9, true);
        cursor += font.width(shownId);
        if (!modeTag.isEmpty()) {
            cursor += 6;
            int tagW = font.width(modeTag) + 6;
            graphics.fill(cursor, y1 + 3, cursor + tagW, y2 - 3, (accent & 0x00FFFFFF) | 0x38000000);
            graphics.drawString(font, modeTag, cursor + 3, y1 + 5, accent, false);
            cursor += tagW;
        }
        if (!helpTag.isEmpty() && cursor + 6 + font.width(helpTag) <= x1 + pillW - 4) {
            int hx = x1 + pillW - 6 - font.width(helpTag);
            graphics.drawString(font, helpTag, hx, y1 + 5, 0xFF94A3B8, false);
        }
        if (bodyDanger && minecraft.player != null) {
            String reason = minecraft.player.isOnFire() ? "fire"
                    : minecraft.player.getHealth() <= 6.0F ? "low" : "hit";
            String warn = Component.translatable("screen.pigmeecraft.body." + reason,
                    health(minecraft.player.getHealth())).getString();
            int warnW = Math.min(maxPillW, font.width(warn) + 20);
            int wx1 = (width - warnW) / 2;
            drawGlassPanel(graphics, wx1, 27, wx1 + warnW, 42, 0xCC5A1218, 0xFFFF6B6B);
            graphics.fill(wx1 + 3, 30, wx1 + 5, 39, 0xFFFF8282);
            drawFittedCenteredString(graphics, warn, width / 2, 31, warnW - 16, 0xFFFFE4E6);
        }
    }

    private void renderHelpCard(GuiGraphics graphics, int accent, boolean bodyDanger) {
        if (!showHelp) return;
        int cardW = Math.min(230, width - effectMargin() - 8);
        var keysLines = font.split(Component.translatable("screen.pigmeecraft.pigmee_control_keys"), cardW - 14);
        var actLines = font.split(Component.translatable("screen.pigmeecraft.pigmee_control_actions"), cardW - 14);
        int totalLines = keysLines.size() + actLines.size();
        int cardH = 22 + totalLines * 10 + 6;
        int x1 = 8, y1 = bodyDanger ? 48 : 30;
        drawGlassPanel(graphics, x1, y1, x1 + cardW, y1 + cardH, 0xB810141D, 0xAA38465E);
        graphics.fill(x1 + 1, y1 + 1, x1 + cardW - 1, y1 + 3, accent);
        graphics.drawString(font, Component.translatable("screen.pigmeecraft.pigmee_hud_help_title"), x1 + 7, y1 + 7, accent, true);
        int y = y1 + 20;
        for (var line : keysLines) { graphics.drawString(font, line, x1 + 7, y, 0xFFE2E8F0, false); y += 10; }
        y += 2;
        for (var line : actLines) { graphics.drawString(font, line, x1 + 7, y, 0xFFCBD5E1, false); y += 10; }
    }

    private void renderCrosshairOrLoading(GuiGraphics graphics, int accent) {
        int cx = width / 2, cy = height / 2;
        if (!ready) {
            String dots = ".".repeat((waitingTicks / 6) % 4);
            String label = Component.translatable("screen.pigmeecraft.pigmee_loading").getString() + dots;
            int boxW = Math.min(width - 20, font.width(label) + 22);
            drawGlassPanel(graphics, cx - boxW / 2, cy - 11, cx + boxW / 2, cy + 11, 0xC810141D, accent);
            graphics.drawCenteredString(font, label, cx, cy - 4, 0xFFF1F5F9);
            return;
        }
        // Minimalist geometric crosshair with subtle shadow for visibility on both bright and dark blocks.
        graphics.fill(cx - 5, cy - 1, cx + 6, cy + 2, 0x55000000);
        graphics.fill(cx - 1, cy - 5, cx + 2, cy + 6, 0x55000000);
        graphics.fill(cx - 4, cy, cx + 5, cy + 1, 0xE6FFFFFF);
        graphics.fill(cx, cy - 4, cx + 1, cy + 5, 0xE6FFFFFF);
    }

    private void renderBottomDock(GuiGraphics graphics, int mouseX, int mouseY, int accent, boolean bodyDanger) {
        int hotbarLeft = width / 2 - 91;
        int hotbarTop = height - 24;
        // Hotbar dock (182x22)
        drawGlassPanel(graphics, hotbarLeft, hotbarTop, hotbarLeft + 182, hotbarTop + 22, 0xA810141D, 0x9938465E);
        for (int slot = 0; slot < 9; slot++) {
            int sx = hotbarLeft + 2 + slot * 20;
            int sy = hotbarTop + 2;
            boolean selected = slot == state.selected();
            graphics.fill(sx, sy, sx + 18, sy + 18, selected ? 0x88283548 : 0x551B2230);
            if (selected) {
                graphics.renderOutline(sx - 1, sy - 1, 20, 20, accent);
                graphics.renderOutline(sx, sy, 18, 18, 0xDDFFFFFF);
            }
            if (slot < state.hotbar().size()) {
                var stack = state.hotbar().get(slot);
                graphics.renderItem(stack, sx + 1, sy + 1);
                graphics.renderItemDecorations(font, stack, sx + 1, sy + 1);
            }
        }
        // Docked offhand slot on the left of the hotbar
        if (state.inventory().size() == 41 && hotbarLeft >= 30) {
            int ox = hotbarLeft - 26;
            drawGlassPanel(graphics, ox, hotbarTop, ox + 22, hotbarTop + 22, 0xA810141D, 0x9938465E);
            graphics.fill(ox + 2, hotbarTop + 2, ox + 20, hotbarTop + 20, 0x551B2230);
            var offhand = state.inventory().get(40);
            graphics.renderItem(offhand, ox + 3, hotbarTop + 3);
            graphics.renderItemDecorations(font, offhand, ox + 3, hotbarTop + 3);
            if (!offhand.isEmpty() && mouseX >= ox && mouseX < ox + 22 && mouseY >= hotbarTop && mouseY < hotbarTop + 22) {
                graphics.renderTooltip(font, offhand, mouseX, mouseY);
            }
        }
        // Slim XP bar directly above hotbar
        int xpY = hotbarTop - 5;
        graphics.fill(hotbarLeft, xpY, hotbarLeft + 182, xpY + 3, 0x99121720);
        int xpFill = Math.round(182 * Mth.clamp(state.render().experienceProgress(), 0, 1));
        if (xpFill > 0) graphics.fill(hotbarLeft, xpY, hotbarLeft + xpFill, xpY + 3, 0xFF5CE63D);
        // Compact Health (+Absorption) & Food bars split left/right around centered XP level
        int barY = hotbarTop - 13;
        int barW = 76;
        var actor = actor();
        float maxHp = actor != null && actor.getMaxHealth() > 0 ? actor.getMaxHealth() : 20.0F;
        float hpRatio = Mth.clamp(state.health() / maxHp, 0, 1);
        drawGlassPanel(graphics, hotbarLeft, barY, hotbarLeft + barW, barY + 6, 0x99121720, 0x8038465E);
        int hpFill = Math.round((barW - 2) * hpRatio);
        if (hpFill > 0) graphics.fill(hotbarLeft + 1, barY + 1, hotbarLeft + 1 + hpFill, barY + 5, 0xFFE54858);
        float absorption = state.render().absorption();
        if (absorption > 0) {
            int absFill = Math.round((barW - 2) * Mth.clamp(absorption / maxHp, 0, 1));
            if (absFill > 0) graphics.fill(hotbarLeft + 1, barY + 1, hotbarLeft + 1 + absFill, barY + 3, 0xFFFACC15);
        }
        int foodX = hotbarLeft + 182 - barW;
        float foodRatio = Mth.clamp(state.food() / 20.0F, 0, 1);
        drawGlassPanel(graphics, foodX, barY, foodX + barW, barY + 6, 0x99121720, 0x8038465E);
        int foodFill = Math.round((barW - 2) * foodRatio);
        if (foodFill > 0) graphics.fill(foodX + 1, barY + 1, foodX + 1 + foodFill, barY + 5, 0xFFE09F3E);

        int xpLevel = state.render().experienceLevel();
        if (xpLevel > 0) {
            graphics.drawCenteredString(font, String.valueOf(xpLevel), width / 2, barY - 2, 0xFF8CFF5E);
        }
        // Crisp tiny readout row directly above bars
        int labelY = barY - 10;
        String hpText = Component.translatable("screen.pigmeecraft.pigmee_hud_hp",
                absorption > 0 ? health(state.health()) + "+" + health(absorption) : health(state.health())).getString();
        graphics.drawString(font, hpText, hotbarLeft, labelY, absorption > 0 ? 0xFFFDE047 : 0xFFFCA5A5, true);
        String foodText = Component.translatable("screen.pigmeecraft.pigmee_hud_food", state.food()).getString();
        graphics.drawString(font, foodText, hotbarLeft + 182 - font.width(foodText), labelY, 0xFFFCD34D, true);
        if (!bodyDanger && minecraft.player != null) {
            String bodyLabel = Component.translatable("screen.pigmeecraft.pigmee_hud_body_short", health(minecraft.player.getHealth())).getString();
            int bx = hotbarLeft + 182 + 6;
            if (bx + font.width(bodyLabel) < width - 4) {
                graphics.drawString(font, bodyLabel, bx, hotbarTop + 7, 0xFF94A3B8, true);
            }
        }
        // Show transient action status pill only when non-ready (no idle clutter)
        String actionKey = switch (state.actionResult()) {
            case "selected", "released", "attacked", "used", "swapped", "dropped" -> "ready";
            default -> state.actionResult();
        };
        if (!"ready".equals(actionKey)) {
            String statusText = Component.translatable("screen.pigmeecraft.pigmee_action." + actionKey).getString();
            int sw = Math.min(width - 20, font.width(statusText) + 14);
            int sy = labelY - 16;
            int tint = switch (actionKey) {
                case "broken", "flight_started", "flight_stopped" -> 0xFF86EFAC;
                case "breaking", "busy", "loading", "menu_opened" -> accent;
                default -> 0xFFFCD581;
            };
            drawGlassPanel(graphics, width / 2 - sw / 2, sy, width / 2 + sw / 2, sy + 13,
                    0xCF10141D, (tint & 0xFFFFFF) | 0x99000000);
            drawFittedCenteredString(graphics, statusText, width / 2, sy + 3, sw - 10, tint);
        }
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        int accent = variantAccent();
        boolean bodyDanger = minecraft.player != null
                && (minecraft.player.hurtTime > 0 || minecraft.player.isOnFire() || minecraft.player.getHealth() <= 6.0F);
        if (menu != null) {
            graphics.fill(0, 0, width, height, 0x48080B12);
            renderTopPill(graphics, accent, bodyDanger);
            renderMenu(graphics, mouseX, mouseY);
            widgetsVisible();
            search.render(graphics, mouseX, mouseY, delta);
            previousPage.render(graphics, mouseX, mouseY, delta);
            nextPage.render(graphics, mouseX, mouseY, delta);
            capture(graphics);
            return;
        }
        renderTopPill(graphics, accent, bodyDanger);
        renderHelpCard(graphics, accent, bodyDanger);
        renderEquipmentAndEffects(graphics, mouseX, mouseY);
        renderBottomDock(graphics, mouseX, mouseY, accent, bodyDanger);
        renderCrosshairOrLoading(graphics, accent);
    }
    private Component identity() {
        var actor = actor(); var variant = PigmeeClientIdentity.variant(state.actor());
        var kind = variant == null ? title : Component.translatable("block." + variant.blockId().getNamespace() + "." + variant.blockId().getPath());
        var name = actor == null ? Component.literal(state.actor().toString().substring(0, 8)) : actor.getCustomName() == null ? actor.getDisplayName() : actor.getCustomName();
        return Component.translatable("screen.pigmeecraft.pigmee_control_identity", name, kind);
    }
    private static String health(float value) { return String.format(java.util.Locale.ROOT, "%.1f", value); }
    private void renderEquipmentAndEffects(GuiGraphics graphics, int mouseX, int mouseY) {
        // Compact 4-slot armor strip tucked cleanly in the bottom-left corner (offhand is docked beside the hotbar).
        if (state.inventory().size() == 41) {
            int baseY = Math.max(30, height - 86);
            for (int i = 0; i < 4; i++) {
                int index = 39 - i;
                int y = baseY + i * 20;
                var stack = state.inventory().get(index);
                boolean empty = stack.isEmpty();
                drawGlassPanel(graphics, 6, y, 24, y + 18, empty ? 0x4410141D : 0x9A10141D, empty ? 0x4438465E : 0xAA5B8FB9);
                if (!empty) {
                    graphics.renderItem(stack, 7, y + 1);
                    graphics.renderItemDecorations(font, stack, 7, y + 1);
                    if (mouseX >= 6 && mouseX < 24 && mouseY >= y && mouseY < y + 18) graphics.renderTooltip(font, stack, mouseX, mouseY);
                }
            }
        }
        var actor = actor(); if (actor == null) return; int offset = 0;
        for (var effect : actor.getActiveEffects().stream().sorted().toList()) {
            var extension = net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions.of(effect);
            if (!effect.showIcon() || !extension.isVisibleInGui(effect)) continue;
            int columns = effectColumns();
            int x = width - 26 - (offset % columns) * 24;
            int y = 6 + (offset / columns) * 24;
            if (y + 22 > height - 60) break; offset++;
            boolean beneficial = effect.getEffect().value().isBeneficial();
            drawGlassPanel(graphics, x, y, x + 22, y + 22, beneficial ? 0x9012241A : 0x902C1418, beneficial ? 0xAA4ADE80 : 0xAAF87171);
            if (!extension.renderGuiIcon(effect, minecraft.gui, graphics, x, y, 0, 1)) graphics.blit(x + 2, y + 2, 0, 18, 18, minecraft.getMobEffectTextures().get(effect.getEffect()));
            if (mouseX >= x && mouseX < x + 22 && mouseY >= y && mouseY < y + 22) graphics.renderTooltip(font, java.util.List.of(effect.getEffect().value().getDisplayName(),
                    net.minecraft.world.effect.MobEffectUtil.formatDuration(effect, 1, actor.level().tickRateManager().tickrate())), java.util.Optional.empty(), mouseX, mouseY);
        }
    }
    private int menuColumns() { return Mth.clamp((width - 24) / 22, 1, 9); }
    private int menuRows() { return Mth.clamp((height - 140) / 22, 1, 8); }
    private int pageSize() { return menuColumns() * menuRows(); }
    private java.util.List<Integer> visibleSlots() {
        if (menu == null) return java.util.List.of();
        String filter = search == null ? "" : search.getValue().toLowerCase(java.util.Locale.ROOT);
        var result = new java.util.ArrayList<Integer>();
        for (int i = 0; i < menu.slots().size(); i++) { var stack = menu.slots().get(i).stack(); if (filter.isEmpty() || !stack.isEmpty() && (stack.getHoverName().getString().toLowerCase(java.util.Locale.ROOT).contains(filter) || net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().contains(filter))) result.add(i); }
        return result;
    }
    private void changePage(int delta) { int next = Mth.clamp(menuPage + delta, 0, Math.max(0, (visibleSlots().size() - 1) / pageSize())); if (next != menuPage) { menuPage = next; layoutRevision++; } }
    private void widgetsVisible() { if (search == null) return; boolean visible = menu != null && !closed; search.visible = visible; previousPage.visible = visible; nextPage.visible = visible; previousPage.active = visible && menuPage > 0; nextPage.active = visible && (menuPage + 1) * pageSize() < visibleSlots().size(); }
    @Override public boolean charTyped(char character, int modifiers) { return menu != null && search != null && search.isFocused() && search.charTyped(character, modifiers); }
    private int menuSlot(double x, double y) {
        if (menu == null) return -1;
        int left = (width - menuColumns() * 22) / 2;
        int column = (int) Math.floor((x - left) / 22), row = (int) Math.floor((y - 96) / 22);
        if (column < 0 || column >= menuColumns() || row < 0 || row >= menuRows()) return -1;
        int offset = menuPage * pageSize() + row * menuColumns() + column;
        var slots = visibleSlots(); return offset < slots.size() ? slots.get(offset) : -1;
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
        if (!ready) return true;
        if (menu != null) changePage(vertical < 0 ? 1 : -1);
        return true;
    }
    private boolean curiosMenu() {
        return menu.title().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents title
                && (title.getKey().equals("screen.pigmeecraft.pigmee_curios_title")
                || title.getKey().equals("screen.pigmeecraft.pigmee_curios_cosmetic_title"));
    }
    private void drawFittedCenteredString(GuiGraphics graphics, String text, int centerX, int y, int maxWidth, int color) {
        int textW = font.width(text);
        if (textW <= maxWidth || maxWidth <= 20) {
            graphics.drawCenteredString(font, font.plainSubstrByWidth(text, Math.max(20, maxWidth)), centerX, y, color);
            return;
        }
        float scale = Math.max(0.72F, (float) maxWidth / textW);
        String fitted = textW * scale <= maxWidth ? text : font.plainSubstrByWidth(text, (int) (maxWidth / scale));
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(centerX, y + 4.0F, 0.0F);
        pose.scale(scale, scale, 1.0F);
        graphics.drawCenteredString(font, fitted, 0, -4, color);
        pose.popPose();
    }

    private void renderMenu(GuiGraphics graphics, int mouseX, int mouseY) {
        menuMouseX = mouseX; menuMouseY = mouseY;
        int cols = menuColumns(), rows = menuRows();
        int left = (width - cols * 22) / 2;
        var slots = visibleSlots(); int pages = Math.max(1, (slots.size() + pageSize() - 1) / pageSize());
        if (menuPage >= pages) { menuPage = pages - 1; layoutRevision++; }
        int panelLeft = left - 10, panelTop = 58, panelRight = left + cols * 22 + 10, panelBottom = 96 + rows * 22 + 28;
        int accent = variantAccent();
        drawGlassPanel(graphics, panelLeft, panelTop, panelRight, panelBottom, 0xE6131822, 0xCC3C4B66);
        graphics.fill(panelLeft + 1, panelTop + 1, panelRight - 1, panelTop + 3, accent);
        graphics.fill(panelLeft + 1, panelTop + 3, panelRight - 1, 92, 0x801A2232);
        graphics.fill(panelLeft + 1, 92, panelRight - 1, 93, 0x8038465E);
        int innerWidth = Math.max(20, panelRight - panelLeft - 14);
        drawFittedCenteredString(graphics, menu.title().getString(), width / 2, 65, innerWidth, 0xFFF8FAFC);
        boolean creative = menu.slots().stream().anyMatch(view -> view.inventoryIndex() == -2);
        String keys = creative ? "screen.pigmeecraft.pigmee_creative_keys"
                : curiosMenu() ? "screen.pigmeecraft.pigmee_curios_keys" : "screen.pigmeecraft.pigmee_menu_keys";
        drawFittedCenteredString(graphics, Component.translatable(keys).getString(), width / 2, 78, innerWidth, 0xFF94A3B8);
        int hovered = menuSlot(mouseX, mouseY);
        for (int offset = 0; offset < pageSize() && menuPage * pageSize() + offset < slots.size(); offset++) {
            int slot = slots.get(menuPage * pageSize() + offset);
            int x = left + offset % cols * 22, y = 96 + offset / cols * 22;
            var view = menu.slots().get(slot);
            boolean isHovered = slot == hovered;
            int border = isHovered ? 0xFFFFE066
                    : view.inventoryIndex() == -2 ? 0xCCFFB74D
                    : view.inventoryIndex() < 0 ? 0x887C8BA1 : 0xBB60A5FA;
            graphics.fill(x + 1, y + 1, x + 19, y + 19, isHovered ? 0xCC2C3A52 : 0xAA1B2230);
            graphics.renderOutline(x, y, 20, 20, border);
            graphics.renderItem(view.stack(), x + 2, y + 2);
            graphics.renderItemDecorations(font, view.stack(), x + 2, y + 2);
        }
        int footerY = 96 + rows * 22 + 4;
        graphics.drawCenteredString(font, Component.translatable("screen.pigmeecraft.pigmee_menu_page", menuPage + 1, pages), width / 2, footerY, 0xFFCBD5E1);
        if (menuQueue.notice() != null) {
            graphics.drawCenteredString(font, font.plainSubstrByWidth(Component.translatable("screen.pigmeecraft.pigmee_menu_" + menuQueue.notice()).getString(), innerWidth), width / 2, footerY + 11, 0xFFFDE047);
        }
        if (hovered >= 0) {
            var view = menu.slots().get(hovered);
            if (menuQueue.notice() == null) {
                String slotInfo = Component.translatable(view.inventoryIndex() == -2 ? "screen.pigmeecraft.pigmee_creative_source"
                        : view.inventoryIndex() < 0 ? "screen.pigmeecraft.pigmee_menu_container_slot" : "screen.pigmeecraft.pigmee_menu_inventory_slot",
                        view.inventoryIndex() < 0 ? hovered + 1 : view.inventoryIndex() + 1).getString();
                graphics.drawCenteredString(font, font.plainSubstrByWidth(slotInfo, innerWidth), width / 2, footerY + 11, 0xFF7DD3FC);
            }
            if (menu.carried().isEmpty() && !view.stack().isEmpty()) graphics.renderTooltip(font, view.stack(), mouseX, mouseY);
        }
        if (!menu.carried().isEmpty()) {
            graphics.renderItem(menu.carried(), mouseX - 8, mouseY - 8);
            graphics.renderItemDecorations(font, menu.carried(), mouseX - 8, mouseY - 8);
        }
    }
    private static com.google.gson.JsonObject uiResult(String status) { var result = new com.google.gson.JsonObject(); result.addProperty("status", status); return result; }
    public com.google.gson.JsonObject uiInspect(UUID client) {
        if (closed || minecraft.screen != this || menu == null) return uiResult("UI_UNAVAILABLE");
        widgetsVisible(); var result = uiResult("COMPLETED");
        result.addProperty("client_id", client.toString()); result.addProperty("actor_id", state.actor().toString()); result.addProperty("session_id", state.token().toString());
        result.addProperty("menu_id", menu.menuToken().toString()); result.addProperty("revision", menu.revision()); result.addProperty("layout_revision", layoutRevision);
        result.addProperty("title", uiText(menu.title().getString(), 64)); result.addProperty("width", width); result.addProperty("height", height);
        result.addProperty("page", menuPage); result.addProperty("pages", Math.max(1, (visibleSlots().size() + pageSize() - 1) / pageSize()));
        result.addProperty("filter", search.getValue()); result.addProperty("queue_idle", menuQueue.idle());
        result.addProperty("scope", "pigmee_proxy_menu");
        var slots = new com.google.gson.JsonArray(); var visible = visibleSlots(); int left = (width - menuColumns() * 22) / 2;
        for (int offset = 0; offset < pageSize() && menuPage * pageSize() + offset < visible.size(); offset++) {
            int slot = visible.get(menuPage * pageSize() + offset); var view = menu.slots().get(slot); var entry = new com.google.gson.JsonObject();
            entry.addProperty("slot", slot); entry.addProperty("inventory_index", view.inventoryIndex());
            entry.addProperty("x", left + offset % menuColumns() * 22); entry.addProperty("y", 96 + offset / menuColumns() * 22); entry.addProperty("width", 20); entry.addProperty("height", 20);
            entry.add("item", uiItem(view.stack())); slots.add(entry);
        }
        result.add("slots", slots); result.add("carried", uiItem(menu.carried()));
        var buttons = new com.google.gson.JsonArray();
        for (var pair : java.util.Map.of("previous_page", previousPage, "next_page", nextPage).entrySet()) { var entry = new com.google.gson.JsonObject(); entry.addProperty("id", pair.getKey()); entry.addProperty("enabled", pair.getValue().active); entry.addProperty("x", pair.getValue().getX()); entry.addProperty("y", pair.getValue().getY()); buttons.add(entry); }
        result.add("buttons", buttons); var input = new com.google.gson.JsonObject(); input.addProperty("id", "search"); input.addProperty("value", search.getValue()); input.addProperty("max_length", 128); input.addProperty("x", search.getX()); input.addProperty("y", search.getY()); result.add("text_box", input);
        return result;
    }
    private static String uiText(String text, int max) { return text.substring(0, text.offsetByCodePoints(0, Math.min(max, text.codePointCount(0, text.length())))); }
    private com.google.gson.JsonObject uiItem(net.minecraft.world.item.ItemStack stack) { var item = new com.google.gson.JsonObject(); item.addProperty("id", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()); item.addProperty("count", stack.getCount()); item.addProperty("name", uiText(stack.getHoverName().getString(), 32)); return item; }
    private boolean uiMatches(com.google.gson.JsonObject request) {
        return !closed && minecraft.screen == this && menu != null && state.actor().toString().equals(PigmeeClientUi.text(request, "actor_id"))
                && state.token().toString().equals(PigmeeClientUi.text(request, "session_id")) && menu.menuToken().toString().equals(PigmeeClientUi.text(request, "menu_id"))
                && menu.revision() == PigmeeClientUi.integer(request, "revision", 0, Integer.MAX_VALUE) && layoutRevision == PigmeeClientUi.integer(request, "layout_revision", 0, Integer.MAX_VALUE);
    }
    public java.util.concurrent.CompletableFuture<com.google.gson.JsonObject> uiAction(UUID client, com.google.gson.JsonObject request) {
        if (!uiMatches(request)) return java.util.concurrent.CompletableFuture.completedFuture(uiResult("STALE_STATE"));
        if (!menuQueue.idle()) return java.util.concurrent.CompletableFuture.completedFuture(uiResult("BUSY"));
        String kind = PigmeeClientUi.text(request, "kind");
        var clicks = new java.util.ArrayList<PigmeeMenuQueue.Click>();
        if (kind.equals("input")) { String value = PigmeeClientUi.string(request, "text", 128); search.setFocused(true); setFocused(search); search.setValue(value); }
        else if (kind.equals("button")) {
            String button = PigmeeClientUi.text(request, "button"); widgetsVisible();
            var widget = switch (button) { case "previous_page" -> previousPage; case "next_page" -> nextPage; default -> throw new IllegalArgumentException("button"); };
            if (!widget.active) return java.util.concurrent.CompletableFuture.completedFuture(uiResult("STALE_STATE")); widget.onPress();
        } else if (kind.equals("key")) {
            String key = PigmeeClientUi.text(request, "key");
            if (key.equals("escape")) { menuClosed = new java.util.concurrent.CompletableFuture<>(); var response = menuClosed; closeMenu(); return response; }
            else if (key.equals("page_down")) changePage(1); else if (key.equals("page_up")) changePage(-1); else throw new IllegalArgumentException("key");
        } else if (kind.equals("click")) {
            int slot = request.has("slot") ? PigmeeClientUi.integer(request, "slot", 0, menu.slots().size() - 1)
                    : menuSlot(PigmeeClientUi.integer(request, "x", 0, width - 1), PigmeeClientUi.integer(request, "y", 0, height - 1));
            if (slot < 0 || !uiVisible(slot)) return java.util.concurrent.CompletableFuture.completedFuture(uiResult("STALE_STATE"));
            var type = net.minecraft.world.inventory.ClickType.valueOf(request.has("click_type") ? PigmeeClientUi.text(request, "click_type") : "PICKUP");
            if (!java.util.Set.of(net.minecraft.world.inventory.ClickType.PICKUP, net.minecraft.world.inventory.ClickType.QUICK_MOVE, net.minecraft.world.inventory.ClickType.SWAP, net.minecraft.world.inventory.ClickType.CLONE, net.minecraft.world.inventory.ClickType.THROW).contains(type)) throw new IllegalArgumentException("click_type");
            int button = PigmeeClientUi.integer(request, "button", 0, 40);
            if ((type == net.minecraft.world.inventory.ClickType.PICKUP || type == net.minecraft.world.inventory.ClickType.QUICK_MOVE || type == net.minecraft.world.inventory.ClickType.THROW) && button > 1
                    || type == net.minecraft.world.inventory.ClickType.SWAP && button > 8 && button != 40 || type == net.minecraft.world.inventory.ClickType.CLONE && button != 2) throw new IllegalArgumentException("button");
            clicks.add(new PigmeeMenuQueue.Click(slot, button, type));
        } else if (kind.equals("drag")) {
            int button = PigmeeClientUi.integer(request, "button", 0, 1); var slots = request.getAsJsonArray("slots");
            if (slots == null || slots.isEmpty() || slots.size() > 16 || menu.carried().isEmpty()) throw new IllegalArgumentException("slots");
            var unique = new java.util.HashSet<Integer>();
            for (var value : slots) { var single = new com.google.gson.JsonObject(); single.add("slot", value); int slot = PigmeeClientUi.integer(single, "slot", 0, menu.slots().size() - 1); if (!unique.add(slot) || !uiVisible(slot)) throw new IllegalArgumentException("slots"); }
            clicks.add(new PigmeeMenuQueue.Click(-999, button * 4, net.minecraft.world.inventory.ClickType.QUICK_CRAFT));
            for (var value : slots) clicks.add(new PigmeeMenuQueue.Click(value.getAsInt(), button * 4 + 1, net.minecraft.world.inventory.ClickType.QUICK_CRAFT));
            clicks.add(new PigmeeMenuQueue.Click(-999, button * 4 + 2, net.minecraft.world.inventory.ClickType.QUICK_CRAFT));
        } else throw new IllegalArgumentException("kind");
        if (clicks.isEmpty()) return java.util.concurrent.CompletableFuture.completedFuture(uiInspect(client));
        UUID actionMenu = menu.menuToken();
        var tracked = menuQueue.track(clicks); if (tracked.isEmpty()) return java.util.concurrent.CompletableFuture.completedFuture(uiResult("QUEUE_FULL"));
        return java.util.concurrent.CompletableFuture.allOf(tracked.toArray(java.util.concurrent.CompletableFuture[]::new)).thenApply(ignored -> {
            String status = tracked.stream().map(java.util.concurrent.CompletableFuture::join).filter(value -> !value.equals("COMPLETED")).findFirst().orElse("COMPLETED");
            int completed = (int) tracked.stream().filter(value -> value.join().equals("COMPLETED")).count();
            if (!status.equals("COMPLETED") && kind.equals("drag") && menu != null && menu.menuToken().equals(actionMenu)) closeMenu();
            var response = uiInspect(client); response.addProperty("status", status); response.addProperty("completed_clicks", completed); response.addProperty("total_clicks", tracked.size()); return response;
        });
    }
    private boolean uiVisible(int slot) { int index = visibleSlots().indexOf(slot); return index >= menuPage * pageSize() && index < (menuPage + 1) * pageSize(); }
    public java.util.concurrent.CompletableFuture<com.google.gson.JsonObject> uiScreenshot() {
        if (menu == null || closed || capture != null) return java.util.concurrent.CompletableFuture.completedFuture(uiResult("UI_UNAVAILABLE"));
        capture = new java.util.concurrent.CompletableFuture<>(); captureMenu = menu.menuToken(); captureRevision = menu.revision(); captureLayout = layoutRevision; captureTicks = 0; return capture;
    }
    private void capture(GuiGraphics graphics) {
        if (capture == null || capture.isDone()) return; var future = capture; capture = null;
        if (!menu.menuToken().equals(captureMenu) || menu.revision() != captureRevision || layoutRevision != captureLayout) { future.complete(uiResult("STALE_STATE")); return; }
        try { graphics.flush();
            try (var original = net.minecraft.client.Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
                for (int limit : new int[]{320, 160}) {
                    double ratio = Math.min(1, (double) limit / Math.max(original.getWidth(), original.getHeight()));
                    try (var image = new com.mojang.blaze3d.platform.NativeImage(original.format(), Math.max(1, (int) (original.getWidth() * ratio)), Math.max(1, (int) (original.getHeight() * ratio)), false)) {
                        original.resizeSubRectTo(0, 0, original.getWidth(), original.getHeight(), image); byte[] png = image.asByteArray();
                        if (png.length > 65536) continue;
                        var result = uiResult("COMPLETED"); var data = new com.google.gson.JsonObject(); data.addProperty("mime_type", "image/png"); data.addProperty("width", image.getWidth()); data.addProperty("height", image.getHeight()); data.addProperty("data", java.util.Base64.getEncoder().encodeToString(png)); result.add("screenshot", data); future.complete(result); return;
                    }
                }
            }
            future.complete(uiResult("IMAGE_TOO_LARGE"));
        } catch (java.io.IOException | RuntimeException failure) { future.complete(uiResult("CAPTURE_FAILED")); }
    }
    @Override public void onClose() { removed(); if (minecraft != null && minecraft.screen == this) minecraft.setScreen(null); }
    @Override public void removed() {
        PigmeeSnapshotReceiver.clear();
        if (closed) return; closed = true; held.clear(); miningHeld = false; menuQueue.clear();
        if (capture != null) { capture.complete(uiResult("SOURCE_DISCONNECTED")); capture = null; }
        if (menuClosed != null) { menuClosed.complete(uiResult("SOURCE_DISCONNECTED")); menuClosed = null; }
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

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
        boolean customExit = !com.moakiee.pigmeecraft.client.PigmeeClientKeybinds.EXIT_WORKSTATION_CONTROL.isUnbound()
                && com.moakiee.pigmeecraft.client.PigmeeClientKeybinds.EXIT_WORKSTATION_CONTROL.matches(key, scan);
        if (!ready) { if (key == GLFW.GLFW_KEY_ESCAPE || customExit) onClose(); return true; }
        if (menu != null && key != GLFW.GLFW_KEY_ESCAPE && search != null && search.isFocused()) return search.keyPressed(key, scan, modifiers);
        if (customExit) { onClose(); return true; }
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
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, 61, 0xC0000000);
        graphics.drawCenteredString(font, font.plainSubstrByWidth(identity().getString(), Math.max(20, width - 20)), width / 2, 7, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("screen.pigmeecraft.pigmee_control_keys"), width / 2, 20, 0xFFFFFF);
        boolean bodyDanger = minecraft.player != null
                && (minecraft.player.hurtTime > 0 || minecraft.player.isOnFire() || minecraft.player.getHealth() <= 6.0F);
        Component resources = Component.translatable("screen.pigmeecraft.pigmee_control_resources", health(state.health()), health(state.render().absorption()), state.food(), health(minecraft.player == null ? 0 : minecraft.player.getHealth()));
        if (bodyDanger) resources = resources.copy().append(" · ").append(Component.translatable("screen.pigmeecraft.pigmee_body_danger"));
        graphics.drawCenteredString(font, resources, width / 2, 33, bodyDanger ? 0xFFFF5555 : 0xFFDD88);
        var actionLines = font.split(Component.translatable("screen.pigmeecraft.pigmee_control_actions"), Math.max(20, width - 20));
        for (int i = 0; i < Math.min(2, actionLines.size()); i++) graphics.drawCenteredString(font, actionLines.get(i), width / 2, 46 + i * 11, 0xFFFFFF);
        if (menu != null) { renderMenu(graphics, mouseX, mouseY); widgetsVisible(); search.render(graphics, mouseX, mouseY, delta); previousPage.render(graphics, mouseX, mouseY, delta); nextPage.render(graphics, mouseX, mouseY, delta); capture(graphics); return; }
        renderEquipmentAndEffects(graphics, mouseX, mouseY);
        int left = width / 2 - 90, bottom = height - 25;
        graphics.fill(left, bottom - 29, left + 180, bottom - 26, 0xFF333333);
        graphics.fill(left, bottom - 29, left + Math.round(180 * Mth.clamp(state.render().experienceProgress(), 0, 1)), bottom - 26, 0xFF80FF20);
        graphics.drawCenteredString(font, Component.translatable("screen.pigmeecraft.pigmee_control_xp", state.render().experienceLevel()), width / 2, bottom - 41, 0xAAFF55);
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
    private Component identity() {
        var actor = actor(); var variant = PigmeeClientIdentity.variant(state.actor());
        var kind = variant == null ? title : Component.translatable("block." + variant.blockId().getNamespace() + "." + variant.blockId().getPath());
        var name = actor == null ? Component.literal(state.actor().toString().substring(0, 8)) : actor.getCustomName() == null ? actor.getDisplayName() : actor.getCustomName();
        return Component.translatable("screen.pigmeecraft.pigmee_control_identity", name, kind);
    }
    private static String health(float value) { return String.format(java.util.Locale.ROOT, "%.1f", value); }
    private void renderEquipmentAndEffects(GuiGraphics graphics, int mouseX, int mouseY) {
        if (state.inventory().size() == 41) for (int i = 0; i < 5; i++) {
            int index = i < 4 ? 39 - i : 40, y = 74 + i * 22; var stack = state.inventory().get(index);
            graphics.fill(6, y - 2, 26, y + 18, 0xC0000000); graphics.renderOutline(6, y - 2, 20, 20, 0xFF6699BB);
            graphics.renderItem(stack, 8, y); graphics.renderItemDecorations(font, stack, 8, y);
            if (!stack.isEmpty() && mouseX >= 6 && mouseX < 26 && mouseY >= y - 2 && mouseY < y + 18) graphics.renderTooltip(font, stack, mouseX, mouseY);
        }
        var actor = actor(); if (actor == null) return; int offset = 0;
        for (var effect : actor.getActiveEffects().stream().sorted().toList()) {
            var extension = net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions.of(effect);
            if (!effect.showIcon() || !extension.isVisibleInGui(effect)) continue;
            int columns = Math.max(1, (width / 4) / 24), x = width - 26 - (offset % columns) * 24, y = 74 + (offset / columns) * 24;
            if (y + 22 > height - 70) break; offset++;
            graphics.fill(x, y, x + 22, y + 22, effect.getEffect().value().isBeneficial() ? 0xD0335533 : 0xD0663333);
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
    private void renderMenu(GuiGraphics graphics, int mouseX, int mouseY) {
        menuMouseX = mouseX; menuMouseY = mouseY;
        int left = (width - menuColumns() * 22) / 2;
        var slots = visibleSlots(); int pages = Math.max(1, (slots.size() + pageSize() - 1) / pageSize());
        if (menuPage >= pages) { menuPage = pages - 1; layoutRevision++; }
        graphics.fill(left - 8, 65, left + menuColumns() * 22 + 8, 96 + menuRows() * 22 + 28, 0xEE111111);
        graphics.drawCenteredString(font, font.plainSubstrByWidth(menu.title().getString(), Math.max(20, width - 30)), width / 2, 69, 0xFFFFFF);
        boolean creative = menu.slots().stream().anyMatch(view -> view.inventoryIndex() == -2);
        String keys = creative ? "screen.pigmeecraft.pigmee_creative_keys"
                : curiosMenu() ? "screen.pigmeecraft.pigmee_curios_keys" : "screen.pigmeecraft.pigmee_menu_keys";
        graphics.drawCenteredString(font, Component.translatable(keys), width / 2, 82, 0xCCCCCC);
        int hovered = menuSlot(mouseX, mouseY);
        for (int offset = 0; offset < pageSize() && menuPage * pageSize() + offset < slots.size(); offset++) {
            int slot = slots.get(menuPage * pageSize() + offset);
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

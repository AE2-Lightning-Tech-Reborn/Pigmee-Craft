package com.moakiee.pigmeecraft.client.workstation;

import com.moakiee.pigmeecraft.workstation.PigmeeControlInputPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeControlStatePacket;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** First-person movement bridge. Never replaces Minecraft.player or the server camera. */
public final class PigmeeControlScreen extends Screen {
    private PigmeeControlStatePacket state;
    private final Set<Integer> held = new HashSet<>();
    private int sequence, actionSequence;
    private float yaw, pitch;
    private boolean closed;
    private boolean ready;
    private int waitingTicks;
    private net.minecraft.client.CameraType previousCameraType;
    private PigmeeControlScreen(PigmeeControlStatePacket state) { super(Component.translatable("screen.pigmeecraft.pigmee_control")); this.state = state; yaw = state.yaw(); pitch = state.pitch(); }
    public static void receive(PigmeeControlStatePacket packet) {
        var mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof PigmeeControlScreen screen && screen.state.token().equals(packet.token())) {
            if (!packet.active()) screen.onClose(); else screen.state = packet;
        } else if (packet.active() && packet.opening() && mc.level != null && mc.player != null) {
            mc.gui.setScreen(new PigmeeControlScreen(packet));
        } else if (packet.active()) {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new PigmeeControlInputPacket(packet.token(), 0, 0, 0, 0, true));
        }
    }
    public static net.minecraft.world.entity.Entity renderView(net.minecraft.world.entity.Entity original) {
        var mc = Minecraft.getInstance();
        if (original == mc.player && mc.gui.screen() instanceof PigmeeControlScreen screen && !screen.closed && mc.level != null) {
            var actor = mc.level.getPlayerByUUID(screen.state.actor());
            if (actor != null) return actor;
        }
        return original;
    }
    @Override protected void init() {
        var actor = minecraft.level.getPlayerByUUID(state.actor());
        if (actor != null) { yaw = actor.getYRot(); pitch = actor.getXRot(); ready = true; }
        if (previousCameraType == null) previousCameraType = minecraft.options.getCameraType();
        minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        // Keep Minecraft.cameraEntity == the real player: LocalPlayer.sendPosition and
        // serverAiStep depend on that identity. Only Camera.setup's render subject changes.
        minecraft.player.xxa = 0; minecraft.player.zza = 0; minecraft.player.setJumping(false);
        minecraft.player.input = new net.minecraft.client.player.ClientInput();
        net.minecraft.client.KeyMapping.releaseAll();
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        if (closed) return;
        if (minecraft.player == null || minecraft.level == null || !minecraft.player.isAlive()
                || !minecraft.isWindowActive()) { onClose(); return; }
        var actor = minecraft.level.getPlayerByUUID(state.actor());
        if (actor == null) {
            if (ready || ++waitingTicks > 100) { onClose(); return; }
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new PigmeeControlInputPacket(state.token(), sequence++, 0, yaw, pitch, false));
            return;
        }
        if (!ready) { yaw = actor.getYRot(); pitch = actor.getXRot(); ready = true; }
        int flags = bit(InputConstants.KEY_W, 1) | bit(InputConstants.KEY_S, 2)
                | bit(InputConstants.KEY_A, 4) | bit(InputConstants.KEY_D, 8)
                | bit(InputConstants.KEY_SPACE, 16) | bit(InputConstants.KEY_LSHIFT, 32)
                | bit(InputConstants.KEY_LCONTROL, 64);
        yaw += bit(InputConstants.KEY_RIGHT, 4) - bit(InputConstants.KEY_LEFT, 4);
        pitch = Mth.clamp(pitch + bit(InputConstants.KEY_DOWN, 3) - bit(InputConstants.KEY_UP, 3), -90, 90);
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new PigmeeControlInputPacket(state.token(), sequence++, flags, yaw, pitch, false));
    }
    private int bit(int key, int value) { return held.contains(key) ? value : 0; }
    private void action(int action, int slot) {
        if (closed || !ready) return;
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new com.moakiee.pigmeecraft.workstation.PigmeeControlActionPacket(
                state.token(), actionSequence++, action, slot, yaw, pitch));
    }
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.isEscape()) {
            onClose();
            return true;
        }
        int key = event.key();
        if (!held.add(key)) {
            return true;
        }
        if (key >= InputConstants.KEY_1 && key <= InputConstants.KEY_9) {
            action(0, key - InputConstants.KEY_1);
        } else if (key == InputConstants.KEY_E) {
            action(1, 0);
        } else if (key == InputConstants.KEY_R) {
            action(2, 0);
        }
        return true;
    }

    @Override
    public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
        int key = event.key();
        held.remove(key);
        if (key == InputConstants.KEY_E || key == InputConstants.KEY_R) {
            action(3, 0);
        }
        return true;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            action(4, 0);
        } else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            action(1, 0);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            action(3, 0);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        if (event.button() != InputConstants.MOUSE_BUTTON_MIDDLE) {
            return true;
        }
        yaw += (float) dx * .25F; pitch = Mth.clamp(pitch + (float) dy * .25F, -90, 90); return true;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, 61, 0xC0000000);
        graphics.centeredText(font, title, width / 2, 7, 0xffFFFFFF);
        graphics.centeredText(font, Component.translatable("screen.pigmeecraft.pigmee_control_keys"), width / 2, 20, 0xffFFFFFF);
        graphics.centeredText(font, Component.translatable("screen.pigmeecraft.pigmee_control_health", state.health(), state.food(), minecraft.player == null ? 0 : minecraft.player.getHealth()), width / 2, 33, 0xffFFDD88);
        graphics.centeredText(font, Component.translatable("screen.pigmeecraft.pigmee_control_actions"), width / 2, 46, 0xffFFFFFF);
        int left = width / 2 - 90, bottom = height - 25;
        graphics.fill(left - 6, bottom - 21, left + 186, height, 0xE0000000);
        String actionKey = switch (state.actionResult()) {
            case "selected", "released", "attacked", "used" -> "ready";
            default -> state.actionResult();
        };
        graphics.centeredText(font, Component.translatable("screen.pigmeecraft.pigmee_action." + actionKey), width / 2, bottom - 16, 0xffFFDD88);
        for (int slot = 0; slot < 9; slot++) {
            int x = left + slot * 20;
            graphics.outline(x - 2, bottom - 2, 20, 20, slot == state.selected() ? 0xFFFFFF55 : 0xFF666666);
            var stack = state.hotbar().get(slot);
            graphics.item(stack, x, bottom);
            graphics.itemDecorations(font, stack, x, bottom);
        }
        graphics.centeredText(font, ready ? Component.literal("+") : Component.translatable("screen.pigmeecraft.pigmee_loading"), width / 2, height / 2 - 4, 0xffFFFFFF);
    }
    @Override
    public void onClose() {
        removed();
        if (minecraft != null && minecraft.gui.screen() == this) {
            minecraft.gui.setScreen(null);
        }
    }

    @Override public void removed() {
        if (closed) return; closed = true; held.clear();
        if (minecraft != null) {
            if (previousCameraType != null) minecraft.options.setCameraType(previousCameraType);
            if (minecraft.getConnection() != null) net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new PigmeeControlInputPacket(state.token(), sequence, 0, yaw, pitch, true));
            net.minecraft.client.KeyMapping.releaseAll();
        }
    }
}

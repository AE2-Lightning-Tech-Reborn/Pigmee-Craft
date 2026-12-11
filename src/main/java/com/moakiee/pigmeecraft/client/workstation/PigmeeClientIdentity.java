package com.moakiee.pigmeecraft.client.workstation;

import com.moakiee.pigmeecraft.block.FumoBlock;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.client.render.FumoBlockRenderer;
import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.workstation.PigmeeIdentityPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeVariant;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class PigmeeClientIdentity {
    private static final Map<UUID, PigmeeVariant> IDENTITIES = new HashMap<>();
    private static final FumoBlockRenderer RENDERER = new FumoBlockRenderer(null);
    private static final Map<PigmeeVariant, FumoBlockEntity> MODELS = new HashMap<>();
    private static final java.util.Set<UUID> RENDERED = new java.util.HashSet<>();
    private PigmeeClientIdentity() { }
    public static void accept(PigmeeIdentityPacket packet) {
        if (packet.variant() < 0) { IDENTITIES.remove(packet.id()); RENDERED.remove(packet.id()); return; }
        if (packet.variant() >= PigmeeVariant.values().length || IDENTITIES.size() >= PigmeeCommonConfig.MAX_ACTIVE_WORKSTATION_ACTORS && !IDENTITIES.containsKey(packet.id())) return;
        IDENTITIES.put(packet.id(), PigmeeVariant.values()[packet.variant()]);
    }
    public static PigmeeVariant variant(UUID id) { return IDENTITIES.get(id); }
    public static boolean rendered(UUID id) { return RENDERED.contains(id); }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        IDENTITIES.clear(); MODELS.clear(); RENDERED.clear();
        PigmeeHandRenderScope.clear();
        PigmeeGearRenderer.clear();
    }
    @SubscribeEvent public static void hideBodyHand(RenderHandEvent event) {
        if (net.minecraft.client.Minecraft.getInstance().screen instanceof PigmeeControlScreen && PigmeeHandRenderScope.current() == null) event.setCanceled(true);
    }
    @SubscribeEvent public static void hideBodyHighlight(RenderHighlightEvent.Block event) {
        if (net.minecraft.client.Minecraft.getInstance().screen instanceof PigmeeControlScreen) event.setCanceled(true);
    }
    @SubscribeEvent public static void hideBodyHud(RenderGuiEvent.Pre event) {
        if (net.minecraft.client.Minecraft.getInstance().screen instanceof PigmeeControlScreen) event.setCanceled(true);
    }
    @SubscribeEvent public static void render(RenderPlayerEvent.Pre event) {
        PigmeeVariant variant = IDENTITIES.get(event.getEntity().getUUID());
        if (variant == null) return;
        event.setCanceled(true);
        var player = event.getEntity();
        var model = MODELS.computeIfAbsent(variant, kind -> new FumoBlockEntity(BlockPos.ZERO,
                BuiltInRegistries.BLOCK.get(kind.blockId()).defaultBlockState().setValue(FumoBlock.FACING, Direction.NORTH)));
        var pose = event.getPoseStack();
        float partial = event.getPartialTick();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot)));
        // Preserve the Fumo's native plushie aspect ratio via uniform scaling so neither the
        // Pigmee body nor its armor/tool mounts stretch vertically.
        var bounds = model.getBlockState().getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds();
        float widthScale = (float) (player.getBbWidth() / bounds.getXsize());
        float heightScale = (float) (player.getBbHeight() / bounds.getYsize());
        float uniformScale = Math.min(widthScale, heightScale);
        if (player.isCrouching()) {
            uniformScale *= 0.92F;
        }
        float walkSpeed = Math.min(1.0F, player.walkAnimation.speed(partial));
        float walkPos = player.walkAnimation.position(partial);
        float waddle = Mth.sin(walkPos * 0.9F) * 6.0F * walkSpeed;
        float bounce = Math.abs(Mth.cos(walkPos * 0.9F)) * 0.05F * walkSpeed;
        float hover = player.getAbilities().flying && !player.onGround()
                ? Mth.sin((player.tickCount + partial) * 0.12F) * 0.05F + 0.06F
                : 0.0F;
        float swing = player.getAttackAnim(partial);
        float pitchNod = (player.isCrouching() ? -8.0F : 0.0F)
                - (swing > 0.0F ? Mth.sin(Mth.sqrt(swing) * Mth.PI) * 12.0F : 0.0F);
        pose.translate(0.0, bounce + hover, 0.0);
        if (waddle != 0.0F) {
            pose.mulPose(Axis.ZP.rotationDegrees(waddle));
        }
        if (pitchNod != 0.0F) {
            pose.mulPose(Axis.XP.rotationDegrees(pitchNod));
        }
        pose.scale(uniformScale, uniformScale, uniformScale);
        pose.translate(-bounds.getCenter().x, -bounds.minY, -bounds.getCenter().z);
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(player.hurtTime > 0 || player.deathTime > 0));
        RENDERER.render(model, partial, pose, event.getMultiBufferSource(), event.getPackedLight(), overlay);
        if (player instanceof net.minecraft.client.player.AbstractClientPlayer client) PigmeeGearRenderer.render(client, partial, pose, event.getMultiBufferSource(), event.getPackedLight());
        pose.popPose();
        RENDERED.add(player.getUUID());
    }
}

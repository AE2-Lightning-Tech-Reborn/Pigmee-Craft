package com.moakiee.pigmeecraft.client.workstation;

import com.moakiee.pigmeecraft.block.FumoBlock;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.client.render.FumoBlockRenderer;
import com.moakiee.pigmeecraft.workstation.PigmeeIdentityPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeVariant;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeClientIdentity {
    private static final Map<UUID, PigmeeVariant> IDENTITIES = new HashMap<>();
    private static final java.util.Set<UUID> RENDERED = new java.util.HashSet<>();
    private static final FumoBlockRenderer RENDERER = new FumoBlockRenderer(null);
    private static final ContextKey<Body> BODY = new ContextKey<>(Identifier.fromNamespaceAndPath("pigmeecraft", "body"));
    private record Body(UUID id, FumoBlockRenderer.State model, AABB bounds) {}
    private PigmeeClientIdentity() {}
    public static void accept(PigmeeIdentityPacket packet) {
        if (packet.variant() < 0) { IDENTITIES.remove(packet.id()); RENDERED.remove(packet.id()); return; }
        if (packet.variant() >= PigmeeVariant.values().length || IDENTITIES.size() >= 8 && !IDENTITIES.containsKey(packet.id())) return;
        IDENTITIES.put(packet.id(), PigmeeVariant.values()[packet.variant()]);
    }
    public static PigmeeVariant variant(UUID id) { return IDENTITIES.get(id); }
    public static boolean rendered(UUID id) { return RENDERED.contains(id); }
    public static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                var variant = IDENTITIES.get(avatar.getUUID());
                if (variant == null) { state.setRenderData(BODY, null); return; }
                var block = BuiltInRegistries.BLOCK.getValue(variant.blockId()).defaultBlockState().setValue(FumoBlock.FACING, Direction.NORTH);
                var model = new FumoBlockEntity(BlockPos.ZERO, block);
                var snapshot = RENDERER.createRenderState();
                RENDERER.extractRenderState(model, snapshot, state.partialTick, avatar.position(), null);
                snapshot.lightCoords = state.lightCoords;
                snapshot.time = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime() + state.partialTick;
                state.setRenderData(BODY, new Body(avatar.getUUID(), snapshot,
                        block.getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds()));
            }
        });
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { IDENTITIES.clear(); RENDERED.clear(); }
    @SubscribeEvent public static void hideBodyHand(net.neoforged.neoforge.client.event.RenderHandEvent event) {
        if (Minecraft.getInstance().gui.screen() instanceof PigmeeControlScreen) event.setCanceled(true);
    }
    @SubscribeEvent public static void hideBodyHighlight(net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent event) {
        if (Minecraft.getInstance().gui.screen() instanceof PigmeeControlScreen) event.setCanceled(true);
    }
    @SubscribeEvent public static void hideBodyHud(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre event) {
        if (Minecraft.getInstance().gui.screen() instanceof PigmeeControlScreen) event.setCanceled(true);
    }
    @SubscribeEvent public static void render(RenderPlayerEvent.Pre<?> event) {
        var state = event.getRenderState();
        Body body = state.getRenderData(BODY);
        if (body == null) return;
        event.setCanceled(true);
        var poses = event.getPoseStack();
        poses.pushPose();
        poses.rotateDegrees(Axis.YP, 180 - state.bodyRot);
        var bounds = body.bounds();
        poses.scale((float) (state.boundingBoxWidth / bounds.getXsize()), (float) (state.boundingBoxHeight / bounds.getYsize()), (float) (state.boundingBoxWidth / bounds.getZsize()));
        poses.translate(-bounds.getCenter().x, -bounds.minY, -bounds.getCenter().z);
        RENDERER.submit(body.model(), poses, event.getSubmitNodeCollector(), new CameraRenderState());
        poses.popPose();
        RENDERED.add(body.id());
    }
}

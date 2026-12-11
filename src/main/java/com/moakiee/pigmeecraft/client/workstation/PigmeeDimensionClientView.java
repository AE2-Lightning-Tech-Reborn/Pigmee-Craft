package com.moakiee.pigmeecraft.client.workstation;

import com.moakiee.pigmeecraft.mixin.workstation.client.PigmeeClientListenerAccess;
import com.moakiee.pigmeecraft.mixin.workstation.client.PigmeeClientRendererAccess;
import com.moakiee.pigmeecraft.mixin.workstation.client.PigmeeLevelRendererAccess;
import com.moakiee.pigmeecraft.workstation.PigmeeControlStatePacket;
import com.moakiee.pigmeecraft.workstation.PigmeeDimensionFramePacket;
import com.moakiee.pigmeecraft.workstation.PigmeeDimensionViewPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeRemoteView;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.CommonListenerCookie;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ServerLinks;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.payload.AuxiliaryLightDataPayload;

/** A disposable world with an independent chunk cache, renderer and entity table. */
final class PigmeeDimensionClientView {
    private final Minecraft mc;
    private final ClientLevel bodyLevel;
    private final ClientPacketListener bodyListener;
    private final ClientPacketListener listener;
    private final ClientLevel level;
    private final LevelRenderer renderer;
    private final StreamCodec<ByteBuf, Packet<? super ClientGamePacketListener>> codec;
    private byte[] pending;
    private int nextOffset;
    private long lastFrameTick;
    private boolean closed;

    PigmeeDimensionClientView(Minecraft mc, PigmeeDimensionViewPacket packet) {
        this.mc = mc;
        bodyLevel = mc.level;
        bodyListener = mc.getConnection();
        var registries = bodyListener.registryAccess();
        var type = registries.registryOrThrow(Registries.DIMENSION_TYPE)
                .getHolderOrThrow(ResourceKey.create(Registries.DIMENSION_TYPE, packet.dimensionType()));
        var connection = new Connection(PacketFlow.CLIENTBOUND) {
            @Override public void send(Packet<?> packet, PacketSendListener callback, boolean flush) { }
            @Override public void runOnceConnected(java.util.function.Consumer<Connection> work) { work.accept(this); }
        };
        listener = new ClientPacketListener(mc, connection, new CommonListenerCookie(mc.player.getGameProfile(), null,
                registries, bodyListener.enabledFeatures(), null, null, null, Map.of(), null, false,
                Map.of(), ServerLinks.EMPTY, bodyListener.getConnectionType())) {
            @Override public PlayerInfo getPlayerInfo(UUID id) { return bodyListener.getPlayerInfo(id); }
            @Override public PlayerInfo getPlayerInfo(String name) { return bodyListener.getPlayerInfo(name); }
            @Override public net.minecraft.world.item.crafting.RecipeManager getRecipeManager() { return bodyListener.getRecipeManager(); }
        };
        renderer = new LevelRenderer(mc, mc.getEntityRenderDispatcher(), mc.getBlockEntityRenderDispatcher(), mc.renderBuffers());
        level = new ClientLevel(listener, new ClientLevel.ClientLevelData(bodyLevel.getDifficulty(), false, packet.flat()),
                ResourceKey.create(Registries.DIMENSION, packet.dimension()), type, PigmeeRemoteView.RADIUS,
                PigmeeRemoteView.RADIUS, mc::getProfiler, renderer, packet.debug(), packet.biomeSeed()) {
            @Override public net.minecraft.world.level.saveddata.maps.MapItemSavedData getMapData(
                    net.minecraft.world.level.saveddata.maps.MapId id) {
                return bodyLevel.getMapData(id);
            }
        };
        ((PigmeeClientListenerAccess) listener).pigmeecraft$setLevel(level);
        codec = GameProtocols.CLIENTBOUND_TEMPLATE.bind(buf -> new RegistryFriendlyByteBuf(buf, registries,
                bodyListener.getConnectionType())).codec();
        try {
            run(() -> {
                level.getChunkSource().updateViewCenter(packet.chunkX(), packet.chunkZ());
                renderer.setLevel(level);
                renderer.onResourceManagerReload(mc.getResourceManager());
            });
        } catch (RuntimeException failure) {
            try { close(); }
            catch (RuntimeException closeFailure) { failure.addSuppressed(closeFailure); }
            throw failure;
        }
    }

    ClientLevel level() { return level; }
    LevelRenderer renderer() { return renderer; }
    boolean current() { return !closed && mc.level == bodyLevel && mc.getConnection() == bodyListener; }

    void receive(PigmeeDimensionFramePacket part) {
        if (part.offset() == 0) {
            pending = new byte[part.length()];
            nextOffset = 0;
        }
        if (pending == null || pending.length != part.length() || nextOffset != part.offset()) {
            throw new IllegalStateException("Invalid Pigmee dimension stream order");
        }
        System.arraycopy(part.data(), 0, pending, nextOffset, part.data().length);
        nextOffset += part.data().length;
        lastFrameTick = bodyLevel.getGameTime();
        if (nextOffset == pending.length) {
            var bytes = Unpooled.wrappedBuffer(pending);
            pending = null;
            try { run(() -> apply(bytes)); }
            finally { bytes.release(); }
        }
    }

    private void apply(ByteBuf bytes) {
        switch (bytes.readUnsignedByte()) {
            case 0 -> {
                var packet = PigmeeDimensionFramePacket.decode(bytes, codec);
                if (packet instanceof ClientboundSetTimePacket time) {
                    level.setGameTime(time.getGameTime());
                    level.setDayTime(time.getDayTime());
                } else packet.handle(listener);
            }
            case 1 -> {
                var light = AuxiliaryLightDataPayload.STREAM_CODEC.decode(new RegistryFriendlyByteBuf(bytes,
                        level.registryAccess(), bodyListener.getConnectionType()));
                if (bytes.isReadable()) throw new io.netty.handler.codec.DecoderException("Trailing auxiliary light data");
                var pos = light.pos();
                var chunk = level.getChunkSource().getChunk(pos.x, pos.z, false);
                if (chunk != null) chunk.getAuxLightManager(pos).handleLightDataSync(light.entries());
            }
            default -> throw new io.netty.handler.codec.DecoderException("Unknown Pigmee dimension packet kind");
        }
        level.pollLightUpdates();
    }

    void tick(PigmeeControlStatePacket state) {
        if (pending != null && bodyLevel.getGameTime() - lastFrameTick > 100) {
            throw new IllegalStateException("Pigmee dimension stream stalled");
        }
        run(() -> {
            var actor = level.getPlayerByUUID(state.actor());
            if (actor != null) {
                var inventory = state.inventory();
                equip(actor, EquipmentSlot.MAINHAND, inventory.get(state.selected()));
                equip(actor, EquipmentSlot.OFFHAND, inventory.get(40));
                equip(actor, EquipmentSlot.FEET, inventory.get(36));
                equip(actor, EquipmentSlot.LEGS, inventory.get(37));
                equip(actor, EquipmentSlot.CHEST, inventory.get(38));
                equip(actor, EquipmentSlot.HEAD, inventory.get(39));
            }
            level.pollLightUpdates();
            level.tick(() -> true);
            level.tickEntities();
            renderer.tick();
        });
    }

    private static void equip(Player actor, EquipmentSlot slot, ItemStack stack) {
        if (!ItemStack.matches(actor.getItemBySlot(slot), stack)) actor.setItemSlot(slot, stack.copy());
    }

    void run(Runnable work) {
        var originalLevel = mc.level;
        var originalRenderer = mc.levelRenderer;
        var rendererAccess = (PigmeeClientRendererAccess) (Object) mc;
        try {
            mc.level = level;
            rendererAccess.pigmeecraft$setLevelRenderer(renderer);
            mc.getEntityRenderDispatcher().setLevel(level);
            mc.getBlockEntityRenderDispatcher().setLevel(level);
            work.run();
        } finally {
            mc.level = originalLevel;
            rendererAccess.pigmeecraft$setLevelRenderer(originalRenderer);
            mc.getEntityRenderDispatcher().setLevel(originalLevel);
            mc.getBlockEntityRenderDispatcher().setLevel(originalLevel);
        }
    }

    void close() {
        if (closed) return;
        closed = true;
        pending = null;
        run(() -> {
            try { NeoForge.EVENT_BUS.post(new LevelEvent.Unload(level)); }
            finally {
                listener.clearLevel();
                try {
                    var jukeboxes = ((PigmeeLevelRendererAccess) renderer).pigmeecraft$playingJukeboxSongs();
                    jukeboxes.values().forEach(mc.getSoundManager()::stop);
                    jukeboxes.clear();
                    renderer.setLevel(null);
                }
                finally {
                    renderer.close();
                    var buffers = (PigmeeLevelRendererAccess) renderer;
                    buffers.pigmeecraft$stars().close();
                    buffers.pigmeecraft$sky().close();
                    buffers.pigmeecraft$darkSky().close();
                }
            }
        });
    }
}

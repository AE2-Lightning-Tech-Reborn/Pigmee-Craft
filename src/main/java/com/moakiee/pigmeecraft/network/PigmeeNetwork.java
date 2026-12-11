package com.moakiee.pigmeecraft.network;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.workstation.PigmeeCommandPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeCommandReplyPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeControlActionPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeControlInputPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeControlReadyPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeControlStatePacket;
import com.moakiee.pigmeecraft.workstation.PigmeeDimensionFramePacket;
import com.moakiee.pigmeecraft.workstation.PigmeeDimensionViewPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeIdentityPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeMenuClickPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeMenuReplyPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeMenuStatePacket;
import com.moakiee.pigmeecraft.workstation.PigmeeOverviewActionPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeOverviewPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeRemoteViewPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeSnapshotPacket;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class PigmeeNetwork {
    private static final String PROTOCOL = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            PigmeeCraft.id("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
    private static boolean registered;

    private PigmeeNetwork() {}

    public static void register() {
        if (registered) return;
        registered = true;
        int id = 0;
        CHANNEL.registerMessage(id++, PigmeeAccountSyncPacket.class, PigmeeAccountSyncPacket::encode,
                PigmeeAccountSyncPacket::decode, PigmeeAccountSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, PigmeeDimensionActionPacket.class, PigmeeDimensionActionPacket::encode,
                PigmeeDimensionActionPacket::decode, PigmeeDimensionActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        if (PigmeeWorkstationStartup.enabled()) {
            CHANNEL.registerMessage(id++, PigmeeCommandPacket.class, PigmeeCommandPacket::encode,
                    PigmeeCommandPacket::decode, PigmeeCommandPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_SERVER));
            CHANNEL.registerMessage(id++, PigmeeCommandReplyPacket.class, PigmeeCommandReplyPacket::encode,
                    PigmeeCommandReplyPacket::decode, PigmeeCommandReplyPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(id++, PigmeeSnapshotPacket.class, PigmeeSnapshotPacket::encode,
                    PigmeeSnapshotPacket::decode, PigmeeSnapshotPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(id++, PigmeeRemoteViewPacket.class, PigmeeRemoteViewPacket::encode,
                    PigmeeRemoteViewPacket::decode, PigmeeRemoteViewPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(id++, PigmeeDimensionViewPacket.class, PigmeeDimensionViewPacket::encode,
                    PigmeeDimensionViewPacket::decode, PigmeeDimensionViewPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(id++, PigmeeDimensionFramePacket.class, PigmeeDimensionFramePacket::encode,
                    PigmeeDimensionFramePacket::decode, PigmeeDimensionFramePacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(id++, PigmeeControlActionPacket.class, PigmeeControlActionPacket::encode,
                    PigmeeControlActionPacket::decode, PigmeeControlActionPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_SERVER));
            CHANNEL.registerMessage(id++, PigmeeMenuReplyPacket.class, PigmeeMenuReplyPacket::encode,
                    PigmeeMenuReplyPacket::decode, PigmeeMenuReplyPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(id++, PigmeeMenuStatePacket.class, PigmeeMenuStatePacket::encode,
                    PigmeeMenuStatePacket::decode, PigmeeMenuStatePacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(id++, PigmeeMenuClickPacket.class, PigmeeMenuClickPacket::encode,
                    PigmeeMenuClickPacket::decode, PigmeeMenuClickPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_SERVER));
            CHANNEL.registerMessage(id++, PigmeeControlInputPacket.class, PigmeeControlInputPacket::encode,
                    PigmeeControlInputPacket::decode, PigmeeControlInputPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_SERVER));
            CHANNEL.registerMessage(id++, PigmeeControlReadyPacket.class, PigmeeControlReadyPacket::encode,
                    PigmeeControlReadyPacket::decode, PigmeeControlReadyPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_SERVER));
            CHANNEL.registerMessage(id++, PigmeeControlStatePacket.class, PigmeeControlStatePacket::encode,
                    PigmeeControlStatePacket::decode, PigmeeControlStatePacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(id++, PigmeeIdentityPacket.class, PigmeeIdentityPacket::encode,
                    PigmeeIdentityPacket::decode, PigmeeIdentityPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(id++, PigmeeOverviewPacket.class, PigmeeOverviewPacket::encode,
                    PigmeeOverviewPacket::decode, PigmeeOverviewPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(id++, PigmeeOverviewActionPacket.class, PigmeeOverviewActionPacket::encode,
                    PigmeeOverviewActionPacket::decode, PigmeeOverviewActionPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_SERVER));
        }
        if (PigmeeCompat.hasAe2()) {
            CHANNEL.registerMessage(id++, PigmeeAssemblerAnimationPacket.class, PigmeeAssemblerAnimationPacket::encode,
                    PigmeeAssemblerAnimationPacket::decode, PigmeeAssemblerAnimationPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        }
        if (PigmeeCompat.hasLightningTech()) {
            CHANNEL.registerMessage(id++, RitualItemBurstPacket.class, RitualItemBurstPacket::encode,
                    RitualItemBurstPacket::decode, RitualItemBurstPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(id, OpenResearchNotePacket.class, OpenResearchNotePacket::encode,
                    OpenResearchNotePacket::decode, OpenResearchNotePacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        }
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    public static void sendToPlayer(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static void sendToAllPlayers(Object message) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), message);
    }

    public static void sendToPlayersNear(ServerLevel level, double x, double y, double z,
            double radius, Object message) {
        CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                x, y, z, radius, level.dimension())), message);
    }

    public static void sendToPlayersTrackingChunk(ServerLevel level, ChunkPos pos, Object message) {
        var chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        if (chunk != null) CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> chunk), message);
    }
}

package com.moakiee.pigmeecraft.story;

import com.moakiee.pigmeecraft.PigmeeCraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class StoryPackets {
    private StoryPackets() {}

    public record Move(Story.Action action, int index, int value) implements CustomPacketPayload {
        static final Type<Move> TYPE = new Type<>(PigmeeCraft.id("story_move"));
        static final StreamCodec<FriendlyByteBuf, Move> CODEC = StreamCodec.of(
                (b, v) -> { b.writeEnum(v.action); b.writeByte(v.index); b.writeByte(v.value); },
                b -> new Move(b.readEnum(Story.Action.class), b.readByte(), b.readByte()));
        @Override public Type<Move> type() { return TYPE; }
    }

    public enum Search { BIOME, STRUCTURE, TELEPORT }
    public record Request(Search search, String id) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(PigmeeCraft.id("world_search"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, v) -> { b.writeEnum(v.search); b.writeUtf(v.id, 256); },
                b -> new Request(b.readEnum(Search.class), b.readUtf(256)));
        @Override public Type<Request> type() { return TYPE; }
    }

    public enum View { BOOK, UPDATE, FINDER, RESULT, FIREWORK }
    public record Snapshot(View view, CompoundTag data) implements CustomPacketPayload {
        static final Type<Snapshot> TYPE = new Type<>(PigmeeCraft.id("story_view"));
        static final StreamCodec<FriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (b, v) -> { b.writeEnum(v.view); b.writeNbt(v.data); },
                b -> new Snapshot(b.readEnum(View.class), b.readNbt()));
        @Override public Type<Snapshot> type() { return TYPE; }
    }

    static void send(ServerPlayer player, View view, CompoundTag tag) {
        PacketDistributor.sendToPlayer(player, new Snapshot(view, tag));
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Move.TYPE, Move.CODEC, (packet, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) StoryServer.move(p, packet);
        }));
        registrar.playToServer(Request.TYPE, Request.CODEC, (packet, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) WorldFinder.handle(p, packet);
        }));
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (packet, ctx) -> ctx.enqueueWork(() ->
                com.moakiee.pigmeecraft.client.story.BookScreen.receive(packet)));
    }
}

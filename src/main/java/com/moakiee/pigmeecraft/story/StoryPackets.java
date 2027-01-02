package com.moakiee.pigmeecraft.story;

import com.moakiee.pigmeecraft.network.PigmeeNetwork;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;

public final class StoryPackets {
    private StoryPackets() {}

    public record Move(Story.Action action, int index, int value) {}
    public enum Search { BIOME, STRUCTURE, TELEPORT }
    public record Request(Search search, String id) {}
    public enum View { BOOK, UPDATE, FINDER, RESULT, FIREWORK }
    public record Snapshot(View view, CompoundTag data) {}

    static void send(ServerPlayer player, View view, CompoundTag tag) {
        PigmeeNetwork.sendToPlayer(player, new Snapshot(view, tag));
    }

    public static int register(SimpleChannel channel, int id) {
        channel.registerMessage(id++, Move.class,
                (v, b) -> { b.writeEnum(v.action); b.writeByte(v.index); b.writeByte(v.value); },
                b -> new Move(b.readEnum(Story.Action.class), b.readByte(), b.readByte()),
                (v, supplier) -> {
                    var ctx = supplier.get();
                    var player = ctx.getSender();
                    if (player != null) ctx.enqueueWork(() -> StoryServer.move(player, v));
                    ctx.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(id++, Request.class,
                (v, b) -> { b.writeEnum(v.search); b.writeUtf(v.id, 256); },
                b -> new Request(b.readEnum(Search.class), b.readUtf(256)),
                (v, supplier) -> {
                    var ctx = supplier.get();
                    var player = ctx.getSender();
                    if (player != null) ctx.enqueueWork(() -> WorldFinder.handle(player, v));
                    ctx.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(id++, Snapshot.class,
                (v, b) -> { b.writeEnum(v.view); b.writeNbt(v.data); },
                b -> new Snapshot(b.readEnum(View.class), b.readNbt()),
                (v, supplier) -> {
                    var ctx = supplier.get();
                    ctx.enqueueWork(() -> com.moakiee.pigmeecraft.client.story.BookScreen.receive(v));
                    ctx.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        return id;
    }
}

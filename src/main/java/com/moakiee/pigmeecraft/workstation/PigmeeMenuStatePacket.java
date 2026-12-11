package com.moakiee.pigmeecraft.workstation;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeMenuStatePacket(UUID token, UUID menuToken, boolean visible, int revision, int replySequence, int replyStatus, Component title,
        List<SlotView> slots, ItemStack carried) {
    public record SlotView(ItemStack stack, int inventoryIndex) {}
    public static final int MAX_SLOTS = 128;
    public static final int NONE = 0, ACCEPTED = 1, BUSY = 2, STALE = 3, REJECTED = 4;

    public PigmeeMenuStatePacket {
        if (revision < 0 || slots.size() > MAX_SLOTS || replySequence < -1 || replyStatus < NONE || replyStatus > REJECTED)
            throw new IllegalArgumentException("Invalid menu snapshot");
        slots = List.copyOf(slots);
    }

    public static void encode(PigmeeMenuStatePacket v, FriendlyByteBuf b) {
        b.writeUUID(v.token);
        b.writeUUID(v.menuToken);
        b.writeBoolean(v.visible);
        b.writeVarInt(v.revision);
        b.writeVarInt(v.replySequence);
        b.writeByte(v.replyStatus);
        b.writeComponent(v.title);
        b.writeVarInt(v.slots.size());
        for (var slot : v.slots) {
            b.writeItem(slot.stack);
            b.writeVarInt(slot.inventoryIndex);
        }
        b.writeItem(v.carried);
    }

    public static PigmeeMenuStatePacket decode(FriendlyByteBuf b) {
        var token = b.readUUID(); var menu = b.readUUID(); boolean visible = b.readBoolean(); int revision = b.readVarInt();
        int replySequence = b.readVarInt(), replyStatus = b.readUnsignedByte();
        if (revision < 0 || replySequence < -1 || replyStatus > REJECTED) throw new io.netty.handler.codec.DecoderException("Invalid Pigmee menu header");
        var title = b.readComponent(); int count = b.readVarInt();
        if (count < 0 || count > MAX_SLOTS) throw new io.netty.handler.codec.DecoderException("Invalid Pigmee menu size");
        var slots = new java.util.ArrayList<SlotView>(count);
        for (int i = 0; i < count; i++) slots.add(new SlotView(b.readItem(), b.readVarInt()));
        return new PigmeeMenuStatePacket(token, menu, visible, revision, replySequence, replyStatus, title, slots, b.readItem());
    }

    public static void handle(PigmeeMenuStatePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen.receiveMenu(packet)));
        context.setPacketHandled(true);
    }
}

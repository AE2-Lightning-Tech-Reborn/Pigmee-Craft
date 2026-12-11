package com.moakiee.pigmeecraft.workstation;

import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PigmeeMenuStatePacket(UUID token, UUID menuToken, boolean visible, int revision, int replySequence, int replyStatus, Component title,
        List<SlotView> slots, ItemStack carried) implements CustomPacketPayload {
    public record SlotView(ItemStack stack, int inventoryIndex) {}
    public static final int MAX_SLOTS = 128;
    public static final int NONE = 0, ACCEPTED = 1, BUSY = 2, STALE = 3, REJECTED = 4;
    public static final Type<PigmeeMenuStatePacket> TYPE = new Type<>(ResourceLocation.parse("pigmeecraft:pigmee_menu_state"));
    public PigmeeMenuStatePacket {
        if (revision < 0 || slots.size() > MAX_SLOTS || replySequence < -1 || replyStatus < NONE || replyStatus > REJECTED) throw new IllegalArgumentException("Invalid menu snapshot");
        slots = List.copyOf(slots);
    }
    public static final StreamCodec<RegistryFriendlyByteBuf, PigmeeMenuStatePacket> STREAM_CODEC = StreamCodec.ofMember(
            (v, b) -> {
                b.writeUUID(v.token); b.writeUUID(v.menuToken); b.writeBoolean(v.visible); b.writeVarInt(v.revision);
                b.writeVarInt(v.replySequence); b.writeByte(v.replyStatus);
                ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, v.title); b.writeVarInt(v.slots.size());
                for (var slot : v.slots) { ItemStack.OPTIONAL_STREAM_CODEC.encode(b, slot.stack); b.writeVarInt(slot.inventoryIndex); }
                ItemStack.OPTIONAL_STREAM_CODEC.encode(b, v.carried);
            }, b -> {
                var token = b.readUUID(); var menu = b.readUUID(); boolean visible = b.readBoolean(); int revision = b.readVarInt();
                int replySequence = b.readVarInt(), replyStatus = b.readUnsignedByte();
                if (revision < 0 || replySequence < -1 || replyStatus > REJECTED) throw new io.netty.handler.codec.DecoderException("Invalid Pigmee menu header");
                var title = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b); int count = b.readVarInt();
                if (count < 0 || count > MAX_SLOTS) throw new io.netty.handler.codec.DecoderException("Invalid Pigmee menu size");
                var slots = new java.util.ArrayList<SlotView>(count);
                for (int i = 0; i < count; i++) slots.add(new SlotView(ItemStack.OPTIONAL_STREAM_CODEC.decode(b), b.readVarInt()));
                return new PigmeeMenuStatePacket(token, menu, visible, revision, replySequence, replyStatus, title, slots, ItemStack.OPTIONAL_STREAM_CODEC.decode(b));
            });
    @Override public Type<PigmeeMenuStatePacket> type() { return TYPE; }
    public static void handle(PigmeeMenuStatePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen.receiveMenu(packet));
    }
}

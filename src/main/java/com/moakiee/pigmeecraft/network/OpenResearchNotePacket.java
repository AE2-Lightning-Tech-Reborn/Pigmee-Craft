package com.moakiee.pigmeecraft.network;

import java.util.function.Supplier;

import com.moakiee.pigmeecraft.client.ResearchNoteScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record OpenResearchNotePacket(ItemStack book) {
    public static void encode(OpenResearchNotePacket packet, FriendlyByteBuf buffer) {
        buffer.writeItem(packet.book);
    }

    public static OpenResearchNotePacket decode(FriendlyByteBuf buffer) {
        return new OpenResearchNotePacket(buffer.readItem());
    }

    public static void handle(OpenResearchNotePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ResearchNoteScreen.open(packet.book)));
        context.setPacketHandled(true);
    }
}

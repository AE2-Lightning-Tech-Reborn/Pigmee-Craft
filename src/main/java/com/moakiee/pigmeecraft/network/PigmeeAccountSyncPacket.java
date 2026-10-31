package com.moakiee.pigmeecraft.network;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Decimal strings preserve unlimited item counts across the network without long/int truncation. */
public record PigmeeAccountSyncPacket(int menuId, String principalUnits, String balanceUnits,
        int rate, boolean discardDust, ItemStack item, FluidStack fluid) implements CustomPacketPayload {
    public static final Type<PigmeeAccountSyncPacket> TYPE = new Type<>(PigmeeCraft.id("pigmee_account"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PigmeeAccountSyncPacket> STREAM_CODEC =
            StreamCodec.ofMember(PigmeeAccountSyncPacket::write, PigmeeAccountSyncPacket::read);
    public static PigmeeAccountSyncPacket empty(int id) {
        return new PigmeeAccountSyncPacket(id, "0", "0", 0, false, ItemStack.EMPTY, FluidStack.EMPTY);
    }
    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(menuId);
        buffer.writeUtf(principalUnits);
        buffer.writeUtf(balanceUnits);
        buffer.writeVarInt(rate);
        buffer.writeBoolean(discardDust);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, item);
        FluidStack.OPTIONAL_STREAM_CODEC.encode(buffer, fluid);
    }
    private static PigmeeAccountSyncPacket read(RegistryFriendlyByteBuf buffer) {
        return new PigmeeAccountSyncPacket(buffer.readVarInt(), buffer.readUtf(), buffer.readUtf(),
                buffer.readVarInt(), buffer.readBoolean(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer),
                FluidStack.OPTIONAL_STREAM_CODEC.decode(buffer));
    }
    public boolean sameValues(PigmeeAccountSyncPacket other) {
        return other != null && principalUnits.equals(other.principalUnits) && balanceUnits.equals(other.balanceUnits)
                && rate == other.rate && discardDust == other.discardDust
                && ItemStack.matches(item, other.item) && FluidStack.matches(fluid, other.fluid);
    }
    public static void handle(PigmeeAccountSyncPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof PigmeeBankMenu menu && menu.containerId == packet.menuId) {
                menu.acceptSnapshot(packet);
            }
        });
    }
    @Override public Type<PigmeeAccountSyncPacket> type() { return TYPE; }
}

package com.moakiee.pigmeecraft.network;

import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeAccountSyncPacket(int menuId, String principalUnits, String balanceUnits,
        int rate, boolean discardDust, ItemStack item, FluidStack fluid) {
    public static PigmeeAccountSyncPacket empty(int id) {
        return new PigmeeAccountSyncPacket(id, "0", "0", 0, false, ItemStack.EMPTY, FluidStack.EMPTY);
    }

    public static void encode(PigmeeAccountSyncPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.menuId);
        buffer.writeUtf(packet.principalUnits);
        buffer.writeUtf(packet.balanceUnits);
        buffer.writeVarInt(packet.rate);
        buffer.writeBoolean(packet.discardDust);
        buffer.writeItem(packet.item);
        packet.fluid.writeToPacket(buffer);
    }

    public static PigmeeAccountSyncPacket decode(FriendlyByteBuf buffer) {
        return new PigmeeAccountSyncPacket(buffer.readVarInt(), buffer.readUtf(), buffer.readUtf(),
                buffer.readVarInt(), buffer.readBoolean(), buffer.readItem(), FluidStack.readFromPacket(buffer));
    }

    public boolean sameValues(PigmeeAccountSyncPacket other) {
        return other != null && principalUnits.equals(other.principalUnits) && balanceUnits.equals(other.balanceUnits)
                && rate == other.rate && discardDust == other.discardDust
                && ItemStack.matches(item, other.item) && fluid.isFluidEqual(other.fluid)
                && fluid.getAmount() == other.fluid.getAmount();
    }

    public static void handle(PigmeeAccountSyncPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            var player = Minecraft.getInstance().player;
            if (player != null && player.containerMenu instanceof PigmeeBankMenu menu
                    && menu.containerId == packet.menuId) menu.acceptSnapshot(packet);
        }));
        context.setPacketHandled(true);
    }
}

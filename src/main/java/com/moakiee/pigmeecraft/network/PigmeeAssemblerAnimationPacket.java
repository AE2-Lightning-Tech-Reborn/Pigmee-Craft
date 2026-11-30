package com.moakiee.pigmeecraft.network;

import appeng.client.render.crafting.AssemblerAnimationStatus;
import com.moakiee.pigmeecraft.blockentity.PigmeeMolecularAssemblerBlockEntity;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeAssemblerAnimationPacket(BlockPos pos, byte speed, ItemStack output) {
    public static void encode(PigmeeAssemblerAnimationPacket packet, FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeByte(packet.speed);
        buffer.writeItem(packet.output);
    }

    public static PigmeeAssemblerAnimationPacket decode(FriendlyByteBuf buffer) {
        return new PigmeeAssemblerAnimationPacket(buffer.readBlockPos(), buffer.readByte(), buffer.readItem());
    }

    public static void handle(PigmeeAssemblerAnimationPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            var player = Minecraft.getInstance().player;
            var blockEntity = player == null ? null : player.level().getBlockEntity(packet.pos);
            if (blockEntity instanceof PigmeeMolecularAssemblerBlockEntity assembler) {
                assembler.setAnimationStatus(new AssemblerAnimationStatus(packet.speed, packet.output));
            }
        }));
        context.setPacketHandled(true);
    }
}

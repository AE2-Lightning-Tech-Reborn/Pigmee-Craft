package com.moakiee.pigmeecraft.workstation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeControlStatePacket(UUID actor, UUID token, boolean active, boolean opening,
        float health, int food, float yaw, float pitch, int selected, List<ItemStack> hotbar,
        String actionResult) {
    public static void encode(PigmeeControlStatePacket packet, FriendlyByteBuf buffer) {
        buffer.writeUUID(packet.actor);
        buffer.writeUUID(packet.token);
        buffer.writeBoolean(packet.active);
        buffer.writeBoolean(packet.opening);
        buffer.writeFloat(packet.health);
        buffer.writeVarInt(packet.food);
        buffer.writeFloat(packet.yaw);
        buffer.writeFloat(packet.pitch);
        buffer.writeVarInt(packet.selected);
        for (int i = 0; i < 9; i++) buffer.writeItem(packet.hotbar.get(i));
        buffer.writeUtf(packet.actionResult, 64);
    }

    public static PigmeeControlStatePacket decode(FriendlyByteBuf buffer) {
        UUID actor = buffer.readUUID();
        UUID token = buffer.readUUID();
        boolean active = buffer.readBoolean();
        boolean opening = buffer.readBoolean();
        float health = buffer.readFloat();
        int food = buffer.readVarInt();
        float yaw = buffer.readFloat();
        float pitch = buffer.readFloat();
        int selected = buffer.readVarInt();
        List<ItemStack> hotbar = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) hotbar.add(buffer.readItem());
        return new PigmeeControlStatePacket(actor, token, active, opening, health, food, yaw, pitch,
                selected, hotbar, buffer.readUtf(64));
    }

    static PigmeeControlStatePacket of(PigmeeControlLeases.Lease lease, boolean active) {
        return new PigmeeControlStatePacket(lease.actor.getUUID(), lease.token, active, false,
                lease.actor.getHealth(), lease.actor.getFoodData().getFoodLevel(), lease.actor.getYRot(),
                lease.actor.getXRot(), lease.actor.getInventory().selected, hotbar(lease.actor), lease.actionResult);
    }

    static PigmeeControlStatePacket opening(PigmeeControlLeases.Lease lease) {
        return new PigmeeControlStatePacket(lease.actor.getUUID(), lease.token, true, true,
                lease.actor.getHealth(), lease.actor.getFoodData().getFoodLevel(), lease.actor.getYRot(),
                lease.actor.getXRot(), lease.actor.getInventory().selected, hotbar(lease.actor), lease.actionResult);
    }

    private static List<ItemStack> hotbar(PigmeeServerPlayer actor) {
        return java.util.stream.IntStream.range(0, 9)
                .mapToObj(i -> actor.getInventory().getItem(i).copy()).toList();
    }

    public static void handle(PigmeeControlStatePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen.receive(packet)));
        context.setPacketHandled(true);
    }
}

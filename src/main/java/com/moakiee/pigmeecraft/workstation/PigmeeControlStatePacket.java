package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeControlStatePacket(UUID actor, UUID token, boolean active, boolean opening, float health, int food, float yaw, float pitch, boolean noPhysics, int selected, java.util.List<net.minecraft.world.item.ItemStack> inventory, PigmeeRenderState render, String actionResult) {
    public PigmeeControlStatePacket {
        if (inventory.size() != 41 && !inventory.isEmpty() || opening && inventory.size() != 41 || selected < 0 || selected > 8)
            throw new IllegalArgumentException("Invalid actor render inventory");
        java.util.Objects.requireNonNull(render, "render state");
        inventory = java.util.List.copyOf(inventory);
    }

    public java.util.List<net.minecraft.world.item.ItemStack> hotbar() {
        return inventory.isEmpty() ? java.util.List.of() : inventory.subList(0, 9);
    }

    public PigmeeControlStatePacket withInventory(java.util.List<net.minecraft.world.item.ItemStack> stacks) {
        return new PigmeeControlStatePacket(actor, token, active, opening, health, food, yaw, pitch, noPhysics, selected, stacks, render, actionResult);
    }

    public static void encode(PigmeeControlStatePacket v, FriendlyByteBuf b) {
        b.writeUUID(v.actor);
        b.writeUUID(v.token);
        b.writeBoolean(v.active);
        b.writeBoolean(v.opening);
        b.writeFloat(v.health);
        b.writeVarInt(v.food);
        b.writeFloat(v.yaw);
        b.writeFloat(v.pitch);
        b.writeBoolean(v.noPhysics);
        b.writeVarInt(v.selected);
        PigmeeRenderState.encode(v.render, b);
        b.writeBoolean(!v.inventory.isEmpty());
        for (var stack : v.inventory) b.writeItem(stack);
        b.writeUtf(v.actionResult, 64);
    }

    public static PigmeeControlStatePacket decode(FriendlyByteBuf b) {
        var actor = b.readUUID(); var token = b.readUUID(); boolean active = b.readBoolean(), opening = b.readBoolean();
        float health = b.readFloat(); int food = b.readVarInt(); float yaw = b.readFloat(), pitch = b.readFloat();
        boolean noPhysics = b.readBoolean(); int selected = b.readVarInt();
        if (selected < 0 || selected > 8) throw new io.netty.handler.codec.DecoderException("Invalid Pigmee selected slot");
        var render = PigmeeRenderState.decode(b);
        var inventory = new java.util.ArrayList<net.minecraft.world.item.ItemStack>(41);
        if (b.readBoolean()) for (int i = 0; i < 41; i++) inventory.add(b.readItem());
        return new PigmeeControlStatePacket(actor, token, active, opening, health, food, yaw, pitch, noPhysics, selected, inventory, render, b.readUtf(64));
    }

    static PigmeeControlStatePacket of(PigmeeControlLeases.Lease lease, boolean active) {
        return of(lease, active, true);
    }

    static PigmeeControlStatePacket of(PigmeeControlLeases.Lease lease, boolean active, boolean includeInventory) {
        return new PigmeeControlStatePacket(lease.actor.getUUID(), lease.token, active, false, lease.actor.getHealth(),
                lease.actor.getFoodData().getFoodLevel(), lease.actor.getYRot(), lease.actor.getXRot(),
                lease.actor.noPhysics || PigmeePhaseFlight.active(lease.actor), lease.actor.getInventory().selected,
                includeInventory ? inventory(lease.actor) : java.util.List.of(), PigmeeRenderState.of(lease.actor), lease.actionResult);
    }

    static PigmeeControlStatePacket opening(PigmeeControlLeases.Lease lease) {
        return new PigmeeControlStatePacket(lease.actor.getUUID(), lease.token, true, true, lease.actor.getHealth(),
                lease.actor.getFoodData().getFoodLevel(), lease.actor.getYRot(), lease.actor.getXRot(),
                lease.actor.noPhysics || PigmeePhaseFlight.active(lease.actor), lease.actor.getInventory().selected,
                inventory(lease.actor), PigmeeRenderState.of(lease.actor), lease.actionResult);
    }

    private static java.util.List<net.minecraft.world.item.ItemStack> inventory(PigmeeServerPlayer actor) {
        return java.util.stream.IntStream.range(0, 41).mapToObj(i -> actor.getInventory().getItem(i).copy()).toList();
    }

    public static void handle(PigmeeControlStatePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen.receive(packet)));
        context.setPacketHandled(true);
    }
}

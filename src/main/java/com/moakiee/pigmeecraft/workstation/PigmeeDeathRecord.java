package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** One terminal event per actor identity; never replayed as a broadcast on load. */
public record PigmeeDeathRecord(UUID eventId, UUID actorId, UUID ownerId, PigmeeVariant variant,
        Identifier dimension, Vec3 exactPosition, Component name, String ownerName,
        Component reason, long gameTime) {
    public BlockPos position() { return BlockPos.containing(exactPosition); }

    CompoundTag save(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.store("Event", net.minecraft.core.UUIDUtil.CODEC, eventId);
        tag.store("Actor", net.minecraft.core.UUIDUtil.CODEC, actorId);
        tag.store("Owner", net.minecraft.core.UUIDUtil.CODEC, ownerId);
        tag.putString("Variant", variant.name());
        tag.putString("Dimension", dimension.toString());
        tag.putDouble("X", exactPosition.x); tag.putDouble("Y", exactPosition.y); tag.putDouble("Z", exactPosition.z);
        tag.putInt("ComponentFormat", 1);
        tag.store("Name", net.minecraft.network.chat.ComponentSerialization.CODEC,
                registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), name);
        tag.putString("OwnerName", ownerName);
        tag.store("Reason", net.minecraft.network.chat.ComponentSerialization.CODEC,
                registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), reason);
        tag.putLong("Time", gameTime);
        return tag;
    }

    static PigmeeDeathRecord load(CompoundTag tag, HolderLookup.Provider registries) {
        var name = readComponent(tag, "Name", registries);
        var reason = readComponent(tag, "Reason", registries);
        if (name == null || reason == null || !tag.getString("OwnerName").isPresent()
                || !tag.getLong("Time").isPresent()) throw new IllegalArgumentException("Malformed death record");
        for (String axis : new String[] {"X", "Y", "Z"}) {
            if (!tag.getDouble(axis).isPresent() || !Double.isFinite(tag.getDoubleOr(axis, 0D))) {
                throw new IllegalArgumentException("Malformed death position");
            }
        }
        return new PigmeeDeathRecord(tag.read("Event", net.minecraft.core.UUIDUtil.CODEC).orElseThrow(), tag.read("Actor", net.minecraft.core.UUIDUtil.CODEC).orElseThrow(), tag.read("Owner", net.minecraft.core.UUIDUtil.CODEC).orElseThrow(),
                PigmeeVariant.valueOf(tag.getStringOr("Variant", "")), Identifier.parse(tag.getStringOr("Dimension", "")),
                new Vec3(tag.getDoubleOr("X", 0D), tag.getDoubleOr("Y", 0D), tag.getDoubleOr("Z", 0D)),
                name, tag.getStringOr("OwnerName", ""), reason, tag.getLongOr("Time", 0L));
    }

    public Component message() {
        var pos = position();
        return Component.translatable("message.pigmeecraft.pigmee_death", ownerName, name, dimension.toString(),
                pos.getX(), pos.getY(), pos.getZ(), reason);
    }

    private static Component readComponent(CompoundTag tag, String key, HolderLookup.Provider registries) {
        if (tag.getIntOr("ComponentFormat", 0) == 1) {
            return tag.read(key, net.minecraft.network.chat.ComponentSerialization.CODEC,
                    registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE)).orElseThrow();
        }
        return net.minecraft.network.chat.ComponentSerialization.CODEC.parse(
                registries.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),
                com.google.gson.JsonParser.parseString(tag.getStringOr(key, ""))).getOrThrow();
    }
}

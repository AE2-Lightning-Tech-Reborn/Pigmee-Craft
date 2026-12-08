package com.moakiee.pigmeecraft.workstation;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** Immutable server values for rendering; never applied to the controller. */
public record PigmeeRenderState(int abilities, float flyingSpeed, float walkingSpeed, float saturation, float exhaustion,
        int experienceLevel, int totalExperience, float experienceProgress, int enchantmentSeed, float absorption) {
    public PigmeeRenderState {
        if ((abilities & ~31) != 0) throw new IllegalArgumentException("Unknown render ability flags");
    }
    public static final StreamCodec<RegistryFriendlyByteBuf, PigmeeRenderState> STREAM_CODEC = StreamCodec.ofMember(
            (v, b) -> { b.writeByte(v.abilities); b.writeFloat(v.flyingSpeed); b.writeFloat(v.walkingSpeed); b.writeFloat(v.saturation); b.writeFloat(v.exhaustion);
                b.writeVarInt(v.experienceLevel); b.writeVarInt(v.totalExperience); b.writeFloat(v.experienceProgress); b.writeInt(v.enchantmentSeed); b.writeFloat(v.absorption); },
            b -> {
                int flags = b.readUnsignedByte(); if ((flags & ~31) != 0) throw new io.netty.handler.codec.DecoderException("Unknown Pigmee ability flags");
                return new PigmeeRenderState(flags, b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readVarInt(), b.readFloat(), b.readInt(), b.readFloat());
            });
    static PigmeeRenderState of(PigmeeServerPlayer actor) {
        var a = actor.getAbilities(); var food = actor.getFoodData();
        int flags = (a.invulnerable ? 1 : 0) | (a.flying ? 2 : 0) | (a.mayfly ? 4 : 0) | (a.instabuild ? 8 : 0) | (a.mayBuild ? 16 : 0);
        return new PigmeeRenderState(flags, a.getFlyingSpeed(), a.getWalkingSpeed(), food.getSaturationLevel(), food.getExhaustionLevel(),
                actor.experienceLevel, actor.totalExperience, actor.experienceProgress, actor.getEnchantmentSeed(), actor.getAbsorptionAmount());
    }
}

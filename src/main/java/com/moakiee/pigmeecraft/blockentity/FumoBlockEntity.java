package com.moakiee.pigmeecraft.blockentity;

import com.moakiee.pigmeecraft.item.PigmeeEquipment;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Nameable;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;

public class FumoBlockEntity extends BlockEntity implements Nameable {

    public static final float SPIN_DEGREES_PER_TICK = 6.0F;

    private static final String TAG_SPINNING = "Spinning";
    private static final String TAG_ANVIL_PIGMEE = "AnvilPigmeeData";
    public static final String TAG_WORKSTATION_SOURCE_ID = "WorkstationSourceId";
    private java.util.UUID workstationSourceId = java.util.UUID.randomUUID();
    @Nullable private Tag malformedWorkstationSourceId;

    /** Set while the renderer, rather than the chunk mesh, draws this Pigmee. */
    public static final ModelProperty<Boolean> ANIMATED = new ModelProperty<>();
    private static final ModelData ANIMATED_DATA = ModelData.builder().with(ANIMATED, true).build();
    private static final ModelData STATIC_DATA = ModelData.builder().with(ANIMATED, false).build();

    @Nullable
    private Component customName;
    @Nullable
    private CompoundTag anvilPigmeeData;
    private boolean rainbowName;

    private boolean spinning;
    private float yRot;
    private float prevYRot;

    public FumoBlockEntity(BlockPos pos, BlockState state) {
        super(PigmeeBlockEntities.FUMO.get(), pos, state);
    }

    @Override
    public Component getName() {
        return customName != null ? customName : getBlockState().getBlock().getName();
    }

    @Override
    @Nullable
    public Component getCustomName() {
        return customName;
    }

    public void setCustomName(@Nullable Component name) {
        customName = name;
        rainbowName = PigmeeEquipment.matchesRainbowName(name);
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public void storeAnvilPigmee(ItemStack stack) {
        anvilPigmeeData = stack.hasTag() ? stack.getTag().copy() : null;
        setCustomName(stack.hasCustomHoverName() ? stack.getHoverName() : null);
    }

    public void restoreAnvilPigmee(ItemStack stack) {
        if (anvilPigmeeData != null) stack.setTag(anvilPigmeeData.copy());
        if (customName != null) stack.setHoverName(customName);
    }

    public boolean isSpinning() {
        return spinning;
    }

    /** Identifies this placed source across saves, independently of later placements. */
    public java.util.UUID workstationSourceId() {
        if (malformedWorkstationSourceId != null) throw new IllegalStateException("Unreadable Fumo workstation source identity");
        return workstationSourceId;
    }

    /** Spinning and the jeb_ colour cycle change every frame, so they cannot be meshed. */
    public boolean isAnimated() {
        return spinning || rainbowName && getBlockState().is(PigmeeFumos.PIGMEE_FUMO.get());
    }

    @Override
    public ModelData getModelData() {
        return isAnimated() ? ANIMATED_DATA : STATIC_DATA;
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        boolean wasAnimated = isAnimated();
        super.onDataPacket(connection, packet);
        if (level != null && wasAnimated != isAnimated()) {
            // Rebuild the section on the main thread so the mesh and renderer swap in the same frame.
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    public float getRenderYRot(float partialTick) {
        return prevYRot + (yRot - prevYRot) * partialTick;
    }

    public void toggleSpinning() {
        spinning = !spinning;
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, FumoBlockEntity be) {
        be.prevYRot = be.yRot;
        if (be.spinning) {
            be.yRot += SPIN_DEGREES_PER_TICK;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (anvilPigmeeData != null) tag.put(TAG_ANVIL_PIGMEE, anvilPigmeeData.copy());
        if (customName != null) tag.putString("CustomName", Component.Serializer.toJson(customName));
        tag.putBoolean(TAG_SPINNING, spinning);
        if (malformedWorkstationSourceId != null) tag.put(TAG_WORKSTATION_SOURCE_ID, malformedWorkstationSourceId.copy());
        else tag.putUUID(TAG_WORKSTATION_SOURCE_ID, workstationSourceId);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        anvilPigmeeData = tag.contains(TAG_ANVIL_PIGMEE, Tag.TAG_COMPOUND)
                ? tag.getCompound(TAG_ANVIL_PIGMEE).copy() : null;
        customName = tag.contains("CustomName", 8) ? Component.Serializer.fromJson(tag.getString("CustomName")) : null;
        rainbowName = PigmeeEquipment.matchesRainbowName(customName);
        spinning = tag.getBoolean(TAG_SPINNING);
        malformedWorkstationSourceId = null;
        if (tag.hasUUID(TAG_WORKSTATION_SOURCE_ID)) workstationSourceId = tag.getUUID(TAG_WORKSTATION_SOURCE_ID);
        else if (tag.contains(TAG_WORKSTATION_SOURCE_ID)) malformedWorkstationSourceId = tag.get(TAG_WORKSTATION_SOURCE_ID).copy();
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        if (customName != null) tag.putString("CustomName", Component.Serializer.toJson(customName));
        tag.putBoolean(TAG_SPINNING, spinning);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

package com.moakiee.pigmeecraft.blockentity;

import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import com.moakiee.pigmeecraft.util.PigmeeValueIo;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class PigmeeDimensionBlockEntity extends BlockEntity {
    private int dimensionId;
    private UUID placer;

    public PigmeeDimensionBlockEntity(BlockPos pos, BlockState state) {
        super(PigmeeBlockEntities.PIGMEE_DIMENSION.get(), pos, state);
    }

    public int dimensionId() { return dimensionId; }
    public UUID placer() { return placer; }
    public void setPlacer(UUID placer) { this.placer = placer; setChanged(); }
    public void bind(int id) {
        dimensionId = Math.max(0, id);
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        var tag = PigmeeValueIo.writableTag(output);
        tag.putInt("DimensionId", dimensionId);
        if (placer != null) tag.store("Placer", UUIDUtil.CODEC, placer);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        var tag = PigmeeValueIo.readableTag(input);
        dimensionId = Math.max(0, tag.getIntOr("DimensionId", 0));
        placer = tag.read("Placer", UUIDUtil.CODEC).orElse(null);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}

package com.moakiee.pigmeecraft.mixin.core.migration;

import com.moakiee.pigmeecraft.block.FumoBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** LT's other dolls still own ae2lt:fumo: migrate only blocks now owned by Pigmee Craft. */
@Mixin(BlockEntity.class)
public abstract class LegacyFumoBlockEntityMixin {
    @ModifyVariable(method = "loadStatic", at = @At("HEAD"), argsOnly = true)
    private static CompoundTag pigmeecraft$migrateDoll(CompoundTag data, BlockPos pos,
            BlockState state, CompoundTag original, HolderLookup.Provider registries) {
        if (state.getBlock() instanceof FumoBlock && data.getString("id").equals("ae2lt:fumo")) {
            data = data.copy();
            data.putString("id", "pigmeecraft:fumo");
        }
        return data;
    }
}

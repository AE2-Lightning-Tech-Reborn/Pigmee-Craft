package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilCraftRuntime;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeBlock;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import dev.dubhe.anvilcraft.entity.RailgunAnvilEntity;
import dev.dubhe.anvilcraft.item.weapon.AnvilRailgunItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AnvilRailgunItem.class, remap = false)
abstract class AnvilRailgunItemMixin {
    @Inject(method = "isValidAnvil", at = @At("HEAD"), cancellable = true)
    private static void pigmeecraft$acceptPigmeeAmmo(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (PigmeeStackData.is(stack, Variant.TRANSCENDENT)) cir.setReturnValue(true);
    }

    @WrapOperation(method = "fire", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/BlockItem;getBlock()Lnet/minecraft/world/level/block/Block;"))
    private Block pigmeecraft$captureAmmo(BlockItem item, Operation<Block> original,
            @Local(ordinal = 1) ItemStack ammo, @Share("pigmeeAmmo") LocalRef<ItemStack> saved) {
        if (PigmeeStackData.is(ammo, Variant.TRANSCENDENT)) saved.set(ammo.copyWithCount(1));
        return original.call(item);
    }

    @WrapOperation(method = "fire", at = @At(value = "INVOKE",
            target = "Ldev/dubhe/anvilcraft/entity/RailgunAnvilEntity;create(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/item/ItemStack;ZZII)Ldev/dubhe/anvilcraft/entity/RailgunAnvilEntity;"))
    private RailgunAnvilEntity pigmeecraft$preserveShot(Level level, LivingEntity owner, BlockState state,
            ItemStack weapon, boolean ghost, boolean loyalty, int pierce, int knockback,
            Operation<RailgunAnvilEntity> original, @Share("pigmeeAmmo") LocalRef<ItemStack> saved) {
        ItemStack ammo = saved.get();
        if (ammo == null || !(state.getBlock() instanceof AnvilPigmeeBlock block)) {
            return original.call(level, owner, state, weapon, ghost, loyalty, pierce, knockback);
        }
        // Creative shots are ghosts because the railgun keeps their ammunition.
        boolean creative = owner instanceof Player player && player.hasInfiniteMaterials();
        RailgunAnvilEntity shot = original.call(level, owner, block.projectileState(ammo), weapon,
                ghost || creative, loyalty && !creative, pierce, knockback);
        AnvilCraftRuntime.prepareShot(shot, ammo);
        return shot;
    }

    @WrapOperation(method = "fire", at = @At(value = "INVOKE",
            target = "Ldev/dubhe/anvilcraft/entity/RailgunAnvilEntity;setLoyalty(Z)V"))
    private void pigmeecraft$noGhostReturn(RailgunAnvilEntity shot, boolean loyalty, Operation<Void> original) {
        original.call(shot, loyalty && !RailgunAnvilEntity.isGhost(shot));
    }
}

package com.moakiee.pigmeecraft.mixin.ae2;

import appeng.api.networking.energy.IEnergySource;
import appeng.api.storage.ITerminalHost;
import appeng.menu.me.common.MEStorageMenu;
import com.moakiee.pigmeecraft.blockentity.PigmeeSynthesisStationBlockEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MEStorageMenu.class, remap = false)
public abstract class PigmeeStationPowerSourceMixin {
    @Shadow @Final @Mutable
    protected IEnergySource powerSource;

    @Inject(method = "<init>(Lnet/minecraft/world/inventory/MenuType;ILnet/minecraft/world/entity/player/Inventory;Lappeng/api/storage/ITerminalHost;Z)V",
            at = @At("RETURN"))
    private void pigmeecraft$useStationPower(MenuType<?> type, int id, Inventory inventory,
            ITerminalHost terminal, boolean bindInventory, CallbackInfo callback) {
        if (terminal instanceof PigmeeSynthesisStationBlockEntity station) {
            powerSource = station;
        }
    }
}

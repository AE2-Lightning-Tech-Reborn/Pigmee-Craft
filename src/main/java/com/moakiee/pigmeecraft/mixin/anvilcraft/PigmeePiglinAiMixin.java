package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PiglinAi.class)
abstract class PigmeePiglinAiMixin {
    @Inject(method = "wantsToPickup", at = @At("HEAD"), cancellable = true)
    private static void pigmeecraft$wantEmberPigmee(Piglin piglin, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (PigmeeStackData.is(stack, Variant.EMBER)) {
            cir.setReturnValue(!PigmeeStackData.is(piglin.getItemBySlot(EquipmentSlot.HEAD), Variant.EMBER));
        }
    }

    @Inject(method = "pickUpItem", at = @At("HEAD"), cancellable = true)
    private static void pigmeecraft$wearEmberPigmee(net.minecraft.server.level.ServerLevel level, Piglin piglin, ItemEntity item, CallbackInfo ci) {
        if (!PigmeeStackData.is(item.getItem(), Variant.EMBER)) return;
        ItemStack previous = piglin.getItemBySlot(EquipmentSlot.HEAD);
        if (!PigmeeStackData.is(previous, Variant.EMBER)) {
            piglin.onItemPickup(item);
            piglin.take(item, 1);
            if (!previous.isEmpty()) piglin.dropPreservedEquipment(level, stack -> stack == previous);
            piglin.setItemSlot(EquipmentSlot.HEAD, item.getItem().split(1));
            piglin.setGuaranteedDrop(EquipmentSlot.HEAD);
            if (item.getItem().isEmpty()) item.discard();
            piglin.getBrain().eraseMemory(MemoryModuleType.ADMIRING_ITEM);
            piglin.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        }
        ci.cancel();
    }
}

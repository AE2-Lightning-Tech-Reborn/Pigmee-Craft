package com.moakiee.pigmeecraft.integration.anvilcraft;

import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import dev.dubhe.anvilcraft.entity.RailgunAnvilEntity;
import dev.dubhe.anvilcraft.init.item.ModComponents;
import dev.dubhe.anvilcraft.item.property.component.Eternal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

public final class AnvilCraftRuntime {
    public static void addEternalComponent(ModifyDefaultComponentsEvent event) {
        event.modify(
                AnvilPigmees.item(Variant.TRANSCENDENT),
                (components, registries, key) -> components.set(ModComponents.ETERNAL, Eternal.DEFAULT)
        );
    }

    public static void throwPigmee(ServerLevel level, Player player, ItemStack stack) {
        boolean creative = player.hasInfiniteMaterials();
        var block = AnvilPigmees.block(Variant.TRANSCENDENT);
        var projectile = RailgunAnvilEntity.create(level, player, block.projectileState(stack), ItemStack.EMPTY,
                creative, false, 0, 0);
        prepareShot(projectile, stack);
        projectile.setDeltaMovement(player.getLookAngle().scale(1.5));
        if (level.addFreshEntity(projectile)) {
            if (!creative) stack.shrink(1);
            level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS);
        }
    }

    public static void prepareShot(FallingBlockEntity projectile, ItemStack stack) {
        PigmeeStackData.storeProjectile(projectile, stack);
        var pigmee = new FumoBlockEntity(projectile.blockPosition(), projectile.getBlockState());
        pigmee.applyComponentsFromItemStack(stack);
        projectile.blockData = pigmee.saveWithoutMetadata(projectile.level().registryAccess());
    }
}

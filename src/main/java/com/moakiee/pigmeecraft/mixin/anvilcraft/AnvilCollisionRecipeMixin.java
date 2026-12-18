package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.PigmeeCraft;
import dev.dubhe.anvilcraft.api.event.AnvilEvent;
import dev.dubhe.anvilcraft.event.FallingBlockCollisionEventListener;
import dev.dubhe.anvilcraft.recipe.anvil.collision.AnvilCollisionCraftRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FallingBlockCollisionEventListener.class, remap = false)
abstract class AnvilCollisionRecipeMixin {
    @WrapOperation(method = "executeRecipe", at = @At(value = "INVOKE",
            target = "Ldev/dubhe/anvilcraft/event/FallingBlockCollisionEventListener;removeBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"))
    private static void pigmeecraft$consumeAlloy(Level level, BlockPos pos, Operation<Void> original,
            AnvilEvent.CollisionBlock event, RecipeHolder<AnvilCollisionCraftRecipe> recipe,
            net.minecraft.server.level.ServerLevel recipeLevel, BlockPos recipePos, Vec3 impact) {
        // The alloy block is collision-immune in AnvilCraft, so this recipe consumes it explicitly.
        if (recipe.id().identifier().equals(PigmeeCraft.id("anvilcraft/transcendent_pigmee_collision"))) {
            level.removeBlock(pos, false);
        } else {
            original.call(level, pos);
        }
    }
}

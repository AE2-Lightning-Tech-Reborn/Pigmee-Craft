package com.moakiee.pigmeecraft.integration.anvilcraft;

import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.mixin.core.anvilcraft.PigmeeFallingBlockInvoker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

public final class AnvilCraftRuntime {
    private static final String THROWER = "pigmeecraft:thrower";
    private static final String HIT_ENTITY = "pigmeecraft:hit_entity";

    public static void throwPigmee(ServerLevel level, Player player, ItemStack stack) {
        var state = AnvilPigmees.block(Variant.TRANSCENDENT).projectileState(stack);
        Vec3 aim = player.getLookAngle();
        Vec3 start = player.getEyePosition().add(aim.scale(0.35));
        var projectile = PigmeeFallingBlockInvoker.pigmeecraft$create(level, start.x, start.y - 0.3, start.z, state);
        projectile.getPersistentData().putUUID(THROWER, player.getUUID());
        PigmeeStackData.storeProjectile(projectile, stack);
        var fumo = new FumoBlockEntity(projectile.blockPosition(), state);
        fumo.storeAnvilPigmee(stack);
        projectile.blockData = fumo.saveWithoutMetadata();
        projectile.setDeltaMovement(aim.scale(1.5));
        if (player.isCreative()) {
            projectile.dropItem = false;
            projectile.disableDrop();
        }
        if (level.addFreshEntity(projectile)) {
            if (!player.isCreative()) stack.shrink(1);
            level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    public static void checkProjectileHit(FallingBlockEntity projectile, Vec3 motion) {
        var data = projectile.getPersistentData();
        if (!(projectile.level() instanceof ServerLevel level) || !data.hasUUID(THROWER)
                || data.getBoolean(HIT_ENTITY)) return;
        var thrower = data.getUUID(THROWER);
        Vec3 start = projectile.getBoundingBox().getCenter();
        Vec3 end = level.clip(new ClipContext(start, start.add(motion), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, projectile)).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(level, projectile, start, end,
                projectile.getBoundingBox().expandTowards(motion).inflate(1.0),
                entity -> entity instanceof LivingEntity living && living.isAlive() && !living.isSpectator()
                        && !living.getUUID().equals(thrower));
        if (hit != null && hit.getEntity() instanceof LivingEntity target) {
            data.putBoolean(HIT_ENTITY, true);
            target.hurt(level.damageSources().fallingBlock(projectile), 6.0F);
            AnvilPigmeeEffects.projectileHit(target, projectile.getBlockState().getValue(AnvilPigmeeBlock.EMBER_MODE));
        }
    }
}

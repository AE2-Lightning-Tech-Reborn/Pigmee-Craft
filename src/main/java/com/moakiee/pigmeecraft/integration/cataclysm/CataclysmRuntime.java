package com.moakiee.pigmeecraft.integration.cataclysm;

import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.Ender_Guardian_Entity;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.Ignis_Entity;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Harbinger_Entity;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.The_Leviathan_Entity;
import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.Ancient_Remnant.Ancient_Remnant_Entity;
import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.Maledictus.Maledictus_Entity;
import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.NewNetherite_Monstrosity.Netherite_Monstrosity_Entity;
import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.Scylla.Scylla_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Ancient_Desert_Stele_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Phantom_Arrow_Entity;
import com.github.L_Ender.cataclysm.init.ModEffect;
import com.github.L_Ender.cataclysm.init.ModItems;
import com.github.L_Ender.cataclysm.init.ModParticle;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.integration.curios.PigmeeCuriosIntegration;
import com.moakiee.pigmeecraft.registry.PigmeeEffects;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/** Loaded only when Cataclysm is present. */
public final class CataclysmRuntime {
    public static final float FIXED_PERCENT_HEALTH_BASE = 20.0F;
    public static final float SUCTION_SCALE = 0.1F;
    public static final float INCINERATOR_COOLDOWN_SCALE = 0.6F;
    public static final float STORM_WET_DAMAGE_MULTIPLIER = 1.2F;
    public static final float TIDAL_CLAWS_DAMAGE_MULTIPLIER = 1.25F;
    public static final float MEAT_SHREDDER_SKILL_MULTIPLIER = 4.0F;
    public static final float GAUNTLET_BONUS_DAMAGE = 2.0F;
    public static final int LAVA_DRAIN_RADIUS = 3;
    public static final float LAVA_HEAL_AMOUNT = 2.0F;
    public static final String TAG_CURSED_HOMING = "pigmeecraft:cursed_homing";
    public static final String TAG_CURSED_HOMING_TARGET = "pigmeecraft:cursed_homing_target";
    public static final String TAG_NEXT_FIRE_HEAL = "pigmeecraft:next_ignis_fire_heal";
    public static final String TAG_PET_SKILL = "pigmeecraft:cataclysm_pet_skill";

    private static final UUID CURSIUM_DAMAGE_MODIFIER_UUID =
            UUID.fromString("c3a5e7d2-783b-4d19-8a6b-21c9f0b4d118");
    private static final String CURSIUM_DAMAGE_MODIFIER_NAME = "pigmeecraft:cursed_pigmee_cursium_damage";

    private CataclysmRuntime() {}

    public static boolean wears(@Nullable LivingEntity entity, Variant variant) {
        if (entity == null) return false;
        Predicate<ItemStack> predicate = stack -> CataclysmPigmees.is(stack, variant);
        return predicate.test(entity.getItemBySlot(EquipmentSlot.HEAD))
                || entity instanceof Player player
                        && ModList.get().isLoaded("curios")
                        && PigmeeCuriosIntegration.isWearing(player, predicate);
    }

    @Nullable
    public static Variant variantForBoss(@Nullable Entity entity) {
        if (entity instanceof Ignis_Entity) return Variant.IGNIS;
        if (entity instanceof Netherite_Monstrosity_Entity) return Variant.MONSTROSITY;
        if (entity instanceof Scylla_Entity) return Variant.SCYLLA;
        if (entity instanceof Maledictus_Entity) return Variant.MALEDICTUS;
        if (entity instanceof Ancient_Remnant_Entity) return Variant.REMNANT;
        if (entity instanceof The_Leviathan_Entity) return Variant.LEVIATHAN;
        if (entity instanceof The_Harbinger_Entity) return Variant.HARBINGER;
        if (entity instanceof Ender_Guardian_Entity) return Variant.GUARDIAN;
        return null;
    }

    public static boolean bypassesBossLimits(Entity boss, DamageSource source) {
        Variant required = variantForBoss(boss);
        if (required == null) return false;
        return attackerOrOwnerWears(source, required);
    }

    public static boolean bypassesLeviathanWaterImmunity(The_Leviathan_Entity leviathan, DamageSource source) {
        if (attackerOrOwnerWears(source, Variant.LEVIATHAN)) {
            return true;
        }
        List<Player> nearby = leviathan.level().getEntitiesOfClass(
                Player.class,
                leviathan.getBoundingBox().inflate(32.0D),
                player -> player.isAlive() && !player.isSpectator() && wears(player, Variant.LEVIATHAN));
        return !nearby.isEmpty();
    }

    public static boolean attackerOrOwnerWears(DamageSource source, Variant variant) {
        if (entityOrOwnerWears(source.getEntity(), variant)) return true;
        return entityOrOwnerWears(source.getDirectEntity(), variant);
    }

    public static boolean entityOrOwnerWears(@Nullable Entity entity, Variant variant) {
        if (entity == null) return false;
        if (entity instanceof LivingEntity living && wears(living, variant)) {
            return true;
        }
        if (entity instanceof OwnableEntity ownable) {
            LivingEntity owner = ownable.getOwner();
            if (owner != null && wears(owner, variant)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasPigFriendshipKiller(LivingEntity boss, DamageSource source) {
        return entityOrOwnerHasPigFriendship(source.getEntity())
                || entityOrOwnerHasPigFriendship(source.getDirectEntity())
                || entityOrOwnerHasPigFriendship(boss.getKillCredit());
    }

    public static boolean entityOrOwnerHasPigFriendship(@Nullable Entity entity) {
        if (entity == null) return false;
        if (entity instanceof LivingEntity living && living.hasEffect(PigmeeEffects.PIG_FRIENDSHIP.get())) {
            return true;
        }
        if (entity instanceof OwnableEntity ownable) {
            LivingEntity owner = ownable.getOwner();
            if (owner != null && owner.hasEffect(PigmeeEffects.PIG_FRIENDSHIP.get())) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldDropBossPigmee(
            LivingEntity boss, DamageSource source, double chance, RandomSource random) {
        if (variantForBoss(boss) == null || chance <= 0.0D) {
            return false;
        }
        if (!hasPigFriendshipKiller(boss, source)) {
            return false;
        }
        return chance >= 1.0D || random.nextDouble() < chance;
    }

    public static boolean isEffectImmune(LivingEntity entity, MobEffect effect) {
        if (effect == ModEffect.EFFECTSTUN.get()) {
            return wears(entity, Variant.IGNIS)
                    || wears(entity, Variant.MONSTROSITY)
                    || wears(entity, Variant.SCYLLA)
                    || wears(entity, Variant.REMNANT)
                    || wears(entity, Variant.HARBINGER)
                    || wears(entity, Variant.GUARDIAN);
        }
        if (effect == ModEffect.EFFECTBLAZING_BRAND.get()) {
            return wears(entity, Variant.IGNIS);
        }
        if (effect == ModEffect.EFFECTBONE_FRACTURE.get()) {
            return wears(entity, Variant.MONSTROSITY) || wears(entity, Variant.LEVIATHAN);
        }
        if (effect == ModEffect.EFFECTWETNESS.get()) {
            return wears(entity, Variant.SCYLLA);
        }
        if (effect == ModEffect.EFFECTCURSE_OF_DESERT.get()) {
            return wears(entity, Variant.REMNANT);
        }
        if (effect == ModEffect.EFFECTABYSSAL_BURN.get() || effect == ModEffect.EFFECTABYSSAL_FEAR.get()) {
            return wears(entity, Variant.LEVIATHAN);
        }
        if (effect == MobEffects.WITHER) {
            return wears(entity, Variant.HARBINGER);
        }
        return false;
    }

    public static void clearImmuneEffects(LivingEntity entity) {
        if (entity.getActiveEffects().isEmpty()) return;
        List<MobEffect> toRemove = entity.getActiveEffects().stream()
                .map(instance -> instance.getEffect())
                .filter(effect -> isEffectImmune(entity, effect))
                .toList();
        for (MobEffect effect : toRemove) {
            entity.removeEffect(effect);
        }
    }

    public static boolean hasFullIgnitiumArmor(LivingEntity entity) {
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        ItemStack legs = entity.getItemBySlot(EquipmentSlot.LEGS);
        ItemStack feet = entity.getItemBySlot(EquipmentSlot.FEET);
        return head.is(ModItems.IGNITIUM_HELMET.get())
                && (chest.is(ModItems.IGNITIUM_CHESTPLATE.get()) || chest.is(ModItems.IGNITIUM_ELYTRA_CHESTPLATE.get()))
                && legs.is(ModItems.IGNITIUM_LEGGINGS.get())
                && feet.is(ModItems.IGNITIUM_BOOTS.get());
    }

    public static boolean hasFullCursiumArmor(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.CURSIUM_HELMET.get())
                && entity.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.CURSIUM_CHESTPLATE.get())
                && entity.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.CURSIUM_LEGGINGS.get())
                && entity.getItemBySlot(EquipmentSlot.FEET).is(ModItems.CURSIUM_BOOTS.get());
    }

    public static void syncCursiumDamageBonus(LivingEntity entity) {
        AttributeInstance attack = entity.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack == null) return;

        boolean active = wears(entity, Variant.MALEDICTUS) && hasFullCursiumArmor(entity);
        AttributeModifier current = attack.getModifier(CURSIUM_DAMAGE_MODIFIER_UUID);
        if (!active) {
            if (current != null) {
                attack.removeModifier(CURSIUM_DAMAGE_MODIFIER_UUID);
            }
            return;
        }
        double bonus = entity.getMaxHealth() * 0.10D;
        if (current == null || Math.abs(current.getAmount() - bonus) > 1.0E-4D) {
            if (current != null) {
                attack.removeModifier(CURSIUM_DAMAGE_MODIFIER_UUID);
            }
            attack.addTransientModifier(new AttributeModifier(
                    CURSIUM_DAMAGE_MODIFIER_UUID,
                    CURSIUM_DAMAGE_MODIFIER_NAME,
                    bonus,
                    AttributeModifier.Operation.ADDITION));
        }
    }

    public static int modifyIncineratorCooldown(Player player, int cooldown) {
        if (!wears(player, Variant.IGNIS)) {
            return cooldown;
        }
        return Math.max(1, Math.round(cooldown * INCINERATOR_COOLDOWN_SCALE));
    }

    public static float effectiveMaxHealthForBossPercentDamage(
            LivingEntity target, Entity boss, Variant variant, float originalMaxHealth) {
        if (target != boss && wears(target, variant)) {
            return FIXED_PERCENT_HEALTH_BASE;
        }
        return originalMaxHealth;
    }

    public static boolean drainNearbyLava(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return false;
        if (!entity.isAlive() || entity.getHealth() >= entity.getMaxHealth()) return false;
        if (!wears(entity, Variant.MONSTROSITY)) return false;

        BlockPos origin = entity.blockPosition();
        BlockPos bestPos = null;
        double bestDistSqr = Double.MAX_VALUE;
        int radiusSqr = LAVA_DRAIN_RADIUS * LAVA_DRAIN_RADIUS;

        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-LAVA_DRAIN_RADIUS, -LAVA_DRAIN_RADIUS, -LAVA_DRAIN_RADIUS),
                origin.offset(LAVA_DRAIN_RADIUS, LAVA_DRAIN_RADIUS, LAVA_DRAIN_RADIUS))) {
            double distSqr = pos.distSqr(origin);
            if (distSqr > radiusSqr || distSqr >= bestDistSqr || !level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            var fluid = level.getFluidState(pos);
            if (state.is(Blocks.LAVA) && fluid.is(Fluids.LAVA) && fluid.isSource()) {
                bestDistSqr = distSqr;
                bestPos = pos.immutable();
            }
        }
        if (bestPos == null) return false;

        level.setBlockAndUpdate(bestPos, Blocks.AIR.defaultBlockState());
        entity.heal(LAVA_HEAL_AMOUNT);
        level.playSound(null, bestPos, SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.35F, 1.35F);
        Vec3 from = Vec3.atCenterOf(bestPos);
        Vec3 to = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
        for (int i = 0; i <= 4; i++) {
            double t = i / 4.0D;
            Vec3 p = from.lerp(to, t);
            level.sendParticles(ParticleTypes.LAVA, p.x, p.y, p.z, 1, 0.05D, 0.05D, 0.05D, 0.01D);
        }
        return true;
    }

    public static boolean canPullTarget(LivingEntity owner, LivingEntity target) {
        if (target == owner || !target.isAlive() || target.isSpectator()) return false;
        if (owner.isAlliedTo(target) || target.isAlliedTo(owner)) return false;
        if (target instanceof Player player && player.getAbilities().invulnerable) return false;
        return true;
    }

    public static boolean pullTargetStep(LivingEntity target, LivingEntity owner, Entity anchor, boolean finish) {
        if (!canPullTarget(owner, target)) return false;
        Vec3 look = owner.getLookAngle();
        Vec3 horizontalLook = new Vec3(look.x, 0.0D, look.z);
        if (horizontalLook.lengthSqr() < 1.0E-4D) {
            horizontalLook = target.position().subtract(owner.position()).multiply(1.0D, 0.0D, 1.0D);
        }
        if (horizontalLook.lengthSqr() < 1.0E-4D) {
            horizontalLook = new Vec3(0.0D, 0.0D, 1.0D);
        }
        Vec3 desiredPos = owner.position().add(horizontalLook.normalize().scale(1.6D));
        Vec3 toDesired = desiredPos.subtract(target.position());
        double dist = toDesired.length();

        if (finish || dist <= 2.2D) {
            if (dist > 2.2D && target.level() instanceof ServerLevel level) {
                BlockPos feetPos = BlockPos.containing(desiredPos);
                if (level.getBlockState(feetPos).getCollisionShape(level, feetPos).isEmpty()
                        && level.getBlockState(feetPos.above()).getCollisionShape(level, feetPos.above()).isEmpty()) {
                    target.teleportTo(desiredPos.x, desiredPos.y, desiredPos.z);
                } else {
                    target.teleportTo(owner.getX(), owner.getY(), owner.getZ());
                }
            }
            target.setDeltaMovement(Vec3.ZERO);
            target.hurtMarked = true;
            target.fallDistance = 0.0F;
            return true;
        }

        Vec3 pullTarget = anchor.position().lerp(desiredPos, 0.55D);
        Vec3 delta = pullTarget.subtract(target.position());
        double speed = Math.min(1.6D, Math.max(0.55D, delta.length() * 0.45D));
        Vec3 velocity = delta.normalize().scale(speed);
        target.setDeltaMovement(velocity.x, Math.max(velocity.y, 0.12D), velocity.z);
        target.hurtMarked = true;
        target.fallDistance = 0.0F;
        return false;
    }

    public static boolean isBossHomingArrowBlocked(Phantom_Arrow_Entity arrow, @Nullable Entity target) {
        if (!(target instanceof LivingEntity living) || !wears(living, Variant.MALEDICTUS)) {
            return false;
        }
        Entity owner = arrow.getOwner();
        return owner instanceof Maledictus_Entity || (owner != null && !(owner instanceof Player));
    }

    @Nullable
    public static Entity findCursedBowTarget(Level level, LivingEntity shooter, @Nullable Entity existing) {
        if (!wears(shooter, Variant.MALEDICTUS)) {
            return existing;
        }
        if (existing instanceof LivingEntity living && isValidCursedBowTarget(shooter, living)) {
            return living;
        }
        double range = 48.0D;
        Vec3 eye = shooter.getEyePosition();
        Vec3 look = shooter.getViewVector(1.0F).normalize();
        AABB box = shooter.getBoundingBox().expandTowards(look.scale(range)).inflate(12.0D);

        return level.getEntitiesOfClass(LivingEntity.class, box, candidate -> isValidCursedBowTarget(shooter, candidate))
                .stream()
                .filter(candidate -> {
                    Vec3 toCandidate = candidate.getBoundingBox().getCenter().subtract(eye);
                    double dist = toCandidate.length();
                    if (dist < 0.1D || dist > range) return false;
                    double dot = toCandidate.normalize().dot(look);
                    return dot >= 0.86D && shooter.hasLineOfSight(candidate);
                })
                .max(Comparator.comparingDouble(candidate -> {
                    Vec3 toCandidate = candidate.getBoundingBox().getCenter().subtract(eye);
                    double dot = toCandidate.normalize().dot(look);
                    double distPenalty = toCandidate.length() * 0.002D;
                    return dot - distPenalty;
                }))
                .orElse(null);
    }

    private static boolean isValidCursedBowTarget(LivingEntity shooter, LivingEntity candidate) {
        if (candidate == shooter || !candidate.isAlive() || candidate.isSpectator()) return false;
        if (candidate.isAlliedTo(shooter) || shooter.isAlliedTo(candidate)) return false;
        if (candidate instanceof Player player && player.getAbilities().invulnerable) return false;
        return candidate.isPickable();
    }

    public static void markCursedHomingArrow(AbstractArrow arrow, LivingEntity shooter, @Nullable Entity target) {
        if (!wears(shooter, Variant.MALEDICTUS)) return;
        CompoundTag data = arrow.getPersistentData();
        data.putBoolean(TAG_CURSED_HOMING, true);
        if (target instanceof LivingEntity living && isValidCursedBowTarget(shooter, living)) {
            data.putUUID(TAG_CURSED_HOMING_TARGET, living.getUUID());
        }
    }

    public static void tickCursedHomingArrow(AbstractArrow arrow) {
        CompoundTag data = arrow.getPersistentData();
        if (!data.getBoolean(TAG_CURSED_HOMING)) return;
        if (!(arrow.level() instanceof ServerLevel level)) return;
        if (arrow.onGround() || arrow.isRemoved() || arrow.tickCount <= 2) return;

        LivingEntity shooter = arrow.getOwner() instanceof LivingEntity living ? living : null;
        LivingEntity target = null;
        if (data.hasUUID(TAG_CURSED_HOMING_TARGET)) {
            Entity resolved = level.getEntity(data.getUUID(TAG_CURSED_HOMING_TARGET));
            if (resolved instanceof LivingEntity living && living.isAlive() && !living.isSpectator()) {
                target = living;
            }
        }
        if (target == null && shooter != null) {
            Vec3 velocity = arrow.getDeltaMovement();
            Vec3 dir = velocity.lengthSqr() > 1.0E-4D ? velocity.normalize() : shooter.getViewVector(1.0F).normalize();
            target = level.getEntitiesOfClass(
                            LivingEntity.class,
                            arrow.getBoundingBox().inflate(14.0D),
                            candidate -> isValidCursedBowTarget(shooter, candidate))
                    .stream()
                    .filter(candidate -> {
                        Vec3 to = candidate.getBoundingBox().getCenter().subtract(arrow.position());
                        return to.lengthSqr() > 0.01D && to.normalize().dot(dir) >= 0.5D;
                    })
                    .min(Comparator.comparingDouble(candidate -> candidate.distanceToSqr(arrow)))
                    .orElse(null);
            if (target != null) {
                data.putUUID(TAG_CURSED_HOMING_TARGET, target.getUUID());
            }
        }
        if (target == null) return;

        Vec3 motion = arrow.getDeltaMovement();
        double speed = motion.length();
        if (speed <= 0.25D) return;
        Vec3 aim = target.position().add(0.0D, 0.65D * target.getBbHeight(), 0.0D).subtract(arrow.position());
        if (aim.lengthSqr() < 1.0E-4D) return;
        Vec3 steered = motion.scale(0.625D).add(aim.normalize().scale(Math.max(0.55D, speed * 0.48D)));
        if (steered.lengthSqr() > 1.0E-4D) {
            arrow.setDeltaMovement(steered.normalize().scale(Math.max(speed, 1.4D)));
            arrow.hurtMarked = true;
            level.sendParticles(ModParticle.CURSED_FLAME.get(), arrow.getX(), arrow.getY(), arrow.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    public static boolean isRemnantStele(Ancient_Desert_Stele_Entity stele) {
        return stele.getCaster() instanceof Ancient_Remnant_Entity;
    }

    public static boolean shouldBlockSteleDamage(Ancient_Desert_Stele_Entity stele, Entity target) {
        return isRemnantStele(stele) && target instanceof LivingEntity living && wears(living, Variant.REMNANT);
    }

    @Nullable
    public static LivingEntity findSteleDeflector(Ancient_Desert_Stele_Entity stele) {
        if (!isRemnantStele(stele)) return null;
        AABB zone = stele.getBoundingBox().inflate(2.5D, 4.5D, 2.5D);
        return stele.level().getEntitiesOfClass(
                        LivingEntity.class,
                        zone,
                        living -> living.isAlive() && !living.isSpectator() && wears(living, Variant.REMNANT))
                .stream()
                .min(Comparator.comparingDouble(living -> living.distanceToSqr(stele)))
                .orElse(null);
    }

    public static void deflectStele(Ancient_Desert_Stele_Entity stele, LivingEntity deflector) {
        Vec3 away = stele.position().subtract(deflector.position());
        Vec3 horizontal = new Vec3(away.x, 0.0D, away.z);
        if (horizontal.lengthSqr() < 1.0E-4D) {
            Vec3 look = deflector.getLookAngle();
            horizontal = new Vec3(look.x, 0.0D, look.z);
        }
        if (horizontal.lengthSqr() < 1.0E-4D) {
            horizontal = new Vec3(1.0D, 0.0D, 0.0D);
        }
        Vec3 dir = horizontal.normalize();
        stele.setWarmUp(0);
        stele.setActivate(true);
        stele.setDeltaMovement(dir.x * 1.15D, 0.45D, dir.z * 1.15D);
        stele.hurtMarked = true;
        if (stele.level() instanceof ServerLevel level) {
            level.playSound(null, stele.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9F, 1.1F);
            level.sendParticles(ParticleTypes.CRIT, stele.getX(), stele.getY() + 0.5D, stele.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.15D);
        }
    }

    public static Vec3 scaleSuctionMovement(LivingEntity target, Vec3 movement) {
        if (!wears(target, Variant.GUARDIAN)) {
            return movement;
        }
        Vec3 previous = target.getDeltaMovement();
        return previous.add(movement.subtract(previous).scale(SUCTION_SCALE));
    }

    public static double scaleVortexVerticalPull(LivingEntity target, double pullY) {
        return wears(target, Variant.GUARDIAN) ? pullY * SUCTION_SCALE : pullY;
    }

    public static void tickGauntletBonusDamage(Level level, LivingEntity user, int elapsedTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (!wears(user, Variant.GUARDIAN)) return;
        if (elapsedTicks < 0 || elapsedTicks % 20 != 1) return;

        double radius = 11.0D;
        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(
                LivingEntity.class,
                user.getBoundingBox().inflate(radius),
                target -> target != user
                        && target.isAlive()
                        && !target.isSpectator()
                        && !(target instanceof Player player && player.getAbilities().invulnerable)
                        && !user.isAlliedTo(target)
                        && !target.isAlliedTo(user));
        DamageSource source = serverLevel.damageSources().indirectMagic(user, user);
        for (LivingEntity target : targets) {
            target.hurt(source, GAUNTLET_BONUS_DAMAGE);
        }
    }
}

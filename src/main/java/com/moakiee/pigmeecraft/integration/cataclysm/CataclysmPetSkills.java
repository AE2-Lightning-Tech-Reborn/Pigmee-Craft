package com.moakiee.pigmeecraft.integration.cataclysm;

import com.github.L_Ender.cataclysm.config.CMCommonConfig;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.Abyss_Blast_Portal_Entity;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.Abyss_Mine_Entity;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.Abyss_Orb_Entity;
import com.github.L_Ender.cataclysm.entity.Pet.Modern_Remnant_Entity;
import com.github.L_Ender.cataclysm.entity.Pet.Netherite_Ministrosity_Entity;
import com.github.L_Ender.cataclysm.entity.Pet.The_Baby_Leviathan_Entity;
import com.github.L_Ender.cataclysm.entity.effect.ScreenShake_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Ancient_Desert_Stele_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.EarthQuake_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Flame_Jet_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Flare_Bomb_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Lava_Bomb_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Sandstorm_Projectile;
import com.github.L_Ender.cataclysm.init.ModEntities;
import com.github.L_Ender.cataclysm.init.ModSounds;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import java.util.Comparator;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Handles right-click Pigmee placement on Cataclysm pets and their unlocked boss skills. */
public final class CataclysmPetSkills {
    private static final String TAG_COOLDOWN = "pigmeecraft:pet_skill_cd";
    private static final String TAG_ROTATION = "pigmeecraft:pet_skill_rot";

    private CataclysmPetSkills() {}

    @Nullable
    public static Variant requiredVariantForPet(@Nullable Entity entity) {
        if (entity instanceof Netherite_Ministrosity_Entity) return Variant.MONSTROSITY;
        if (entity instanceof Modern_Remnant_Entity) return Variant.REMNANT;
        if (entity instanceof The_Baby_Leviathan_Entity) return Variant.LEVIATHAN;
        return null;
    }

    public static boolean hasMatchingPigmee(@Nullable Entity entity) {
        Variant required = requiredVariantForPet(entity);
        return required != null
                && entity instanceof LivingEntity living
                && CataclysmPigmees.is(living.getItemBySlot(EquipmentSlot.HEAD), required);
    }

    public static boolean isPetBossSkillCaster(@Nullable Entity entity) {
        return hasMatchingPigmee(entity);
    }

    public static boolean isFriendlyPetSkillDamage(DamageSource source, LivingEntity victim) {
        Entity owner = source.getEntity();
        Entity direct = source.getDirectEntity();
        if (isAllyOfPet(owner, victim)) return true;
        if (direct instanceof net.minecraft.world.entity.projectile.Projectile projectile
                && isAllyOfPet(projectile.getOwner(), victim)) {
            return true;
        }
        return false;
    }

    public static boolean isAllyOfPet(@Nullable Entity pet, Entity candidate) {
        if (!(pet instanceof TamableAnimal tamable) || requiredVariantForPet(tamable) == null) {
            return false;
        }
        if (candidate == tamable) return true;
        if (tamable.isAlliedTo(candidate) || candidate.isAlliedTo(tamable)) return true;
        if (Objects.equals(tamable.getOwnerUUID(), candidate.getUUID())) return true;
        LivingEntity owner = tamable.getOwner();
        return owner != null && (candidate == owner || owner.isAlliedTo(candidate));
    }

    public static InteractionResult tryInteractPet(Player player, Entity target, InteractionHand hand) {
        Variant required = requiredVariantForPet(target);
        if (required == null || !(target instanceof TamableAnimal pet)) {
            return InteractionResult.PASS;
        }
        if (pet.isTame() && !pet.isOwnedBy(player) && !Objects.equals(pet.getOwnerUUID(), player.getUUID())) {
            return InteractionResult.PASS;
        }

        ItemStack held = player.getItemInHand(hand);
        ItemStack head = pet.getItemBySlot(EquipmentSlot.HEAD);

        if (CataclysmPigmees.is(held, required) && head.isEmpty()) {
            if (!player.level().isClientSide()) {
                pet.setItemSlot(EquipmentSlot.HEAD, held.copyWithCount(1));
                pet.setDropChance(EquipmentSlot.HEAD, 1.0F);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                player.level().playSound(null, pet.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.9F, 1.15F);
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide());
        }

        if (player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND && held.isEmpty() && CataclysmPigmees.is(head, required)) {
            if (!player.level().isClientSide()) {
                ItemStack removed = head.copy();
                pet.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                if (!player.addItem(removed)) {
                    player.drop(removed, false);
                }
                player.level().playSound(null, pet.blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 0.9F, 1.15F);
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide());
        }

        return InteractionResult.PASS;
    }

    public static void tickPetSkills(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level) || !mob.isAlive() || mob.isNoAi()) return;
        if (!hasMatchingPigmee(mob)) return;
        if (mob instanceof TamableAnimal tamable && tamable.isOrderedToSit()) return;

        if (mob instanceof Netherite_Ministrosity_Entity ministrosity) {
            if (!ministrosity.getIsAwaken() || ministrosity.isOpen()) return;
            tickMinistrosity(level, ministrosity);
        } else if (mob instanceof Modern_Remnant_Entity remnant) {
            tickModernRemnant(level, remnant);
        } else if (mob instanceof The_Baby_Leviathan_Entity babyLeviathan) {
            tickBabyLeviathan(level, babyLeviathan);
        }
    }

    private static void tickMinistrosity(ServerLevel level, Netherite_Ministrosity_Entity pet) {
        LivingEntity target = resolveTarget(level, pet, true);
        if (target == null) return;

        pet.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double distSqr = pet.distanceToSqr(target);
        if (distSqr > 25.0D && pet.tickCount % 10 == 0) {
            pet.getNavigation().moveTo(target, 1.15D);
        }

        CompoundTag data = pet.getPersistentData();
        int cooldown = data.getInt(TAG_COOLDOWN);
        if (cooldown > 0) {
            data.putInt(TAG_COOLDOWN, cooldown - 1);
            return;
        }
        if (distSqr > 400.0D) return;

        int rotation = data.getInt(TAG_ROTATION);
        boolean used;
        if (distSqr <= 25.0D && rotation % 3 == 0) {
            used = castMonstrositySmashAndJets(level, pet);
            data.putInt(TAG_COOLDOWN, 55);
        } else if (rotation % 3 == 1) {
            used = castMonstrosityFlareBombs(level, pet, target);
            data.putInt(TAG_COOLDOWN, 75);
        } else {
            used = castMonstrosityLavaBombs(level, pet, target);
            data.putInt(TAG_COOLDOWN, 85);
        }
        if (used) {
            data.putInt(TAG_ROTATION, rotation + 1);
        }
    }

    private static void tickModernRemnant(ServerLevel level, Modern_Remnant_Entity pet) {
        LivingEntity target = resolveTarget(level, pet, false);
        if (target == null) return;

        CompoundTag data = pet.getPersistentData();
        int cooldown = data.getInt(TAG_COOLDOWN);
        if (cooldown > 0) {
            data.putInt(TAG_COOLDOWN, cooldown - 1);
            return;
        }
        double distSqr = pet.distanceToSqr(target);
        if (distSqr > 484.0D) return;

        int rotation = data.getInt(TAG_ROTATION);
        boolean used;
        if (rotation % 3 == 0) {
            used = castRemnantDesertSteles(level, pet, target);
            data.putInt(TAG_COOLDOWN, 80);
        } else if (rotation % 3 == 1) {
            used = castRemnantSandstorms(level, pet, target);
            data.putInt(TAG_COOLDOWN, 75);
        } else {
            used = castRemnantEarthQuakes(level, pet, target);
            data.putInt(TAG_COOLDOWN, 90);
        }
        if (used) {
            data.putInt(TAG_ROTATION, rotation + 1);
        }
    }

    private static void tickBabyLeviathan(ServerLevel level, The_Baby_Leviathan_Entity pet) {
        LivingEntity target = resolveTarget(level, pet, false);
        if (target == null) return;

        CompoundTag data = pet.getPersistentData();
        int cooldown = data.getInt(TAG_COOLDOWN);
        if (cooldown > 0) {
            data.putInt(TAG_COOLDOWN, cooldown - 1);
            return;
        }
        double distSqr = pet.distanceToSqr(target);
        if (distSqr > 484.0D) return;

        int rotation = data.getInt(TAG_ROTATION);
        boolean used;
        if (rotation % 3 == 0) {
            used = castLeviathanAbyssOrbs(level, pet, target);
            data.putInt(TAG_COOLDOWN, 70);
        } else if (rotation % 3 == 1) {
            used = castLeviathanBlastPortal(level, pet, target);
            data.putInt(TAG_COOLDOWN, 105);
        } else {
            used = castLeviathanAbyssMines(level, pet, target);
            data.putInt(TAG_COOLDOWN, 90);
        }
        if (used) {
            data.putInt(TAG_ROTATION, rotation + 1);
        }
    }

    @Nullable
    private static LivingEntity resolveTarget(ServerLevel level, TamableAnimal pet, boolean scanHostiles) {
        LivingEntity target = pet.getTarget();
        if (target != null && (!target.isAlive() || target.isSpectator() || isAllyOfPet(pet, target))) {
            pet.setTarget(null);
            target = null;
        }
        if (target != null) return target;

        LivingEntity owner = pet.getOwner();
        if (owner != null) {
            LivingEntity ownerVictim = owner.getLastHurtMob();
            if (ownerVictim != null
                    && owner.tickCount - owner.getLastHurtMobTimestamp() <= 100
                    && isValidPetTarget(pet, ownerVictim)) {
                pet.setTarget(ownerVictim);
                return ownerVictim;
            }
            LivingEntity ownerAttacker = owner.getLastHurtByMob();
            if (ownerAttacker != null
                    && owner.tickCount - owner.getLastHurtByMobTimestamp() <= 100
                    && isValidPetTarget(pet, ownerAttacker)) {
                pet.setTarget(ownerAttacker);
                return ownerAttacker;
            }
        }
        LivingEntity petAttacker = pet.getLastHurtByMob();
        if (petAttacker != null
                && pet.tickCount - pet.getLastHurtByMobTimestamp() <= 100
                && isValidPetTarget(pet, petAttacker)) {
            pet.setTarget(petAttacker);
            return petAttacker;
        }
        if (!scanHostiles || pet.tickCount % 10 != 0) return null;

        LivingEntity hostile = level.getEntitiesOfClass(
                        LivingEntity.class,
                        pet.getBoundingBox().inflate(16.0D),
                        candidate -> candidate instanceof Enemy && isValidPetTarget(pet, candidate) && pet.hasLineOfSight(candidate))
                .stream()
                .min(Comparator.comparingDouble(candidate -> candidate.distanceToSqr(pet)))
                .orElse(null);
        if (hostile != null) {
            pet.setTarget(hostile);
        }
        return hostile;
    }

    private static boolean isValidPetTarget(TamableAnimal pet, LivingEntity candidate) {
        if (!candidate.isAlive() || candidate.isSpectator()) return false;
        if (candidate instanceof Player player && player.getAbilities().invulnerable) return false;
        return !isAllyOfPet(pet, candidate);
    }

    // --- Netherite Monstrosity boss skills for Netherite Ministrosity ---

    private static boolean castMonstrositySmashAndJets(ServerLevel level, Netherite_Ministrosity_Entity pet) {
        level.playSound(null, pet.blockPosition(), ModSounds.EXPLOSION.get(), SoundSource.NEUTRAL, 0.9F, 1.4F);
        ScreenShake_Entity.ScreenShake(level, pet.position(), 14, 0.08F, 0, 14);
        DamageSource source = level.damageSources().mobAttack(pet);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, pet.getBoundingBox().inflate(4.5D))) {
            if (!isValidPetTarget(pet, victim)) continue;
            if (victim.hurt(source, 14.0F)) {
                Vec3 push = victim.position().subtract(pet.position());
                double horiz = Math.max(0.01D, Math.hypot(push.x, push.z));
                victim.push((push.x / horiz) * 0.8D, 0.45D, (push.z / horiz) * 0.8D);
                victim.setSecondsOnFire(5);
            }
        }
        float baseYaw = (float) Math.toRadians(pet.getYRot() + 90.0F);
        for (int arm = 0; arm < 4; arm++) {
            float angle = baseYaw + arm * (Mth.PI / 2.0F);
            for (int step = 1; step <= 4; step++) {
                double dist = step * 1.4D;
                spawnGroundFlameJet(
                        level,
                        pet,
                        pet.getX() + Mth.cos(angle) * dist,
                        pet.getZ() + Mth.sin(angle) * dist,
                        pet.getY() - 2.0D,
                        pet.getY() + 2.0D,
                        angle,
                        step * 2);
            }
        }
        return true;
    }

    private static void spawnGroundFlameJet(
            ServerLevel level, LivingEntity caster, double x, double z, double minY, double maxY, float rot, int delay) {
        BlockPos pos = BlockPos.containing(x, maxY, z);
        double yOffset = 0.0D;
        boolean found = false;
        while (pos.getY() >= Mth.floor(minY) - 1) {
            BlockPos below = pos.below();
            BlockState belowState = level.getBlockState(below);
            if (belowState.isFaceSturdy(level, below, Direction.UP)) {
                if (!level.isEmptyBlock(pos)) {
                    VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
                    if (!shape.isEmpty()) {
                        yOffset = shape.max(Direction.Axis.Y);
                    }
                }
                found = true;
                break;
            }
            pos = below;
        }
        if (found) {
            Flame_Jet_Entity jet = new Flame_Jet_Entity(
                    level, x, pos.getY() + yOffset, z, rot, delay, (float) CMCommonConfig.NetheriteMonstrosity.FlameJetDamage, caster);
            jet.getPersistentData().putBoolean(CataclysmRuntime.TAG_PET_SKILL, true);
            level.addFreshEntity(jet);
        }
    }

    private static boolean castMonstrosityFlareBombs(ServerLevel level, Netherite_Ministrosity_Entity pet, LivingEntity target) {
        level.playSound(null, pet.blockPosition(), ModSounds.MONSTROSITYSHOOT.get(), SoundSource.NEUTRAL, 0.9F, 1.4F);
        for (int i = 0; i < 2; i++) {
            Flare_Bomb_Entity bomb = new Flare_Bomb_Entity(ModEntities.FLARE_BOMB.get(), level, pet);
            bomb.setPos(pet.getX(), pet.getEyeY() + 0.2D, pet.getZ());
            bomb.getPersistentData().putBoolean(CataclysmRuntime.TAG_PET_SKILL, true);
            double dx = target.getX() - bomb.getX();
            double dy = target.getY(0.35D) - bomb.getY();
            double dz = target.getZ() - bomb.getZ();
            double horiz = Math.hypot(dx, dz);
            bomb.shoot(dx, dy + horiz * 0.18D, dz, 1.15F, 6.0F);
            level.addFreshEntity(bomb);
        }
        return true;
    }

    private static boolean castMonstrosityLavaBombs(ServerLevel level, Netherite_Ministrosity_Entity pet, LivingEntity target) {
        level.playSound(null, pet.blockPosition(), ModSounds.MONSTROSITYSHOOT.get(), SoundSource.NEUTRAL, 0.9F, 1.5F);
        for (int i = 0; i < 2; i++) {
            Lava_Bomb_Entity bomb = new Lava_Bomb_Entity(ModEntities.LAVA_BOMB.get(), level, pet);
            bomb.setPos(pet.getX(), pet.getEyeY() + 0.2D, pet.getZ());
            bomb.getPersistentData().putBoolean(CataclysmRuntime.TAG_PET_SKILL, true);
            double dx = target.getX() - bomb.getX();
            double dy = target.getY(0.33D) - bomb.getY();
            double dz = target.getZ() - bomb.getZ();
            double horiz = Math.hypot(dx, dz);
            bomb.shoot(dx, dy + horiz * 0.22D, dz, 1.05F, 7.0F);
            level.addFreshEntity(bomb);
        }
        return true;
    }

    // --- Ancient Remnant boss skills for Modern Remnant ---

    private static boolean castRemnantDesertSteles(ServerLevel level, Modern_Remnant_Entity pet, LivingEntity target) {
        level.playSound(null, pet.blockPosition(), ModSounds.REMNANT_ROAR.get(), SoundSource.NEUTRAL, 0.85F, 1.6F);
        float damage = (float) CMCommonConfig.AncientRemnant.AncientDesertSteledamage;
        float yaw = (float) Math.toRadians(pet.getYRot());
        double[][] offsets = {{0.0D, 0.0D}, {1.8D, 0.0D}, {-1.8D, 0.0D}};
        for (int i = 0; i < offsets.length; i++) {
            double x = target.getX() + offsets[i][0];
            double z = target.getZ() + offsets[i][1];
            double y = target.getY() + 6.5D;
            Ancient_Desert_Stele_Entity stele = new Ancient_Desert_Stele_Entity(
                    level, x, y, z, yaw, 10 + i * 4, damage, pet);
            stele.getPersistentData().putBoolean(CataclysmRuntime.TAG_PET_SKILL, true);
            level.addFreshEntity(stele);
        }
        return true;
    }

    private static boolean castRemnantSandstorms(ServerLevel level, Modern_Remnant_Entity pet, LivingEntity target) {
        level.playSound(null, pet.blockPosition(), ModSounds.REMNANT_ROAR.get(), SoundSource.NEUTRAL, 0.8F, 1.7F);
        Vec3 dir = target.position().add(0.0D, target.getBbHeight() * 0.4D, 0.0D)
                .subtract(pet.position().add(0.0D, 0.5D, 0.0D));
        if (dir.lengthSqr() < 1.0E-4D) {
            dir = pet.getLookAngle();
        }
        Vec3 unit = dir.normalize();
        float[] spreadDeg = {-12.0F, 12.0F};
        for (float deg : spreadDeg) {
            Vec3 rotated = unit.yRot((float) Math.toRadians(deg)).scale(0.55D);
            Sandstorm_Projectile storm = new Sandstorm_Projectile(
                    pet, rotated.x, rotated.y, rotated.z, level, 7.0F);
            storm.setPos(pet.getX() + unit.x * 0.8D, pet.getY() + 0.3D, pet.getZ() + unit.z * 0.8D);
            storm.getPersistentData().putBoolean(CataclysmRuntime.TAG_PET_SKILL, true);
            level.addFreshEntity(storm);
        }
        return true;
    }

    private static boolean castRemnantEarthQuakes(ServerLevel level, Modern_Remnant_Entity pet, LivingEntity target) {
        level.playSound(null, pet.blockPosition(), ModSounds.REMNANT_STOMP.get(), SoundSource.NEUTRAL, 0.9F, 1.4F);
        int count = 6;
        float step = 360.0F / count;
        float damage = (float) CMCommonConfig.AncientRemnant.EarthQuakeDamage;
        for (int i = 0; i < count; i++) {
            EarthQuake_Entity quake = new EarthQuake_Entity(level, pet);
            quake.setDamage(damage);
            quake.setPos(pet.getX(), pet.getY() + 0.3D, pet.getZ());
            quake.shootFromRotation(pet, 0.0F, pet.getYRot() + step * i, 0.0F, 0.45F, 0.0F);
            quake.getPersistentData().putBoolean(CataclysmRuntime.TAG_PET_SKILL, true);
            level.addFreshEntity(quake);
        }
        return true;
    }

    // --- The Leviathan boss skills for The Baby Leviathan ---

    private static boolean castLeviathanAbyssOrbs(ServerLevel level, The_Baby_Leviathan_Entity pet, LivingEntity target) {
        level.playSound(null, pet.blockPosition(), ModSounds.LEVIATHAN_ROAR.get(), SoundSource.NEUTRAL, 0.85F, 1.7F);
        float damage = (float) CMCommonConfig.Leviathan.AbyssOrbdamage;
        for (int i = 0; i < 3; i++) {
            double angle = (Math.PI * 2.0D * i) / 3.0D;
            double vx = Math.cos(angle) * 0.25D;
            double vz = Math.sin(angle) * 0.25D;
            Abyss_Orb_Entity orb = new Abyss_Orb_Entity(pet, vx, 0.2D, vz, level, damage, target);
            orb.setPos(pet.getX() + vx * 2.0D, pet.getEyeY() + 0.4D, pet.getZ() + vz * 2.0D);
            orb.setUp(15 + i * 8);
            orb.getPersistentData().putBoolean(CataclysmRuntime.TAG_PET_SKILL, true);
            level.addFreshEntity(orb);
        }
        return true;
    }

    private static boolean castLeviathanBlastPortal(ServerLevel level, The_Baby_Leviathan_Entity pet, LivingEntity target) {
        level.playSound(null, pet.blockPosition(), ModSounds.ABYSS_BLAST.get(), SoundSource.NEUTRAL, 0.8F, 1.6F);
        Abyss_Blast_Portal_Entity portal = new Abyss_Blast_Portal_Entity(
                level,
                target.getX(),
                target.getY() + 6.5D,
                target.getZ(),
                (float) Math.toRadians(pet.getYRot()),
                12,
                (float) CMCommonConfig.Leviathan.AbyssBlastDamage,
                (float) CMCommonConfig.Leviathan.AbyssBlastHpDamage,
                pet);
        portal.getPersistentData().putBoolean(CataclysmRuntime.TAG_PET_SKILL, true);
        level.addFreshEntity(portal);
        return true;
    }

    private static boolean castLeviathanAbyssMines(ServerLevel level, The_Baby_Leviathan_Entity pet, LivingEntity target) {
        level.playSound(null, pet.blockPosition(), ModSounds.LEVIATHAN_ROAR.get(), SoundSource.NEUTRAL, 0.8F, 1.8F);
        for (int i = 0; i < 3; i++) {
            double angle = (Math.PI * 2.0D * i) / 3.0D;
            double x = target.getX() + Math.cos(angle) * 1.8D;
            double z = target.getZ() + Math.sin(angle) * 1.8D;
            double y = target.getY() + 0.5D;
            Abyss_Mine_Entity mine = new Abyss_Mine_Entity(level, x, y, z, (float) angle, 10 + i * 5, pet);
            mine.getPersistentData().putBoolean(CataclysmRuntime.TAG_PET_SKILL, true);
            level.addFreshEntity(mine);
        }
        return true;
    }
}

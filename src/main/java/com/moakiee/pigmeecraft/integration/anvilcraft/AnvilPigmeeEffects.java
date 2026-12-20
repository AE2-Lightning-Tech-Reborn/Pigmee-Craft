package com.moakiee.pigmeecraft.integration.anvilcraft;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.integration.curios.PigmeeCuriosIntegration;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.ArmorHurtEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = PigmeeCraft.MODID)
public final class AnvilPigmeeEffects {
    private static final int AREA_RADIUS = 3;
    private static final int PIGLIN_ADMIRATION_TICKS = 119;
    private static final String NEXT_REPAIR = "pigmeecraft:next_ember_repair";

    public static boolean wearsRoyal(LivingEntity entity) {
        return wears(entity, stack -> PigmeeStackData.is(stack, Variant.ROYAL));
    }

    public static boolean wearsFrost(LivingEntity entity) {
        return wears(entity, PigmeeStackData::frost);
    }

    private static boolean wears(LivingEntity entity, Predicate<ItemStack> effect) {
        return effect.test(entity.getItemBySlot(EquipmentSlot.HEAD))
                || entity instanceof Player player && ModList.get().isLoaded("curios")
                && PigmeeCuriosIntegration.isWearing(player, effect);
    }

    private static boolean carries(Player player, Predicate<ItemStack> effect) {
        return player.getInventory().hasAnyMatching(effect) || wears(player, effect);
    }

    public static int unarmedAttackBonus(Player player) {
        if (!player.getMainHandItem().isEmpty() || player.isAutoSpinAttack()) return 0;
        int levels = 0;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            levels += enchantmentLevels(inventory.getItem(slot));
        }
        if (ModList.get().isLoaded("curios")) {
            levels += PigmeeCuriosIntegration.sumHeadItems(player, AnvilPigmeeEffects::enchantmentLevels);
        }
        return levels;
    }

    private static int enchantmentLevels(ItemStack stack) {
        if (!PigmeeStackData.frost(stack)) return 0;
        return stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).entrySet()
                .stream().mapToInt(entry -> entry.getIntValue()).sum();
    }

    @SubscribeEvent
    public static void playerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || !player.isAlive() || player.isSpectator()) return;
        if (wearsFrost(player)) {
            player.clearFire();
            player.setTicksFrozen(0);
        }
        if (player.tickCount % 20 != 0) return;

        boolean ember = carries(player, PigmeeStackData::ember);
        Level level = player.level();
        if (level.dimension() == Level.NETHER) {
            if (ember) keepBurning(player);
            return;
        }
        if (level.dimension() != Level.OVERWORLD) return;
        var biome = level.getBiome(player.blockPosition());
        if (ember && (biome.is(Tags.Biomes.IS_HOT) || biome.is(Tags.Biomes.IS_DRY)
                || biome.is(BiomeTags.IS_JUNGLE))) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false));
        }
        if (biome.value().getPrecipitationAt(player.blockPosition(), player.level().getSeaLevel()) == Biome.Precipitation.SNOW
                && carries(player, PigmeeStackData::frost)) {
            player.hurt(player.damageSources().magic(), 1.0F);
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0, true, false));
        }
    }

    @SubscribeEvent
    public static void mobTick(EntityTickEvent.Post event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (event.getEntity() instanceof Piglin piglin) admireEmberPigmee(piglin);
        if (event.getEntity() instanceof AbstractPiglin piglin && piglin.tickCount % 20 == 0
                && level.dimension() == Level.NETHER && wears(piglin, PigmeeStackData::ember)) {
            keepBurning(piglin);
        }
        if (!(event.getEntity() instanceof Villager villager) || villager.tickCount % 10 != 0
                || villager.isTrading() || villager.isSleeping()
                || villager.getBrain().isActive(Activity.PANIC)) return;
        Player target = level.getNearestPlayer(villager.getX(), villager.getY(), villager.getZ(), 10.0,
                entity -> entity instanceof Player player && player.isAlive() && !player.isSpectator()
                        && (wearsRoyal(player) || player.isHolding(stack -> PigmeeStackData.is(stack, Variant.ROYAL)))
                        && villager.hasLineOfSight(player));
        if (target != null) {
            var tracker = new EntityTracker(target, false);
            villager.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, tracker);
            villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(tracker, 0.6F, 2));
        }
    }

    private static void admireEmberPigmee(Piglin piglin) {
        if (!piglin.isAlive() || !piglin.isEffectiveAi() || !piglin.canPickUpLoot()) return;
        var brain = piglin.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ADMIRING_ITEM)
                || brain.hasMemoryValue(MemoryModuleType.ADMIRING_DISABLED)
                || brain.hasMemoryValue(MemoryModuleType.DISABLE_WALK_TO_ADMIRE_ITEM)) return;

        ItemEntity wanted = brain.getMemory(MemoryModuleType.NEAREST_VISIBLE_WANTED_ITEM).orElse(null);
        if (wanted != null && wanted.isAlive() && PigmeeStackData.is(wanted.getItem(), Variant.EMBER)
                && piglin.level() instanceof ServerLevel level && piglin.wantsToPickUp(level, wanted.getItem())) {
            brain.setMemoryWithExpiry(MemoryModuleType.ADMIRING_ITEM, true, PIGLIN_ADMIRATION_TICKS);
        }
    }

    private static void keepBurning(LivingEntity entity) {
        if (entity.getRemainingFireTicks() <= 20) entity.igniteForSeconds(3.0F);
    }

    @SubscribeEvent
    public static void incomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity entity = event.getEntity();
        if (event.getSource().is(DamageTypeTags.IS_FREEZING) && wearsFrost(entity)) {
            event.setCanceled(true);
        }
        if (event.getSource().is(DamageTypeTags.IS_FIRE) && entity.level().dimension() == Level.NETHER
                && (entity instanceof Player player ? carries(player, PigmeeStackData::ember)
                        : wears(entity, PigmeeStackData::ember))) {
            event.setAmount(event.getAmount() * 2.0F);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void repairArmor(LivingDamageEvent.Post event) {
        LivingEntity entity = event.getEntity();
        if (event.getInflictedDamage() <= 0 || !event.getSource().is(DamageTypeTags.IS_FIRE)
                || !wears(entity, PigmeeStackData::ember)) return;

        long now = entity.level().getGameTime();
        if (now < entity.getPersistentData().getLongOr(NEXT_REPAIR, 0L)) return;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack armor = entity.getItemBySlot(slot);
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && armor.isDamaged()) {
                armor.setDamageValue(armor.getDamageValue() - 1);
            }
        }
        entity.getPersistentData().putLong(NEXT_REPAIR, now + 20);
    }

    @SubscribeEvent
    public static void protectArmor(ArmorHurtEvent event) {
        if (wearsRoyal(event.getEntity())) event.setNewDamage(EquipmentSlot.HEAD, 0);
        if (event.getDamageSource().is(DamageTypeTags.IS_FIRE) && wears(event.getEntity(), PigmeeStackData::ember)) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) event.setNewDamage(slot, 0);
            }
        }
    }

    public static void breatheFire(ServerLevel level, LivingEntity user) {
        Vec3 start = user.getEyePosition();
        Vec3 direction = user.getLookAngle();
        Vec3 end = level.clip(new ClipContext(start, start.add(direction.scale(6.0)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.WATER, user)).getLocation();
        double length = start.distanceTo(end);
        for (double distance = 0.5; distance < length; distance += 0.55) {
            Vec3 position = start.add(direction.scale(distance));
            level.sendParticles(ParticleTypes.FLAME, position.x, position.y, position.z, 2, 0.13, 0.13, 0.13, 0.01);
        }
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                new AABB(start, end).inflate(0.35), target -> target != user && target.isAlive())) {
            if (target.getBoundingBox().inflate(0.25).clip(start, end).isPresent()) {
                target.igniteForSeconds(4.0F);
            }
        }
    }

    public static void projectileHit(LivingEntity target, boolean ember) {
        if (ember) {
            target.igniteForSeconds(4.0F);
        } else if (target.canFreeze() && !wearsFrost(target)) {
            target.setTicksFrozen(Math.max(target.getTicksFrozen(), target.getTicksRequiredToFreeze()));
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60));
        }
    }

    public static void affectArea(ServerLevel level, BlockPos center, boolean ember) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-AREA_RADIUS, -AREA_RADIUS, -AREA_RADIUS),
                center.offset(AREA_RADIUS, AREA_RADIUS, AREA_RADIUS))) {
            if (pos.distSqr(center) > AREA_RADIUS * AREA_RADIUS || !level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (ember) {
                if (state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW)) {
                    level.removeBlock(pos, false);
                } else if (state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE)
                        || state.is(Blocks.FROSTED_ICE)) {
                    level.setBlockAndUpdate(pos, (level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.WATER_EVAPORATES, pos) ? Blocks.AIR : Blocks.WATER).defaultBlockState());
                }
            } else if (state.is(Blocks.WATER)) {
                level.setBlockAndUpdate(pos, Blocks.ICE.defaultBlockState());
            }
        }
        if (ember) return;
        Vec3 origin = Vec3.atCenterOf(center);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(center).inflate(AREA_RADIUS),
                entity -> entity.isAlive() && entity.distanceToSqr(origin) <= AREA_RADIUS * AREA_RADIUS
                        && entity.canFreeze() && !wearsFrost(entity))) {
            target.hurt(level.damageSources().freeze(), 1.0F);
        }
    }
}

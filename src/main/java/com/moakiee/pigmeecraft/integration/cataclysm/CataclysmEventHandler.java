package com.moakiee.pigmeecraft.integration.cataclysm;

import com.github.L_Ender.cataclysm.entity.projectile.Tidal_Tentacle_Entity;
import com.github.L_Ender.cataclysm.init.ModItems;
import com.github.L_Ender.cataclysm.util.CMDamageTypes;
import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Registered onto NeoForge.EVENT_BUS only when Cataclysm is loaded. */
public final class CataclysmEventHandler {
    private static boolean registered;

    private CataclysmEventHandler() {}

    public static void register() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.register(CataclysmEventHandler.class);
    }

    @SubscribeEvent
    public static void onEffectApplicable(MobEffectEvent.Applicable event) {
        MobEffectInstance instance = event.getEffectInstance();
        if (instance != null && CataclysmRuntime.isEffectImmune(event.getEntity(), instance.getEffect())) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || !player.isAlive() || player.isSpectator()) return;

        CataclysmRuntime.clearImmuneEffects(player);
        CataclysmRuntime.syncCursiumDamageBonus(player);

        if (player.tickCount % 10 == 0) {
            CataclysmRuntime.drainNearbyLava(player);
        }
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide()) return;

        if (entity instanceof AbstractArrow arrow) {
            CataclysmRuntime.tickCursedHomingArrow(arrow);
            return;
        }
        if (entity instanceof LivingEntity living && !(living instanceof Player)) {
            CataclysmRuntime.clearImmuneEffects(living);
            CataclysmRuntime.syncCursiumDamageBonus(living);
            if (living instanceof Mob mob) {
                CataclysmPetSkills.tickPetSkills(mob);
            }
        }
    }

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (!event.getEntity().level().isClientSide()) {
            CataclysmRuntime.syncCursiumDamageBonus(event.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim.level().isClientSide()) return;

        if (CataclysmPetSkills.isFriendlyPetSkillDamage(source, victim)) {
            event.setCanceled(true);
            return;
        }

        if ((source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.LAVA))
                && CataclysmRuntime.wears(victim, Variant.IGNIS)
                && CataclysmRuntime.hasFullIgnitiumArmor(victim)) {
            float amount = event.getAmount();
            event.setCanceled(true);
            if (amount > 0.0F) {
                long now = victim.level().getGameTime();
                long nextHeal = victim.getPersistentData().getLong(CataclysmRuntime.TAG_NEXT_FIRE_HEAL);
                if (now >= nextHeal) {
                    victim.heal(amount);
                    victim.getPersistentData().putLong(CataclysmRuntime.TAG_NEXT_FIRE_HEAL, now + 10L);
                }
            }
            return;
        }

        float amount = event.getAmount();
        Entity attackerEntity = source.getEntity();
        if (attackerEntity instanceof LivingEntity attacker) {
            if (CataclysmRuntime.wears(attacker, Variant.SCYLLA) && attacker.isInWaterOrRain()) {
                amount *= CataclysmRuntime.STORM_WET_DAMAGE_MULTIPLIER;
            }
            if (CataclysmRuntime.wears(attacker, Variant.LEVIATHAN) && isTidalClawsAttack(source, attacker)) {
                amount *= CataclysmRuntime.TIDAL_CLAWS_DAMAGE_MULTIPLIER;
            }
        }
        if (amount != event.getAmount()) {
            event.setAmount(amount);
        }
    }

    private static boolean isTidalClawsAttack(DamageSource source, LivingEntity attacker) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Tidal_Tentacle_Entity) {
            return true;
        }
        return direct == attacker && attacker.getMainHandItem().is(ModItems.TIDAL_CLAWS.get());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamagePost(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0.0F) return;
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) return;

        DamageSource source = event.getSource();
        if (source.is(CMDamageTypes.SHREDDER)) return;

        Entity direct = source.getDirectEntity();
        if (direct instanceof LivingEntity attacker
                && attacker.getMainHandItem().is(ModItems.MEAT_SHREDDER.get())
                && CataclysmRuntime.wears(attacker, Variant.HARBINGER)) {
            target.igniteForSeconds(4.0F);
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 20, 1));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        InteractionResult result = CataclysmPetSkills.tryInteractPet(event.getEntity(), event.getTarget(), event.getHand());
        if (result.consumesAction()) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBossDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) return;
        Variant variant = CataclysmRuntime.variantForBoss(entity);
        if (variant == null) return;
        double chance = PigmeeCommonConfig.cataclysmBossPigmeeDropChance();
        if (!CataclysmRuntime.shouldDropBossPigmee(entity, event.getSource(), chance, entity.getRandom())) {
            return;
        }
        ItemStack stack = new ItemStack(CataclysmPigmees.item(variant));
        ItemEntity drop = new ItemEntity(entity.level(), entity.getX(), entity.getY(), entity.getZ(), stack);
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }

    @SubscribeEvent
    public static void onPetDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        Variant required = CataclysmPetSkills.requiredVariantForPet(entity);
        if (required == null) return;
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (!CataclysmPigmees.is(head, required)) return;
        boolean alreadyDropped = event.getDrops().stream()
                .anyMatch(itemEntity -> CataclysmPigmees.is(itemEntity.getItem(), required));
        if (!alreadyDropped) {
            event.getDrops().add(new ItemEntity(
                    entity.level(), entity.getX(), entity.getY(), entity.getZ(), head.copy()));
        }
    }
}

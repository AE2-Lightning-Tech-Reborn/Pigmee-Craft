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
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Registered onto MinecraftForge.EVENT_BUS only when Cataclysm is loaded. */
public final class CataclysmEventHandler {
    private static boolean registered;

    private CataclysmEventHandler() {}

    public static void register() {
        if (registered) return;
        registered = true;
        MinecraftForge.EVENT_BUS.register(CataclysmEventHandler.class);
    }

    @SubscribeEvent
    public static void onEffectApplicable(MobEffectEvent.Applicable event) {
        MobEffectInstance instance = event.getEffectInstance();
        if (instance != null && CataclysmRuntime.isEffectImmune(event.getEntity(), instance.getEffect())) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        if (player.level().isClientSide() || !player.isAlive() || player.isSpectator()) return;

        CataclysmRuntime.clearImmuneEffects(player);
        CataclysmRuntime.syncCursiumDamageBonus(player);

        if (player.tickCount % 10 == 0) {
            CataclysmRuntime.drainNearbyLava(player);
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity living = event.getEntity();
        if (living.level().isClientSide() || living instanceof Player) return;

        CataclysmRuntime.clearImmuneEffects(living);
        CataclysmRuntime.syncCursiumDamageBonus(living);
        if (living instanceof Mob mob) {
            CataclysmPetSkills.tickPetSkills(mob);
        }
    }

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (!event.getEntity().level().isClientSide()) {
            CataclysmRuntime.syncCursiumDamageBonus(event.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingAttack(LivingAttackEvent event) {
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
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        DamageSource source = event.getSource();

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
    public static void onDamage(LivingDamageEvent event) {
        if (event.getAmount() <= 0.0F) return;
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) return;

        DamageSource source = event.getSource();
        if (source.is(CMDamageTypes.SHREDDER)) return;

        Entity direct = source.getDirectEntity();
        if (direct instanceof LivingEntity attacker
                && attacker.getMainHandItem().is(ModItems.MEAT_SHREDDER.get())
                && CataclysmRuntime.wears(attacker, Variant.HARBINGER)) {
            target.setSecondsOnFire(4);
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

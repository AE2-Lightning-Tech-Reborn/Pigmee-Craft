package com.moakiee.pigmeecraft.debug;

import com.github.L_Ender.cataclysm.blockentities.ObsidianExplosionTrapBricks_Block_Entity;
import com.github.L_Ender.cataclysm.blocks.ObsidianExplosionTrapBricks;
import com.github.L_Ender.cataclysm.config.CMCommonConfig;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.Ender_Guardian_Entity;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.Ignis_Entity;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Harbinger_Entity;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.Abyss_Blast_Portal_Entity;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.Abyss_Mine_Entity;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.Abyss_Orb_Entity;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.Portal_Abyss_Blast_Entity;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.The_Leviathan_Entity;
import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.Ancient_Remnant.Ancient_Remnant_Entity;
import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.Maledictus.Maledictus_Entity;
import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.NewNetherite_Monstrosity.Netherite_Monstrosity_Entity;
import com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.Scylla.Scylla_Entity;
import com.github.L_Ender.cataclysm.entity.Pet.Modern_Remnant_Entity;
import com.github.L_Ender.cataclysm.entity.Pet.Netherite_Ministrosity_Entity;
import com.github.L_Ender.cataclysm.entity.Pet.The_Baby_Leviathan_Entity;
import com.github.L_Ender.cataclysm.entity.effect.Lightning_Storm_Entity;
import com.github.L_Ender.cataclysm.entity.effect.Void_Vortex_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Ancient_Desert_Stele_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.EarthQuake_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Flame_Jet_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Flare_Bomb_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Lava_Bomb_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Phantom_Arrow_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Player_Ceraunus_Entity;
import com.github.L_Ender.cataclysm.entity.projectile.Sandstorm_Projectile;
import com.github.L_Ender.cataclysm.entity.projectile.Tidal_Tentacle_Entity;
import com.github.L_Ender.cataclysm.init.ModBlocks;
import com.github.L_Ender.cataclysm.init.ModEffect;
import com.github.L_Ender.cataclysm.init.ModEntities;
import com.github.L_Ender.cataclysm.init.ModItems;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPetSkills;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import com.moakiee.pigmeecraft.registry.PigmeeEffects;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigmeeCataclysmGameTests {
    @GameTest(template = "pigmee_station_empty")
    public static void cataclysmPigmeesRegisterWithoutCrashing(GameTestHelper h) {
        for (Variant variant : Variant.values()) {
            h.assertTrue(CataclysmPigmees.item(variant) != null && CataclysmPigmees.block(variant) != null,
                    "Missing Cataclysm Pigmee registration: " + variant);
        }
        h.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void bossCapsAndDynamicReductionBypassedByMatchingPigmee(GameTestHelper h) {
        if (!CataclysmPigmees.loaded()) {
            h.succeed();
            return;
        }
        CataclysmTests.testBossLimitBypasses(h);
        h.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void ignisAndMonstrosityPigmeeEffectsWork(GameTestHelper h) {
        if (!CataclysmPigmees.loaded()) {
            h.succeed();
            return;
        }
        CataclysmTests.testIgnisPigmee(h);
        CataclysmTests.testMonstrosityPigmee(h);
        h.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void scyllaAndMaledictusPigmeeEffectsWork(GameTestHelper h) {
        if (!CataclysmPigmees.loaded()) {
            h.succeed();
            return;
        }
        CataclysmTests.testScyllaPigmee(h);
        CataclysmTests.testMaledictusPigmee(h);
        h.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void remnantLeviathanHarbingerGuardianPigmeeEffectsWork(GameTestHelper h) {
        if (!CataclysmPigmees.loaded()) {
            h.succeed();
            return;
        }
        CataclysmTests.testRemnantPigmee(h);
        CataclysmTests.testLeviathanPigmee(h);
        CataclysmTests.testHarbingerPigmee(h);
        CataclysmTests.testGuardianPigmee(h);
        h.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void cataclysmPetsEquipPigmeesAndCastBossSkills(GameTestHelper h) {
        if (!CataclysmPigmees.loaded()) {
            h.succeed();
            return;
        }
        CataclysmTests.testPetPlacementAndSkills(h);
        h.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void cataclysmBossDropsMatchingPigmeeWithPigFriendship(GameTestHelper h) {
        if (!CataclysmPigmees.loaded()) {
            h.succeed();
            return;
        }
        CataclysmTests.testBossPigmeeDrop(h);
        h.succeed();
    }

    private static final class CataclysmTests {
        private static ServerPlayer makeServerPlayer(GameTestHelper h, Vec3 pos, String name) {
            ServerLevel level = h.getLevel();
            FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), name));
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(pos.x, pos.y, pos.z);
            try {
                var field = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
                field.setAccessible(true);
                field.setInt(player, 0);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            return player;
        }

        private static void equipCuriosHead(GameTestHelper h, net.minecraft.world.entity.player.Player player, ItemStack stack) {
            var inv = CuriosApi.getCuriosInventory(player).orElseThrow();
            var handler = inv.getStacksHandler("head").orElseThrow();
            handler.getStacks().setStackInSlot(0, stack);
        }

        private static void clearCuriosHead(net.minecraft.world.entity.player.Player player) {
            CuriosApi.getCuriosInventory(player).flatMap(inv -> inv.getStacksHandler("head"))
                    .ifPresent(handler -> handler.getStacks().setStackInSlot(0, ItemStack.EMPTY));
        }

        private static void testBossLimitBypasses(GameTestHelper h) {
            ServerLevel level = h.getLevel();
            Vec3 origin = h.absoluteVec(new Vec3(3, 2, 3));
            ServerPlayer attacker = makeServerPlayer(h, origin, "BossCapTester");

            // Test one LLibrary boss (The Harbinger) and one IA boss (Netherite Monstrosity) for cap + DPS + range bypass.
            The_Harbinger_Entity harbinger = ModEntities.THE_HARBINGER.get().create(level);
            h.assertTrue(harbinger != null, "Failed to create Harbinger");
            harbinger.setNoAi(true);
            harbinger.setPos(origin.x + 2, origin.y, origin.z);
            level.addFreshEntity(harbinger);

            float startHp = harbinger.getHealth();
            harbinger.hurt(level.damageSources().playerAttack(attacker), 100.0F);
            float cappedLoss = startHp - harbinger.getHealth();
            h.assertTrue(cappedLoss <= (float) CMCommonConfig.Harbinger.damageCap + 0.5F,
                    "Harbinger should cap single-hit damage without Mechanical Pigmee, actual loss=" + cappedLoss);

            harbinger.invulnerableTime = 0;
            attacker.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.HARBINGER).getDefaultInstance());
            float hpBeforeBypass = harbinger.getHealth();
            harbinger.hurt(level.damageSources().playerAttack(attacker), 100.0F);
            float bypassLoss = hpBeforeBypass - harbinger.getHealth();
            h.assertTrue(bypassLoss > (float) CMCommonConfig.Harbinger.damageCap * 2.0F,
                    "Mechanical Pigmee did not bypass Harbinger damage cap/DPS bucket, loss=" + bypassLoss);

            // Second rapid hit should also ignore DPS bucket dynamic reduction (0.1F).
            harbinger.invulnerableTime = 0;
            float hpBeforeSecond = harbinger.getHealth();
            harbinger.hurt(level.damageSources().playerAttack(attacker), 80.0F);
            float secondLoss = hpBeforeSecond - harbinger.getHealth();
            h.assertTrue(secondLoss > 40.0F,
                    "Mechanical Pigmee did not bypass Harbinger DPS bucket on consecutive hit, loss=" + secondLoss);
            harbinger.discard();

            // IA boss: Netherite Monstrosity far away (beyond RangeLimit * 1.5)
            Netherite_Monstrosity_Entity monstrosity = ModEntities.NETHERITE_MONSTROSITY.get().create(level);
            h.assertTrue(monstrosity != null, "Failed to create Netherite Monstrosity");
            monstrosity.setNoAi(true);
            monstrosity.setIsAwaken(true);
            monstrosity.setPos(origin.x + 40, origin.y, origin.z);
            level.addFreshEntity(monstrosity);

            attacker.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            float mStart = monstrosity.getHealth();
            monstrosity.hurt(level.damageSources().playerAttack(attacker), 100.0F);
            h.assertTrue(monstrosity.getHealth() == mStart,
                    "Far attack without Brutal Pigmee should be negated by RangeLimit");

            monstrosity.invulnerableTime = 0;
            attacker.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.MONSTROSITY).getDefaultInstance());
            monstrosity.hurt(level.damageSources().playerAttack(attacker), 100.0F);
            float mLoss = mStart - monstrosity.getHealth();
            h.assertTrue(mLoss > (float) CMCommonConfig.NetheriteMonstrosity.damageCap * 2.0F,
                    "Brutal Pigmee did not bypass Netherite Monstrosity range/damage cap, loss=" + mLoss);
            monstrosity.discard();

            // Verify all 8 bosses map cleanly to their exact variants.
            for (var entry : List.of(
                    ModEntities.IGNIS.get(),
                    ModEntities.NETHERITE_MONSTROSITY.get(),
                    ModEntities.SCYLLA.get(),
                    ModEntities.MALEDICTUS.get(),
                    ModEntities.ANCIENT_REMNANT.get(),
                    ModEntities.THE_LEVIATHAN.get(),
                    ModEntities.THE_HARBINGER.get(),
                    ModEntities.ENDER_GUARDIAN.get())) {
                var entity = entry.create(level);
                h.assertTrue(entity != null && CataclysmRuntime.variantForBoss(entity) != null,
                        "Boss missing Cataclysm variant mapping: " + entry);
                entity.discard();
            }
        }

        private static void testIgnisPigmee(GameTestHelper h) {
            ServerLevel level = h.getLevel();
            Vec3 pos = h.absoluteVec(new Vec3(3, 2, 3));
            var player = h.makeMockPlayer(GameType.SURVIVAL);
            player.setPos(pos.x, pos.y, pos.z);
            equipCuriosHead(h, player, CataclysmPigmees.item(Variant.IGNIS).getDefaultInstance());

            h.assertTrue(!player.addEffect(new MobEffectInstance(ModEffect.EFFECTBLAZING_BRAND, 100, 0)),
                    "Ignis Pigmee must grant immunity to Blazing Brand");
            h.assertTrue(!player.addEffect(new MobEffectInstance(ModEffect.EFFECTSTUN, 100, 0)),
                    "Ignis Pigmee must grant immunity to Stun");

            // Full Ignitium armor (with elytra chestplate variant) reverses lava/fire damage into healing.
            player.setItemSlot(EquipmentSlot.HEAD, ModItems.IGNITIUM_HELMET.get().getDefaultInstance());
            player.setItemSlot(EquipmentSlot.CHEST, ModItems.IGNITIUM_ELYTRA_CHESTPLATE.get().getDefaultInstance());
            player.setItemSlot(EquipmentSlot.LEGS, ModItems.IGNITIUM_LEGGINGS.get().getDefaultInstance());
            player.setItemSlot(EquipmentSlot.FEET, ModItems.IGNITIUM_BOOTS.get().getDefaultInstance());
            player.setHealth(10.0F);
            boolean hurtResult = player.hurt(level.damageSources().lava(), 4.0F);
            h.assertTrue(!hurtResult && player.getHealth() == 14.0F,
                    "Full Ignitium armor + Ignis Pigmee must heal on lava damage, hp=" + player.getHealth());

            // Incinerator cooldown -40%.
            int reduced = CataclysmRuntime.modifyIncineratorCooldown(player, CMCommonConfig.Incinerator.cooldown);
            h.assertTrue(reduced == Math.round(CMCommonConfig.Incinerator.cooldown * 0.6F),
                    "Incinerator cooldown was not reduced by 40%: " + reduced);
            clearCuriosHead(player);
        }

        private static void testMonstrosityPigmee(GameTestHelper h) {
            ServerLevel level = h.getLevel();
            BlockPos playerRel = new BlockPos(3, 2, 3);
            BlockPos lavaRel = new BlockPos(5, 2, 3);
            h.setBlock(lavaRel, Blocks.LAVA);

            ServerPlayer player = makeServerPlayer(h, h.absoluteVec(Vec3.atBottomCenterOf(playerRel)), "MonstrosityTester");
            player.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.MONSTROSITY).getDefaultInstance());

            h.assertTrue(!player.addEffect(new MobEffectInstance(ModEffect.EFFECTSTUN, 100, 0)),
                    "Brutal Pigmee must grant Stun immunity");
            h.assertTrue(!player.addEffect(new MobEffectInstance(ModEffect.EFFECTBONE_FRACTURE, 100, 0)),
                    "Brutal Pigmee must grant Bone Fracture immunity");

            // Drain nearby lava source within 3 blocks -> +2 HP.
            player.setHealth(10.0F);
            h.assertTrue(CataclysmRuntime.drainNearbyLava(player), "Brutal Pigmee failed to drain lava within 3 blocks");
            h.assertTrue(player.getHealth() == 12.0F, "Expected +2 HP from 1 lava block, got " + player.getHealth());
            h.assertBlockPresent(Blocks.AIR, lavaRel);

            // Fixed 20 HP base for Netherite Monstrosity percentage damage.
            Netherite_Monstrosity_Entity boss = ModEntities.NETHERITE_MONSTROSITY.get().create(level);
            h.assertTrue(boss != null, "Failed to create Monstrosity");
            boss.setNoAi(true);
            boss.setPos(player.getX() + 1, player.getY(), player.getZ());
            level.addFreshEntity(boss);

            Zombie highHpTarget = EntityType.ZOMBIE.create(level);
            h.assertTrue(highHpTarget != null, "Failed to create test zombie");
            highHpTarget.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
            highHpTarget.setHealth(200.0F);
            highHpTarget.setPos(boss.getX() + 1, boss.getY(), boss.getZ());
            level.addFreshEntity(highHpTarget);

            Zombie protectedTarget = EntityType.ZOMBIE.create(level);
            h.assertTrue(protectedTarget != null, "Failed to create protected zombie");
            protectedTarget.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
            protectedTarget.setHealth(200.0F);
            protectedTarget.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.MONSTROSITY).getDefaultInstance());
            protectedTarget.setPos(boss.getX() - 1, boss.getY(), boss.getZ());
            level.addFreshEntity(protectedTarget);

            try {
                Method earthquake = Netherite_Monstrosity_Entity.class.getDeclaredMethod("EarthQuake", double.class);
                earthquake.setAccessible(true);
                earthquake.invoke(boss, 5.0D);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            float normalLoss = 200.0F - highHpTarget.getHealth();
            float protectedLoss = 200.0F - protectedTarget.getHealth();
            h.assertTrue(protectedLoss + 5.0F < normalLoss,
                    "Brutal Pigmee did not reduce Monstrosity max-HP percent damage: normal=" + normalLoss + ", protected=" + protectedLoss);
            boss.discard();
            highHpTarget.discard();
            protectedTarget.discard();

            // Infernal Forge ability ignites hit targets even at full HP.
            player.setHealth(player.getMaxHealth());
            ItemStack forge = ModItems.INFERNAL_FORGE.get().getDefaultInstance();
            player.setItemInHand(InteractionHand.MAIN_HAND, forge);
            Zombie victim = EntityType.ZOMBIE.create(level);
            h.assertTrue(victim != null, "Failed to create forge victim");
            victim.setPos(player.getX() + 1.5D, player.getY(), player.getZ());
            level.addFreshEntity(victim);
            BlockHitResult hit = new BlockHitResult(player.position(), Direction.UP, player.blockPosition().below(), false);
            forge.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            h.assertTrue(victim.getRemainingFireTicks() > 0,
                    "Infernal Forge skill must ignite hit targets while wearing Brutal Pigmee");
            victim.discard();
        }

        private static void testScyllaPigmee(GameTestHelper h) {
            ServerLevel level = h.getLevel();
            Vec3 pos = h.absoluteVec(new Vec3(3, 2, 3));
            ServerPlayer player = makeServerPlayer(h, pos, "ScyllaTester");
            player.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.SCYLLA).getDefaultInstance());

            h.assertTrue(!player.addEffect(new MobEffectInstance(ModEffect.EFFECTWETNESS, 100, 0)),
                    "Storm Pigmee must grant Wetness immunity");
            h.assertTrue(!player.addEffect(new MobEffectInstance(ModEffect.EFFECTSTUN, 100, 0)),
                    "Storm Pigmee must grant Stun immunity");

            // Scylla Lightning Storm percent damage capped to 20 HP base.
            Scylla_Entity scylla = ModEntities.SCYLLA.get().create(level);
            h.assertTrue(scylla != null, "Failed to create Scylla");
            scylla.setNoAi(true);
            scylla.setPos(pos.x, pos.y, pos.z);
            level.addFreshEntity(scylla);

            Zombie highNormal = EntityType.ZOMBIE.create(level);
            Zombie highProtected = EntityType.ZOMBIE.create(level);
            h.assertTrue(highNormal != null && highProtected != null, "Failed to create Scylla targets");
            highNormal.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
            highNormal.setHealth(200.0F);
            highNormal.setPos(pos.x + 2, pos.y, pos.z);
            highProtected.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
            highProtected.setHealth(200.0F);
            highProtected.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.SCYLLA).getDefaultInstance());
            highProtected.setPos(pos.x + 2, pos.y, pos.z);
            level.addFreshEntity(highNormal);
            level.addFreshEntity(highProtected);

            Lightning_Storm_Entity storm = new Lightning_Storm_Entity(level, pos.x + 2, pos.y, pos.z, 0.0F, 0, 10.0F, 0.25F, scylla, 2.0F);
            level.addFreshEntity(storm);
            storm.damageEntityLivingBaseNearby(1.0D);
            float normalStormLoss = 200.0F - highNormal.getHealth();
            float protectedStormLoss = 200.0F - highProtected.getHealth();
            h.assertTrue(protectedStormLoss + 20.0F < normalStormLoss,
                    "Storm Pigmee did not reduce Scylla storm % damage: normal=" + normalStormLoss + ", protected=" + protectedStormLoss);
            storm.discard();
            scylla.discard();
            highNormal.discard();
            highProtected.discard();

            // +20% damage in water.
            BlockPos waterRel = new BlockPos(3, 2, 5);
            h.setBlock(waterRel, Blocks.WATER);
            h.setBlock(waterRel.above(), Blocks.WATER);
            ServerPlayer wetAttacker = makeServerPlayer(h, h.absoluteVec(Vec3.atBottomCenterOf(waterRel)), "WetAttacker");
            wetAttacker.baseTick();
            h.assertTrue(wetAttacker.isInWaterOrRain(), "Test attacker should be in water");
            wetAttacker.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.SCYLLA).getDefaultInstance());
            var dryVictim = EntityType.COW.create(level);
            h.assertTrue(dryVictim != null, "Failed to create wet bonus victim");
            dryVictim.setPos(pos.x, pos.y, pos.z);
            level.addFreshEntity(dryVictim);
            float before = dryVictim.getHealth();
            dryVictim.hurt(level.damageSources().playerAttack(wetAttacker), 5.0F);
            float wetDamage = before - dryVictim.getHealth();
            h.assertTrue(Math.abs(wetDamage - 6.0F) < 0.05F,
                    "Storm Pigmee +20% damage in water did not apply (5->6), actual damage=" + wetDamage);
            dryVictim.discard();
            h.setBlock(waterRel, Blocks.AIR);
            h.setBlock(waterRel.above(), Blocks.AIR);

            // Ceraunus throw pulls hit creature back to player's side.
            Zombie farMob = EntityType.ZOMBIE.create(level);
            h.assertTrue(farMob != null, "Failed to create Ceraunus target");
            farMob.setNoAi(true);
            farMob.setPos(pos.x + 12.0D, pos.y, pos.z);
            level.addFreshEntity(farMob);

            Player_Ceraunus_Entity anchor = new Player_Ceraunus_Entity(level, player);
            anchor.setBaseDamage(4.0D);
            anchor.setPos(farMob.getX(), farMob.getEyeY(), farMob.getZ());
            level.addFreshEntity(anchor);
            try {
                Method onHitEntity = Player_Ceraunus_Entity.class.getDeclaredMethod("onHitEntity", EntityHitResult.class);
                onHitEntity.setAccessible(true);
                onHitEntity.invoke(anchor, new EntityHitResult(farMob));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            anchor.setReturn(true);
            anchor.setPos(player.getX() + 1.0D, player.getY() + 1.0D, player.getZ());
            anchor.tick();
            h.assertTrue(farMob.distanceTo(player) <= 3.5F,
                    "Ceraunus hit did not pull target to Storm Pigmee wearer, dist=" + farMob.distanceTo(player));
            anchor.discard();
            farMob.discard();
        }

        private static void testMaledictusPigmee(GameTestHelper h) {
            ServerLevel level = h.getLevel();
            Vec3 pos = h.absoluteVec(new Vec3(3, 2, 3));
            ServerPlayer player = makeServerPlayer(h, pos, "MaledictusTester");
            equipCuriosHead(h, player, CataclysmPigmees.item(Variant.MALEDICTUS).getDefaultInstance());

            // Boss Phantom Arrow must not lock onto wearer.
            Maledictus_Entity boss = ModEntities.MALEDICTUS.get().create(level);
            h.assertTrue(boss != null, "Failed to create Maledictus");
            boss.setNoAi(true);
            boss.setPos(pos.x + 10.0D, pos.y, pos.z);
            level.addFreshEntity(boss);

            Phantom_Arrow_Entity bossArrow = new Phantom_Arrow_Entity(level, boss, player);
            bossArrow.setDeltaMovement(-2.0D, 0.0D, 0.0D);
            level.addFreshEntity(bossArrow);
            for (int t = 0; t < 4; t++) bossArrow.tick();
            h.assertTrue(CataclysmRuntime.isBossHomingArrowBlocked(bossArrow, player),
                    "Cursed Pigmee did not block Maledictus homing arrow");
            bossArrow.discard();

            // Maledictus percent damage fixed to 20 HP.
            Zombie normalTarget = EntityType.ZOMBIE.create(level);
            Zombie protectedTarget = EntityType.ZOMBIE.create(level);
            h.assertTrue(normalTarget != null && protectedTarget != null, "Failed to create Maledictus targets");
            normalTarget.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
            normalTarget.setHealth(200.0F);
            normalTarget.setPos(boss.getX() - 1.5D, boss.getY(), boss.getZ());
            protectedTarget.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
            protectedTarget.setHealth(200.0F);
            protectedTarget.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.MALEDICTUS).getDefaultInstance());
            protectedTarget.setPos(boss.getX() - 1.5D, boss.getY(), boss.getZ());
            level.addFreshEntity(normalTarget);
            level.addFreshEntity(protectedTarget);
            try {
                Method areaAttack = Maledictus_Entity.class.getDeclaredMethod(
                        "AreaAttack", float.class, float.class, float.class, float.class, float.class, int.class, boolean.class, boolean.class);
                areaAttack.setAccessible(true);
                areaAttack.invoke(boss, 6.0F, 5.0F, 360.0F, 1.0F, 0.2F, 0, false, false);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            float normalLoss = 200.0F - normalTarget.getHealth();
            float protectedLoss = 200.0F - protectedTarget.getHealth();
            h.assertTrue(protectedLoss + 5.0F < normalLoss,
                    "Cursed Pigmee did not reduce Maledictus % damage: normal=" + normalLoss + ", protected=" + protectedLoss);
            boss.discard();
            normalTarget.discard();
            protectedTarget.discard();

            // Cursed Bow homing target lock for special arrows (spectral arrow).
            Zombie offAxis = EntityType.ZOMBIE.create(level);
            h.assertTrue(offAxis != null, "Failed to create Cursed Bow target");
            offAxis.setNoAi(true);
            offAxis.setPos(pos.x + 12.0D, pos.y, pos.z + 2.0D);
            level.addFreshEntity(offAxis);
            player.setYRot(-90.0F);
            player.setXRot(0.0F);
            ItemStack bow = ModItems.CURSED_BOW.get().getDefaultInstance();
            player.setItemInHand(InteractionHand.MAIN_HAND, bow);
            player.getInventory().add(new ItemStack(Items.SPECTRAL_ARROW, 16));
            bow.getItem().releaseUsing(bow, level, player, bow.getUseDuration(player) - 20);
            List<AbstractArrow> fired = level.getEntitiesOfClass(AbstractArrow.class, new AABB(player.blockPosition()).inflate(16.0D));
            h.assertTrue(!fired.isEmpty() && fired.stream().anyMatch(a -> a.getPersistentData().getBoolean(CataclysmRuntime.TAG_CURSED_HOMING)),
                    "Cursed Bow with Cursed Pigmee did not apply homing tag to special arrows");
            fired.forEach(AbstractArrow::discard);
            offAxis.discard();

            // Full Cursium armor grants +10% of max health as attack damage.
            double baseAttack = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60.0D);
            player.setItemSlot(EquipmentSlot.HEAD, ModItems.CURSIUM_HELMET.get().getDefaultInstance());
            player.setItemSlot(EquipmentSlot.CHEST, ModItems.CURSIUM_CHESTPLATE.get().getDefaultInstance());
            player.setItemSlot(EquipmentSlot.LEGS, ModItems.CURSIUM_LEGGINGS.get().getDefaultInstance());
            player.setItemSlot(EquipmentSlot.FEET, ModItems.CURSIUM_BOOTS.get().getDefaultInstance());
            CataclysmRuntime.syncCursiumDamageBonus(player);
            double boostedAttack = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            h.assertTrue(Math.abs((boostedAttack - baseAttack) - 6.0D) < 0.05D,
                    "Full Cursium armor + Cursed Pigmee should add 10% max HP (+6.0), got +" + (boostedAttack - baseAttack));
            clearCuriosHead(player);
            CataclysmRuntime.syncCursiumDamageBonus(player);
            h.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - baseAttack) < 0.05D,
                    "Attack damage modifier was not removed after unequipping Cursed Pigmee");
        }

        private static void testRemnantPigmee(GameTestHelper h) {
            ServerLevel level = h.getLevel();
            Vec3 pos = h.absoluteVec(new Vec3(3, 2, 3));
            ServerPlayer player = makeServerPlayer(h, pos, "RemnantTester");
            player.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.REMNANT).getDefaultInstance());
            level.addFreshEntity(player);

            h.assertTrue(!player.addEffect(new MobEffectInstance(ModEffect.EFFECTCURSE_OF_DESERT, 100, 0)),
                    "Ancient Pigmee must grant Curse of Desert immunity");
            h.assertTrue(!player.addEffect(new MobEffectInstance(ModEffect.EFFECTSTUN, 100, 0)),
                    "Ancient Pigmee must grant Stun immunity");

            // Deflect Ancient Desert Stele cast by Ancient Remnant without damaging wearer.
            Ancient_Remnant_Entity remnant = ModEntities.ANCIENT_REMNANT.get().create(level);
            h.assertTrue(remnant != null, "Failed to create Ancient Remnant");
            remnant.setNoAi(true);
            remnant.setPos(pos.x + 8.0D, pos.y, pos.z);
            level.addFreshEntity(remnant);

            float hpBefore = player.getHealth();
            Ancient_Desert_Stele_Entity stele = new Ancient_Desert_Stele_Entity(level, pos.x, pos.y + 1.5D, pos.z, 0.0F, 0, 12.0F, remnant);
            level.addFreshEntity(stele);
            stele.tick();
            Vec3 vel = stele.getDeltaMovement();
            h.assertTrue(Math.hypot(vel.x, vel.z) > 0.5D && player.getHealth() == hpBefore,
                    "Ancient Pigmee failed to deflect Ancient Remnant stele safely, vel=" + vel + ", hp=" + player.getHealth());
            stele.discard();
            remnant.discard();
            player.discard();
        }

        private static void testLeviathanPigmee(GameTestHelper h) {
            ServerLevel level = h.getLevel();
            Vec3 pos = h.absoluteVec(new Vec3(3, 2, 3));
            ServerPlayer player = makeServerPlayer(h, pos, "LeviathanTester");
            player.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.LEVIATHAN).getDefaultInstance());

            h.assertTrue(!player.addEffect(new MobEffectInstance(ModEffect.EFFECTABYSSAL_BURN, 100, 0)),
                    "Abyssal Pigmee must grant Abyssal Burn immunity");
            h.assertTrue(!player.addEffect(new MobEffectInstance(ModEffect.EFFECTABYSSAL_FEAR, 100, 0)),
                    "Abyssal Pigmee must grant Abyssal Fear immunity");
            h.assertTrue(!player.addEffect(new MobEffectInstance(ModEffect.EFFECTBONE_FRACTURE, 100, 0)),
                    "Abyssal Pigmee must grant Bone Fracture immunity");

            // Break Leviathan's out-of-water invulnerability.
            The_Leviathan_Entity leviathan = ModEntities.THE_LEVIATHAN.get().create(level);
            h.assertTrue(leviathan != null, "Failed to create Leviathan");
            leviathan.setNoAi(true);
            leviathan.setPos(pos.x + 2, pos.y, pos.z);
            level.addFreshEntity(leviathan);

            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            float hpDry = leviathan.getHealth();
            boolean blockedDry = leviathan.hurt(level.damageSources().playerAttack(player), 20.0F);
            h.assertTrue(!blockedDry && leviathan.getHealth() == hpDry,
                    "Leviathan should be invulnerable out of water without Abyssal Pigmee");

            player.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.LEVIATHAN).getDefaultInstance());
            boolean hitDry = leviathan.hurt(level.damageSources().playerAttack(player), 20.0F);
            h.assertTrue(hitDry && leviathan.getHealth() < hpDry,
                    "Abyssal Pigmee failed to break Leviathan out-of-water invulnerability");
            leviathan.discard();

            // +25% Tidal Claws melee + tentacle damage.
            player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.TIDAL_CLAWS.get().getDefaultInstance());
            Zombie victim = EntityType.ZOMBIE.create(level);
            h.assertTrue(victim != null, "Failed to create Tidal Claws victim");
            victim.setPos(pos.x + 1, pos.y, pos.z);
            level.addFreshEntity(victim);
            float hp0 = victim.getHealth();
            victim.hurt(level.damageSources().playerAttack(player), 8.0F);
            float meleeDmg = hp0 - victim.getHealth();
            h.assertTrue(meleeDmg > 8.5F, "Abyssal Pigmee did not boost Tidal Claws melee damage, got " + meleeDmg);

            victim.invulnerableTime = 0;
            Tidal_Tentacle_Entity tentacle = ModEntities.TIDAL_TENTACLE.get().create(level);
            h.assertTrue(tentacle != null, "Failed to create Tidal Tentacle");
            float hp1 = victim.getHealth();
            victim.hurt(level.damageSources().mobProjectile(tentacle, player), 4.0F);
            float tentacleDmg = hp1 - victim.getHealth();
            h.assertTrue(tentacleDmg > 4.2F, "Abyssal Pigmee did not boost Tidal Claws tentacle damage, got " + tentacleDmg);
            tentacle.discard();
            victim.discard();
        }

        private static void testHarbingerPigmee(GameTestHelper h) {
            ServerLevel level = h.getLevel();
            Vec3 pos = h.absoluteVec(new Vec3(3, 2, 3));
            ServerPlayer player = makeServerPlayer(h, pos, "HarbingerTester");
            player.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.HARBINGER).getDefaultInstance());

            h.assertTrue(!player.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0)),
                    "Mechanical Pigmee must grant Wither immunity");
            h.assertTrue(!player.addEffect(new MobEffectInstance(ModEffect.EFFECTSTUN, 100, 0)),
                    "Mechanical Pigmee must grant Stun immunity");

            // Meat Shredder channeling skill 1 -> 4 damage.
            ItemStack shredder = ModItems.MEAT_SHREDDER.get().getDefaultInstance();
            player.setItemInHand(InteractionHand.MAIN_HAND, shredder);
            shredder.forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) -> {
                var inst = player.getAttribute(attr);
                if (inst != null && !inst.hasModifier(mod.id())) inst.addTransientModifier(mod);
            });
            player.setYRot(-90.0F);
            player.setYHeadRot(-90.0F);
            player.setXRot(0.0F);
            var target = EntityType.COW.create(level);
            h.assertTrue(target != null, "Failed to create shredder target");
            target.setNoAi(true);
            target.setPos(pos.x + 1.5D, pos.y, pos.z);
            level.addFreshEntity(target);

            float beforeSkill = target.getHealth();
            shredder.getItem().onUseTick(level, player, shredder, 71999);
            float skillDmg = beforeSkill - target.getHealth();
            h.assertTrue(Math.abs(skillDmg - 4.0F) < 0.25F,
                    "Mechanical Pigmee did not boost Meat Shredder skill damage (1->4), actual=" + skillDmg);

            // Meat Shredder melee attack ignites and applies Wither II (20 ticks).
            target.invulnerableTime = 0;
            target.clearFire();
            target.removeAllEffects();
            target.hurt(level.damageSources().playerAttack(player), 6.0F);
            MobEffectInstance wither = target.getEffect(MobEffects.WITHER);
            h.assertTrue(target.getRemainingFireTicks() > 0 && wither != null && wither.getAmplifier() == 1 && wither.getDuration() == 20,
                    "Meat Shredder melee must ignite and apply Wither II (20t), fire=" + target.getRemainingFireTicks() + ", wither=" + wither);
            target.discard();
        }

        private static void testGuardianPigmee(GameTestHelper h) {
            ServerLevel level = h.getLevel();
            BlockPos trapRel = new BlockPos(3, 2, 3);
            BlockPos trapAbs = h.absolutePos(trapRel);
            h.setBlock(trapRel, ModBlocks.OBSIDIAN_EXPLOSION_TRAP_BRICKS.get().defaultBlockState()
                    .setValue(ObsidianExplosionTrapBricks.LIT, true));

            ServerPlayer normal = makeServerPlayer(h, Vec3.atCenterOf(trapAbs).add(2.0D, 0.0D, 0.0D), "NormalPull");
            ServerPlayer protectedP = makeServerPlayer(h, Vec3.atCenterOf(trapAbs).add(2.0D, 0.0D, 0.0D), "VoidPull");
            protectedP.setItemSlot(EquipmentSlot.HEAD, CataclysmPigmees.item(Variant.GUARDIAN).getDefaultInstance());
            level.addFreshEntity(normal);
            level.addFreshEntity(protectedP);

            if (level.getBlockEntity(trapAbs) instanceof ObsidianExplosionTrapBricks_Block_Entity be) {
                normal.setDeltaMovement(Vec3.ZERO);
                protectedP.setDeltaMovement(Vec3.ZERO);
                be.tick();
                double normalPull = normal.getDeltaMovement().length();
                double reducedPull = protectedP.getDeltaMovement().length();
                h.assertTrue(normalPull > 0.01D && Math.abs(reducedPull - normalPull * 0.1D) < 0.002D,
                        "Trap suction was not reduced to 1/10: normal=" + normalPull + ", reduced=" + reducedPull);
            } else {
                h.fail("ObsidianExplosionTrapBricks block entity missing");
            }
            h.setBlock(trapRel, Blocks.AIR);

            // Ender Guardian GravityPull & Void Vortex suction 1/10.
            Ender_Guardian_Entity guardian = ModEntities.ENDER_GUARDIAN.get().create(level);
            h.assertTrue(guardian != null, "Failed to create Ender Guardian");
            guardian.setNoAi(true);
            guardian.setPos(trapAbs.getX() + 0.5D, trapAbs.getY(), trapAbs.getZ() + 0.5D);
            level.addFreshEntity(guardian);

            Void_Vortex_Entity vortex = new Void_Vortex_Entity(level, trapAbs.getX() + 0.5D, trapAbs.getY(), trapAbs.getZ() + 0.5D, 0.0F, guardian, 60);
            vortex.tickCount = 20;
            level.addFreshEntity(vortex);
            normal.setPos(vortex.getX() + 1.5D, vortex.getY() + 2.0D, vortex.getZ());
            protectedP.setPos(vortex.getX() + 1.5D, vortex.getY() + 2.0D, vortex.getZ());
            normal.setDeltaMovement(Vec3.ZERO);
            protectedP.setDeltaMovement(Vec3.ZERO);
            vortex.tick();
            double normalVortex = normal.getDeltaMovement().length();
            double reducedVortex = protectedP.getDeltaMovement().length();
            h.assertTrue(normalVortex > 0.5D && Math.abs(reducedVortex - normalVortex * 0.1D) < 0.02D,
                    "Void Vortex suction was not reduced to 1/10: normal=" + normalVortex + ", reduced=" + reducedVortex);
            vortex.discard();

            normal.setPos(guardian.getX() + 4.0D, guardian.getY(), guardian.getZ());
            protectedP.setPos(guardian.getX() + 4.0D, guardian.getY(), guardian.getZ());
            normal.setDeltaMovement(Vec3.ZERO);
            protectedP.setDeltaMovement(Vec3.ZERO);
            try {
                Method gravityPull = Ender_Guardian_Entity.class.getDeclaredMethod("GravityPull");
                gravityPull.setAccessible(true);
                gravityPull.invoke(guardian);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            double normalBossPull = normal.getDeltaMovement().length();
            double reducedBossPull = protectedP.getDeltaMovement().length();
            h.assertTrue(normalBossPull > 0.01D && Math.abs(reducedBossPull - normalBossPull * 0.1D) < 0.002D,
                    "Ender Guardian GravityPull was not reduced to 1/10: normal=" + normalBossPull + ", reduced=" + reducedBossPull);
            guardian.discard();
            normal.discard();

            // Gauntlet of Guard channeling deals 2 extra damage per second.
            Zombie target = EntityType.ZOMBIE.create(level);
            h.assertTrue(target != null, "Failed to create Gauntlet target");
            target.setPos(protectedP.getX() + 3.0D, protectedP.getY(), protectedP.getZ());
            level.addFreshEntity(target);
            ItemStack gauntlet = ModItems.GAUNTLET_OF_GUARD.get().getDefaultInstance();
            float before = target.getHealth();
            gauntlet.getItem().onUseTick(level, protectedP, gauntlet, gauntlet.getUseDuration(protectedP) - 1);
            h.assertTrue(before - target.getHealth() >= 1.9F,
                    "Gauntlet of Guard did not deal 2 bonus damage with Void Pigmee, dealt=" + (before - target.getHealth()));
            target.discard();
            protectedP.discard();
        }

        private static void testPetPlacementAndSkills(GameTestHelper h) {
            ServerLevel level = h.getLevel();
            Vec3 pos = h.absoluteVec(new Vec3(4, 2, 4));
            ServerPlayer owner = makeServerPlayer(h, pos, "PetOwner");
            Zombie enemy = EntityType.ZOMBIE.create(level);
            h.assertTrue(enemy != null, "Failed to create enemy for pet tests");
            enemy.setNoAi(true);
            enemy.setPos(pos.x + 6.0D, pos.y, pos.z);
            level.addFreshEntity(enemy);

            // 1. Netherite Ministrosity + Brutal Pigmee
            Netherite_Ministrosity_Entity mini = ModEntities.NETHERITE_MINISTROSITY.get().create(level);
            h.assertTrue(mini != null, "Failed to create Netherite Ministrosity");
            mini.tame(owner);
            mini.setIsAwaken(true);
            mini.setPos(pos.x, pos.y, pos.z);
            level.addFreshEntity(mini);
            owner.setItemInHand(InteractionHand.MAIN_HAND, CataclysmPigmees.item(Variant.MONSTROSITY).getDefaultInstance());
            h.assertTrue(CataclysmPetSkills.tryInteractPet(owner, mini, InteractionHand.MAIN_HAND).consumesAction(),
                    "Failed to place Brutal Pigmee on Ministrosity head");
            h.assertTrue(CataclysmPigmees.is(mini.getItemBySlot(EquipmentSlot.HEAD), Variant.MONSTROSITY),
                    "Brutal Pigmee not equipped on Ministrosity head");
            mini.setTarget(enemy);
            CataclysmPetSkills.tickPetSkills(mini);
            boolean miniCast = !level.getEntitiesOfClass(Flame_Jet_Entity.class, mini.getBoundingBox().inflate(12)).isEmpty()
                    || !level.getEntitiesOfClass(Flare_Bomb_Entity.class, mini.getBoundingBox().inflate(12)).isEmpty()
                    || !level.getEntitiesOfClass(Lava_Bomb_Entity.class, mini.getBoundingBox().inflate(12)).isEmpty();
            h.assertTrue(miniCast, "Ministrosity with Brutal Pigmee did not cast a Monstrosity boss skill");
            mini.discard();

            // 2. Modern Remnant + Ancient Pigmee
            Modern_Remnant_Entity modern = ModEntities.MODERN_REMNANT.get().create(level);
            h.assertTrue(modern != null, "Failed to create Modern Remnant");
            modern.tame(owner);
            modern.setPos(pos.x, pos.y, pos.z);
            level.addFreshEntity(modern);
            owner.setItemInHand(InteractionHand.MAIN_HAND, CataclysmPigmees.item(Variant.REMNANT).getDefaultInstance());
            h.assertTrue(CataclysmPetSkills.tryInteractPet(owner, modern, InteractionHand.MAIN_HAND).consumesAction(),
                    "Failed to place Ancient Pigmee on Modern Remnant head");
            modern.setTarget(enemy);
            CataclysmPetSkills.tickPetSkills(modern);
            boolean remnantCast = !level.getEntitiesOfClass(Ancient_Desert_Stele_Entity.class, enemy.getBoundingBox().inflate(12)).isEmpty()
                    || !level.getEntitiesOfClass(Sandstorm_Projectile.class, modern.getBoundingBox().inflate(12)).isEmpty()
                    || !level.getEntitiesOfClass(EarthQuake_Entity.class, modern.getBoundingBox().inflate(12)).isEmpty();
            h.assertTrue(remnantCast, "Modern Remnant with Ancient Pigmee did not cast an Ancient Remnant skill");
            modern.discard();

            // 3. Baby Leviathan + Abyssal Pigmee
            The_Baby_Leviathan_Entity baby = ModEntities.THE_BABY_LEVIATHAN.get().create(level);
            h.assertTrue(baby != null, "Failed to create Baby Leviathan");
            baby.tame(owner);
            baby.setPos(pos.x, pos.y, pos.z);
            level.addFreshEntity(baby);
            owner.setItemInHand(InteractionHand.MAIN_HAND, CataclysmPigmees.item(Variant.LEVIATHAN).getDefaultInstance());
            h.assertTrue(CataclysmPetSkills.tryInteractPet(owner, baby, InteractionHand.MAIN_HAND).consumesAction(),
                    "Failed to place Abyssal Pigmee on Baby Leviathan head");
            baby.setTarget(enemy);
            CataclysmPetSkills.tickPetSkills(baby);
            boolean babyCast = !level.getEntitiesOfClass(Abyss_Orb_Entity.class, baby.getBoundingBox().inflate(12)).isEmpty()
                    || !level.getEntitiesOfClass(Abyss_Blast_Portal_Entity.class, enemy.getBoundingBox().inflate(12)).isEmpty()
                    || !level.getEntitiesOfClass(Abyss_Mine_Entity.class, enemy.getBoundingBox().inflate(12)).isEmpty();
            h.assertTrue(babyCast, "Baby Leviathan with Abyssal Pigmee did not cast a Leviathan boss skill");

            // Verify sneak-right-click retrieves Pigmee from pet head.
            owner.setShiftKeyDown(true);
            owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            h.assertTrue(CataclysmPetSkills.tryInteractPet(owner, baby, InteractionHand.MAIN_HAND).consumesAction(),
                    "Sneak empty-hand right-click must retrieve Pigmee from pet head");
            h.assertTrue(baby.getItemBySlot(EquipmentSlot.HEAD).isEmpty(),
                    "Pet head slot must be empty after retrieving Pigmee");

            baby.discard();
            enemy.discard();
            level.getEntitiesOfClass(Flame_Jet_Entity.class, new AABB(BlockPos.containing(pos)).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
            level.getEntitiesOfClass(Flare_Bomb_Entity.class, new AABB(BlockPos.containing(pos)).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
            level.getEntitiesOfClass(Lava_Bomb_Entity.class, new AABB(BlockPos.containing(pos)).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
            level.getEntitiesOfClass(Ancient_Desert_Stele_Entity.class, new AABB(BlockPos.containing(pos)).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
            level.getEntitiesOfClass(Sandstorm_Projectile.class, new AABB(BlockPos.containing(pos)).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
            level.getEntitiesOfClass(EarthQuake_Entity.class, new AABB(BlockPos.containing(pos)).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
            level.getEntitiesOfClass(Abyss_Orb_Entity.class, new AABB(BlockPos.containing(pos)).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
            level.getEntitiesOfClass(Abyss_Blast_Portal_Entity.class, new AABB(BlockPos.containing(pos)).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
            level.getEntitiesOfClass(Abyss_Mine_Entity.class, new AABB(BlockPos.containing(pos)).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
        }

        private static void testBossPigmeeDrop(GameTestHelper h) {
            ServerLevel level = h.getLevel();
            Vec3 pos = h.absoluteVec(new Vec3(3, 2, 3));
            ServerPlayer killer = makeServerPlayer(h, pos, "BossDropTester");

            The_Harbinger_Entity harbinger = ModEntities.THE_HARBINGER.get().create(level);
            h.assertTrue(harbinger != null, "Failed to create Harbinger for drop test");
            harbinger.setNoAi(true);
            harbinger.setPos(pos.x + 2.0D, pos.y, pos.z);
            level.addFreshEntity(harbinger);

            var source = level.damageSources().playerAttack(killer);
            RandomSource random = RandomSource.create(42L);
            h.assertTrue(!CataclysmRuntime.shouldDropBossPigmee(harbinger, source, 1.0D, random),
                    "Boss must not drop Pigmee when killer lacks Pig Friendship");

            killer.addEffect(new MobEffectInstance(PigmeeEffects.PIG_FRIENDSHIP, 600, 0));
            h.assertTrue(!CataclysmRuntime.shouldDropBossPigmee(harbinger, source, 0.0D, random),
                    "Boss must not drop Pigmee when configured chance is 0");
            h.assertTrue(CataclysmRuntime.shouldDropBossPigmee(harbinger, source, 1.0D, random),
                    "Boss must drop Pigmee when killer has Pig Friendship and chance is 1.0");

            // Also verify LivingDropsEvent fires on real boss death and never drops without Pig Friendship.
            killer.removeEffect(PigmeeEffects.PIG_FRIENDSHIP);
            harbinger.die(source);
            List<ItemEntity> dropsWithoutEffect = level.getEntitiesOfClass(
                    ItemEntity.class,
                    new AABB(BlockPos.containing(pos)).inflate(8.0D),
                    item -> CataclysmPigmees.is(item.getItem(), Variant.HARBINGER));
            h.assertTrue(dropsWithoutEffect.isEmpty(),
                    "Harbinger dropped Mechanical Pigmee without Pig Friendship");
            harbinger.discard();
            level.getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(pos)).inflate(8.0D))
                    .forEach(net.minecraft.world.entity.Entity::discard);
        }
    }
}

package com.moakiee.pigmeecraft.workstation;

import java.nio.file.Files;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Dedicated-server save and restart checks. */
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeRestartProbe {
    private static final UUID OWNER = UUID.fromString("537303b7-7bfa-452d-a8c4-9ca470398122");
    private static int ticks;
    private static boolean failed;
    private static ControllerPrincipal recoveryOwner;

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        String phase = System.getProperty("pigmeecraft.pigmeeRestartPhase", "");
        if (phase.isEmpty() || phase.startsWith("tasks_") || phase.equals("prepare_admission") || phase.equals("verify_admission")) return;
        var server = event.getServer();
        if (failed) return;
        try {
            ticks++;
            var manager = PigmeeWorkstationRuntime.manager(server);
            var level = server.overworld();
            check(server.getPlayerList().getPlayerCount() == 0, "real login list stays empty");
            if (phase.equals("prepare_capacity") || phase.equals("verify_capacity")) {
                capacity(phase, manager, level); return;
            }
            if (phase.startsWith("curios_")) {
                curios(phase, manager, level); return;
            }
            if (phase.startsWith("mekanism_")) {
                mekanismRestart(phase, manager, level); return;
            }
            if (phase.startsWith("carrier_")) {
                carrierRestart(phase, manager, level); return;
            }
            if (phase.startsWith("recovery_")) {
                recoveryRestart(phase, manager, level); return;
            }
            if (phase.equals("prepare")) {
                if (ticks == 1) {
                    check(manager.ids().isEmpty(), "prepare requires a fresh isolated test world");
                    level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
                    for (int x = 12000; x < 12032; x++) for (int z = 12000; z < 12008; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, 95, z), Blocks.STONE.defaultBlockState());
                        for (int y = 96; y <= 100; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                    var pos = new BlockPos(12004, 96, 12002);
                    level.setBlockAndUpdate(pos, com.moakiee.pigmeecraft.registry.PigmeeFumos.PIGMEE_FUMO.get().defaultBlockState());
                    var principal = new ControllerPrincipal(level);
                    principal.moveTo(12004.5, 96, 12000.5, 0, 0);
                    principal.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    principal.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(com.moakiee.pigmeecraft.registry.PigmeeItems.PIGMEE_CORE.get(), 2));
                    var a = PigmeeFumoActivation.activateWithController(principal, pos, net.minecraft.world.InteractionHand.MAIN_HAND);
                    check(principal.getMainHandItem().getCount() == 1, "one controller committed before dedicated server save");
                    a.setYRot(-90); a.setYHeadRot(-90);
                    principal.getAdvancements().stopListening(); principal.getTextFilter().leave();
                    var b = manager.activate(manager.prepare(OWNER, level, new Vec3(12004.5, 96, 12005.5), -90, PigmeeVariant.HYPERDIMENSIONAL).id);
                    var c = manager.activate(manager.prepare(OWNER, level, new Vec3(12008.5, 96, 12005.5), -90, PigmeeVariant.CREATIVE).id);
                    c.getInventory().setItem(0, new ItemStack(Items.LAPIS_LAZULI, 31));
                    a.getInventory().setItem(0, new ItemStack(Items.EMERALD, 13));
                    a.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                    a.setHealth(11);
                    a.getFoodData().setFoodLevel(9);
                    b.getInventory().setItem(0, new ItemStack(Items.REDSTONE, 23));
                    a.walkFor(30);
                }
                if (ticks == 100) {
                    check(manager.activeCount() == 3, "three live bodies before real save");
                    String ids = manager.ids().stream().sorted(Comparator.naturalOrder()).map(UUID::toString)
                            .reduce((a, b) -> a + "\n" + b).orElseThrow();
                    Files.writeString(server.getWorldPath(LevelResource.ROOT).resolve("pigmee-probe-ids.txt"), ids);
                    System.out.println("PIGMEE_RESTART_PREPARE_PASS: three independent variant bodies; stopping for real disk save");
                    server.halt(false);
                }
            } else if (phase.equals("verify")) {
                if (ticks == 100) {
                    var ids = Files.readAllLines(server.getWorldPath(LevelResource.ROOT).resolve("pigmee-probe-ids.txt"));
                    check(manager.ids().size() == 3 && manager.activeCount() == 3, "exactly three restored bodies");
                    for (String saved : ids) {
                        UUID id = UUID.fromString(saved);
                        var actor = manager.active(id);
                        check(actor != null && level.getEntity(id) == actor, "same stable UUID has exactly one body");
                        check(manager.activate(id) == actor, "repeat activation does not create another body");
                        check(actor.owner().equals(OWNER), "owner survives save independently of actor identity");
                        check(actor.bodyTicks() >= 90 && actor.isFakePlayer() && !actor.hasPermissions(1), "restored native ticks and identity");
                        check(actor.position().x > 12004 && actor.position().z > 12000, "position survives restart");
                        var stack = actor.getInventory().getItem(0);
                        if (stack.is(Items.EMERALD)) {
                            check(stack.getCount() == 13 && actor.getHealth() == 11 && actor.getFoodData().getFoodLevel() == 9, "inventory, health, hunger survive real restart");
                            check(actor.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "equipment survives real restart");
                            check(actor.variant() == PigmeeVariant.NORMAL && !actor.isCreative(), "normal variant survives restart");
                            var origin = manager.store.records.get(id).origin;
                            check(origin != null && origin.getBoolean("ControllerCommitted") && origin.getInt("ControllerCost") == 1,
                                    "controller conversion receipt survives dedicated server disk restart without replay");
                        } else if (stack.is(Items.REDSTONE)) {
                            check(stack.getCount() == 23 && actor.getHealth() == 20, "second actor state remains separate");
                            check(actor.variant() == PigmeeVariant.HYPERDIMENSIONAL && !actor.isCreative(), "hyper variant stays survival");
                        } else {
                            check(stack.is(Items.LAPIS_LAZULI) && stack.getCount() == 31, "third inventory separate");
                            check(actor.variant() == PigmeeVariant.CREATIVE && actor.isCreative(), "creative variant survives restart");
                        }
                        check(!Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id + ".dat")), "no parallel vanilla playerdata save");
                    }
                    manager.ids().forEach(manager::deactivate);
                }
                if (ticks == 220) {
                    check(manager.activeCount() == 0, "all restored bodies deactivated");
                    System.out.println("PIGMEE_RESTART_VERIFY_PASS: three variants, stable IDs, one body each, separate inventory/equipment/health/food, ticks, no vanilla playerdata");
                    server.halt(false);
                }
            } else if (phase.equals("crash")) {
                if (ticks == 1) {
                    var ids = Files.readAllLines(server.getWorldPath(LevelResource.ROOT).resolve("pigmee-probe-ids.txt"));
                    check(ids.size() == 3 && manager.ids().size() == 3 && manager.activeCount() == 0,
                            "crash injection only follows the disposable three-actor restart fixture");
                    var actor = manager.activate(UUID.fromString(ids.getFirst()));
                    actor.getInventory().setItem(0, new ItemStack(Items.GOLD_INGOT, 64));
                }
                if (ticks == 30) {
                    check(Files.exists(server.getWorldPath(LevelResource.ROOT).resolve("data/pigmeecraft_pigmee_p0.running")),
                            "crash guard durable before mutable inventory exists");
                    System.out.println("PIGMEE_CRASH_INJECTION_EXPECTED_EXIT_86: terminate only this disposable probe JVM without save hooks");
                    System.out.flush();
                    Runtime.getRuntime().halt(86);
                }
            } else if (phase.equals("verify_crash")) {
                if (ticks == 30) {
                    check(manager.ids().size() == 3 && manager.activeCount() == 0, "hard crash restores no spendable body");
                    for (UUID id : manager.ids()) {
                        check(manager.status(id).contains("QUARANTINED"), "even stale dormant snapshots remain quarantined");
                        boolean denied = false;
                        try { manager.activate(id); } catch (IllegalStateException expected) { denied = true; }
                        check(denied && level.getEntity(id) == null, "quarantine cannot silently reactivate old inventory");
                    }
                    System.out.println("PIGMEE_CRASH_RECOVERY_PASS: real hard-stop guard blocks all stale inventories and duplicate bodies");
                    server.halt(false);
                }
            } else throw new IllegalArgumentException("Unknown restart phase " + phase);
            if (ticks > 400) throw new AssertionError("probe exceeded tick budget");
        } catch (Throwable error) {
            failed = true;
            System.out.println("PIGMEE_RESTART_FAIL: " + error);
            error.printStackTrace();
            server.halt(false);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void recoveryRestart(String phase, PigmeeActorManager manager,
            net.minecraft.server.level.ServerLevel level) throws java.io.IOException {
        var server = level.getServer();
        if (phase.equals("recovery_prepare") && ticks == 20) {
            var floor = new BlockPos(13312, 99, 13312);
            PigmeeCarrierGameTests.buildSpace(level, floor);
            var owner = new ControllerPrincipal(level);
            PigmeeCarrierGameTests.standNear(owner, level, floor);
            owner.setItemInHand(InteractionHand.MAIN_HAND, PigmeeItems.PIGMEE_REMOTE_CONTROL.toStack());
            var actor = manager.create(owner.getUUID(), level, Vec3.atBottomCenterOf(floor.above()), 0);
            PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
            actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            var rule = level.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
            rule.set(true, server);
            try { actor.hurt(level.damageSources().genericKill(), 1000); }
            finally { rule.set(false, server); }
            // Keep the principal until the native death and snapshot settle.
            recoveryOwner = owner;
            return;
        }
        if (ticks != 30) return;
        var actorId = manager.ids().getFirst();
        var owner = recoveryOwner == null ? new ControllerPrincipal(level) : recoveryOwner;
        if (recoveryOwner == null) {
            var path = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(owner.getStringUUID() + ".dat");
            owner.load(NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap()));
        }
        check(manager.activeCount() == 0 && manager.death(actorId) != null, "one settled death stays in the workstation store");
        if (phase.equals("recovery_prepare")) {
            for (int slot = 1; slot < 36; slot++) owner.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
            owner.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 60));
            var claim = manager.recoverDeathInventory(owner, actorId);
            check(claim.received() == 4 && claim.remaining() == 3, "first claim commits four out of seven");
            var source = server.getWorldPath(LevelResource.ROOT).resolve("data/" + PigmeeActorStore.KEY + ".dat");
            var file = NbtIo.readCompressed(source, NbtAccounter.unlimitedHeap());
            var rows = file.getCompound("data").getList("Actors", net.minecraft.nbt.Tag.TAG_COMPOUND);
            check(rows.size() == 1 && rows.getCompound(0).getString("State").equals("DEAD"),
                    "death source already persisted before the next world save");
        } else if (phase.equals("recovery_crash")) {
            check(owner.getInventory().countItem(Items.DIAMOND) == 64, "first claim persisted before restart");
            owner.getInventory().setItem(2, ItemStack.EMPTY);
            var claim = manager.recoverDeathInventory(owner, actorId);
            check(claim.received() == 3 && claim.remaining() == 0 && owner.getInventory().countItem(Items.DIAMOND) == 67,
                    "second claim pays only the remainder");
            System.out.println("PIGMEE_RESTART_RECOVERY_CRASH_PASS");
            System.out.flush();
            Runtime.getRuntime().halt(86);
        } else {
            check(phase.equals("recovery_verify") && owner.getInventory().countItem(Items.DIAMOND) == 67,
                    "owner's complete award survived termination after the atomic write");
            var claim = manager.recoverDeathInventory(owner, actorId);
            check(claim.received() == 0 && claim.remaining() == 0, "replay after hard stop pays nothing");
        }
        owner.getAdvancements().stopListening();
        owner.getTextFilter().leave();
        System.out.println("PIGMEE_RESTART_" + phase.toUpperCase(java.util.Locale.ROOT) + "_PASS");
        server.halt(false);
    }

    private static void carrierRestart(String phase, PigmeeActorManager manager,
            net.minecraft.server.level.ServerLevel overworld) throws java.io.IOException {
        if (ticks != 30) return;
        var server = overworld.getServer();
        var nether = server.getLevel(Level.NETHER);
        var hand = InteractionHand.MAIN_HAND;
        var owner = new ControllerPrincipal(overworld);
        var floor = new BlockPos(13248, 99, 13248);
        var carrierSave = server.getWorldPath(LevelResource.ROOT).resolve("pigmee-carrier-probe.dat");
        if (phase.equals("carrier_pack")) {
            check(manager.ids().isEmpty(), "carrier probe requires a fresh world");
            PigmeeCarrierGameTests.buildSpace(overworld, floor);
            PigmeeCarrierGameTests.standNear(owner, overworld, floor);
            var actor = manager.activate(manager.prepare(owner.getUUID(), overworld, Vec3.atBottomCenterOf(floor.above()),
                    0, PigmeeVariant.CREATIVE).id);
            actor.getInventory().setItem(0, new ItemStack(Items.EMERALD, 13));
            owner.setItemInHand(hand, com.moakiee.pigmeecraft.registry.PigmeeItems.PIGMEE_CARRIER.toStack());
            owner.interactOn(actor, hand);
            check(manager.active(actor.getUUID()) == null && PigmeeCarrierItem.claim(owner.getMainHandItem()) != null,
                    "real pack leaves one claim and no live body");
        } else {
            var saved = NbtIo.readCompressed(carrierSave, NbtAccounter.unlimitedHeap());
            owner.setItemInHand(hand, ItemStack.parse(overworld.registryAccess(), saved.getCompound("Stack")).orElseThrow());
            var claim = PigmeeCarrierItem.claim(owner.getMainHandItem());
            check(claim != null && manager.ids().size() == 1 && manager.activeCount() == 0, "one on-disk carrier and identity");
            var record = manager.store.records.get(claim.actor());
            check(claim.token().equals(record.carrierToken), "saved item claim matches world token");
            if (phase.equals("carrier_verify_crash")) {
                check(record.state == PigmeeActorStore.State.QUARANTINED, "unclean restart quarantines saved carrier");
                PigmeeCarrierGameTests.standNear(owner, overworld, floor);
                PigmeeCarrierGameTests.click(owner, hand, floor);
                check(manager.activeCount() == 0 && overworld.getEntity(claim.actor()) == null
                                && nether.getEntity(claim.actor()) == null, "crash does not replay deployment");
            } else {
                check(record.state == PigmeeActorStore.State.CARRIED, "clean restart keeps body carried");
                var destination = phase.equals("carrier_deploy") ? nether : overworld;
                PigmeeCarrierGameTests.buildSpace(destination, floor);
                PigmeeCarrierGameTests.standNear(owner, destination, floor);
                PigmeeCarrierGameTests.click(owner, hand, floor);
                var actor = manager.active(claim.actor());
                check(actor != null && actor.serverLevel() == destination && actor.isCreative()
                        && actor.getInventory().getItem(0).getCount() == 13
                        && PigmeeCarrierItem.empty(owner.getMainHandItem()), "original creative body deploys from disk exactly once");
                if (phase.equals("carrier_crash")) {
                    actor.getInventory().setItem(0, ItemStack.EMPTY);
                    check(Files.exists(overworld.getServer().getWorldPath(LevelResource.ROOT)
                            .resolve("data/pigmeecraft_pigmee_p0.running")), "crash marker precedes deployment");
                    System.out.println("PIGMEE_RESTART_CARRIER_CRASH_PASS");
                    System.out.flush();
                    Runtime.getRuntime().halt(86);
                }
                owner.interactOn(actor, hand);
                var repacked = PigmeeCarrierItem.claim(owner.getMainHandItem());
                check(repacked != null && repacked.actor().equals(claim.actor()) && !repacked.token().equals(claim.token()),
                        "repacking keeps the identity and rotates its token");
            }
        }
        if (!phase.equals("carrier_verify_crash")) {
            var saved = new CompoundTag();
            saved.put("Stack", owner.getMainHandItem().save(overworld.registryAccess()));
            NbtIo.writeCompressed(saved, carrierSave);
        }
        owner.getAdvancements().stopListening();
        owner.getTextFilter().leave();
        System.out.println("PIGMEE_RESTART_" + phase.toUpperCase(java.util.Locale.ROOT) + "_PASS");
        server.halt(false);
    }

    private static void mekanismRestart(String phase, PigmeeActorManager manager,
            net.minecraft.server.level.ServerLevel level) throws java.io.IOException {
        if (ticks != 30) return;
        var server = level.getServer();
        var file = server.getWorldPath(LevelResource.ROOT).resolve("pigmee-mekanism-probe.txt");
        boolean loaded = net.neoforged.fml.ModList.get().isLoaded("mekanism");
        if (phase.equals("mekanism_expose")) {
            check(loaded && manager.ids().isEmpty(), "Mekanism starts in a fresh world");
            var actor = manager.create(OWNER, level, Vec3.atBottomCenterOf(level.getSharedSpawnPos().above(2)), 0);
            var radiation = mekanism.api.radiation.IRadiationManager.INSTANCE;
            radiation.radiate(actor, 0.01);
            double dose = actor.getCapability(mekanism.common.capabilities.Capabilities.RADIATION_ENTITY).getRadiation();
            check(dose > radiation.baselineRadiation(), "native dose applied to the actor");
            actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 11));
            manager.deactivate(actor.getUUID());
            Files.write(file, java.util.List.of(actor.getUUID().toString(), Double.toString(dose)));
        } else {
            var saved = Files.readAllLines(file);
            var id = UUID.fromString(saved.getFirst());
            var actor = manager.activate(id);
            check(manager.ids().size() == 1 && actor.getUUID().equals(id) && actor.owner().equals(OWNER),
                    "same actor identity survives the restart");
            var stack = actor.getInventory().getItem(0);
            if (phase.equals("mekanism_remove")) {
                check(!loaded && stack.is(Items.DIAMOND) && stack.getCount() == 11, "actor inventory loads without Mekanism");
                stack.shrink(2);
            } else if (phase.equals("mekanism_restore")) {
                check(loaded && stack.is(Items.DIAMOND) && stack.getCount() == 9, "inventory changes survive reinstallation");
                var dose = actor.getCapability(mekanism.common.capabilities.Capabilities.RADIATION_ENTITY).getRadiation();
                check(dose == Double.parseDouble(saved.get(1)), "native radiation dose survives missing mod and reload");
            } else throw new AssertionError("Unknown Mekanism restart phase " + phase);
            manager.deactivate(id);
        }
        System.out.println("PIGMEE_RESTART_" + phase.toUpperCase(java.util.Locale.ROOT) + "_PASS");
        server.halt(false);
    }

    private static void curios(String phase, PigmeeActorManager manager, net.minecraft.server.level.ServerLevel level) throws java.io.IOException {
        if (ticks != 30) return;
        var server = level.getServer();
        var file = server.getWorldPath(LevelResource.ROOT).resolve("pigmee-curios-probe.txt");
        boolean loaded = net.neoforged.fml.ModList.get().isLoaded("curios");
        var flying = com.moakiee.pigmeecraft.registry.PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get();
        if (phase.equals("curios_equip")) {
            check(loaded && manager.ids().isEmpty(), "Curios starts in a new world");
            var base = new BlockPos(12004, 96, 12002);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 4; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            var actor = manager.create(OWNER, level, Vec3.atBottomCenterOf(base), 0);
            var head = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(actor).orElseThrow().getStacksHandler("head").orElseThrow();
            var stack = flying.getDefaultInstance();
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Curios restart marker"));
            head.getStacks().setStackInSlot(0, stack);
            actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 11));
            manager.deactivate(actor.getUUID());
            Files.writeString(file, actor.getUUID().toString());
        } else {
            var id = UUID.fromString(Files.readString(file));
            var actor = manager.activate(id);
            check(actor.getUUID().equals(id) && actor.owner().equals(OWNER) && manager.ids().size() == 1, "exactly one actor with original identity");
            var record = manager.store.records.get(id);
            var key = net.neoforged.neoforge.attachment.AttachmentHolder.ATTACHMENTS_NBT_KEY;
            if (phase.equals("curios_remove")) {
                check(!loaded && !actor.mayFly() && actor.getInventory().getItem(0).getCount() == 11, "plain inventory restores without Curios");
                var before = record.playerData.getCompound(key).get("curios:inventory").copy();
                actor.getInventory().getItem(0).shrink(2);
                manager.deactivate(id);
                check(before.equals(record.playerData.getCompound(key).get("curios:inventory")), "missing attachment data survives native re-save");
            } else if (phase.equals("curios_restore")) {
                check(loaded && actor.getInventory().getItem(0).is(Items.DIAMOND) && actor.getInventory().getItem(0).getCount() == 9, "intermediate inventory change survives reload");
                var head = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(actor).orElseThrow().getStacksHandler("head").orElseThrow();
                var stack = head.getStacks().getStackInSlot(0);
                check(stack.is(flying) && stack.getCount() == 1 && stack.getHoverName().getString().equals("Curios restart marker")
                        && actor.getInventory().countItem(flying) == 0, "exact curio and components restored once to its original slot");
                manager.deactivate(id);
            } else throw new AssertionError("Unknown Curios restart phase " + phase);
        }
        System.out.println("PIGMEE_RESTART_" + phase.toUpperCase(java.util.Locale.ROOT) + "_PASS");
        server.halt(false);
    }

    private static void capacity(String phase, PigmeeActorManager manager, net.minecraft.server.level.ServerLevel level) throws java.io.IOException {
        var server = level.getServer(); var file = server.getWorldPath(LevelResource.ROOT).resolve("pigmee-capacity-probe.txt");
        if (phase.equals("prepare_capacity")) {
            if (ticks == 1) {
                check(manager.ids().isEmpty(), "capacity restart uses a fresh world");
                for (int x = 12000; x < 12032; x++) for (int z = 12000; z < 12008; z++) {
                    level.setBlockAndUpdate(new BlockPos(x, 95, z), Blocks.STONE.defaultBlockState());
                    for (int y = 96; y <= 102; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                }
                var rows = new java.util.ArrayList<String>(); var secondOwner = UUID.fromString("756002d4-7317-425e-9d4d-2b9ddaa71151");
                for (int i = 0; i < 10; i++) {
                    var owner = i % 2 == 0 ? OWNER : secondOwner; var variant = PigmeeVariant.values()[i % 3];
                    PigmeeServerPlayer actor;
                    if (i == 0) {
                        var source = new BlockPos(12004, 96, 12002); level.setBlockAndUpdate(source, com.moakiee.pigmeecraft.registry.PigmeeFumos.PIGMEE_FUMO.get().defaultBlockState());
                        var principal = new CapacityPrincipal(level); principal.moveTo(12004.5, 96, 12000.5, 0, 0);
                        try { actor = PigmeeFumoActivation.activate(principal, source); }
                        finally { principal.getAdvancements().stopListening(); principal.getTextFilter().leave(); }
                        level.setBlockAndUpdate(source, com.moakiee.pigmeecraft.registry.PigmeeFumos.PIGMEE_FUMO.get().defaultBlockState());
                        var replacement = (com.moakiee.pigmeecraft.blockentity.FumoBlockEntity) level.getBlockEntity(source);
                        replacement.setCustomName(net.minecraft.network.chat.Component.literal("Capacity replacement")); replacement.toggleSpinning();
                    } else actor = manager.activate(manager.prepare(owner, level, new Vec3(12004.5 + i * 2, 96, 12002.5), 0, variant).id);
                    actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, i + 1));
                    if (i >= 8) manager.deactivate(actor.getUUID());
                    rows.add(actor.getUUID() + "\t" + owner + "\t" + variant + "\t" + (i + 1) + "\t" + (i >= 8 ? "DORMANT" : "ACTIVE"));
                }
                Files.write(file, rows);
            }
            if (ticks == 100) {
                check(manager.ids().size() == 10 && manager.activeCount() == 8, "ten identities, eight active and two dormant before disk save");
                System.out.println("PIGMEE_CAPACITY_RESTART_PREPARE_PASS: ten identities, two owners, three variants, distinct inventory counts, eight active and two dormant"); server.halt(false);
            }
        } else {
            if (ticks == 100) {
                var rows = Files.readAllLines(file); check(rows.size() == 10 && manager.ids().size() == 10 && manager.activeCount() == 8, "expanded schema restores exactly eight bodies and ten records");
                for (var row : rows) {
                    var fields = row.split("\t"); var id = UUID.fromString(fields[0]); var owner = UUID.fromString(fields[1]);
                    check(manager.status(id).contains(fields[4]), "saved active/dormant status survives restart");
                    var actor = manager.activate(id);
                    check(actor.getUUID().equals(id) && level.getEntity(id) == actor && manager.activate(id) == actor, "stable UUID has one admitted body");
                    check(actor.owner().equals(owner) && actor.variant() == PigmeeVariant.valueOf(fields[2]), "owner and variant remain separate across ten identities");
                    check(actor.getInventory().getItem(0).is(Items.DIAMOND) && actor.getInventory().getItem(0).getCount() == Integer.parseInt(fields[3]), "each inventory count survives real disk restart");
                    check(!Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id + ".dat")), "ten identities have no vanilla playerdata duplicate");
                }
                check(manager.activeCount() == 10, "both dormant identities reactivate within active quota"); manager.ids().forEach(manager::deactivate);
                var replacement = (com.moakiee.pigmeecraft.blockentity.FumoBlockEntity) level.getBlockEntity(new BlockPos(12004, 96, 12002));
                var original = manager.store.records.get(UUID.fromString(rows.getFirst().split("\t")[0])).origin.getCompound("BlockEntity");
                check(replacement != null && replacement.isSpinning() && replacement.getCustomName().getString().equals("Capacity replacement")
                        && !replacement.workstationSourceId().equals(original.getUUID(com.moakiee.pigmeecraft.blockentity.FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID)), "new Fumo source identity and contents survive disk restart without quarantining original actor");
            }
            if (ticks == 180) {
                check(manager.activeCount() == 0, "all ten loading sources detached");
                System.out.println("PIGMEE_CAPACITY_RESTART_VERIFY_PASS: ten stable UUIDs, two owners, three variants, exact inventory counts, active/dormant recovery, one body each"); server.halt(false);
            }
        }
        if (ticks > 400) throw new AssertionError("capacity restart exceeded tick budget");
    }

    private static final class ControllerPrincipal extends net.minecraft.server.level.ServerPlayer {
        ControllerPrincipal(net.minecraft.server.level.ServerLevel level) {
            super(level.getServer(), level, new com.mojang.authlib.GameProfile(OWNER, "ControllerRestartQA"), net.minecraft.server.level.ClientInformation.createDefault());
            connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                    new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), this,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(getGameProfile(), false)) {
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener listener) { }
            };
        }
        @Override protected int getPermissionLevel() { return 0; }
        @Override public BlockPos adjustSpawnLocation(net.minecraft.server.level.ServerLevel level, BlockPos pos) { return pos; }
    }

    private static final class CapacityPrincipal extends net.minecraft.server.level.ServerPlayer {
        CapacityPrincipal(net.minecraft.server.level.ServerLevel level) { super(level.getServer(), level, new com.mojang.authlib.GameProfile(OWNER, "CapacityQA"), net.minecraft.server.level.ClientInformation.createDefault()); }
        @Override protected int getPermissionLevel() { return 2; }
        @Override public BlockPos adjustSpawnLocation(net.minecraft.server.level.ServerLevel level, BlockPos pos) { return pos; }
    }
}

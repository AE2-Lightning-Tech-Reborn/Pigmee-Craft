package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeEffects;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_equipment")
@PrefixGameTestTemplate(false)
public final class PigmeeEquipmentGameTests {
    private static int nextFixture;

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void frostProtectsNativeBodyAndUnarmedAttack(GameTestHelper h) {
        var f = new Fixture(h);
        var frost = AnvilPigmees.item(Variant.FROST).getDefaultInstance();
        frost.enchant(f.level.holderLookup(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
        f.actor.setItemSlot(EquipmentSlot.HEAD, frost);
        h.assertTrue(!f.actor.hurt(f.level.damageSources().freeze(), 4) && f.actor.getHealth() == 20,
                "frost protects the actual workstation body");
        f.actor.setTicksFrozen(100); f.actor.igniteForSeconds(3);
        var cow = EntityType.COW.create(f.level); cow.setNoAi(true); cow.setNoGravity(true);
        cow.moveTo(f.base.getX() + .5, 100, f.base.getZ() + 2.5, 0, 0); f.level.addFreshEntity(cow);
        h.startSequence().thenIdle(5).thenWaitUntil(() -> h.assertTrue(f.level.getEntitiesOfClass(
                net.minecraft.world.entity.animal.Cow.class, f.actor.getBoundingBox().inflate(4)).contains(cow), "native target is queryable"))
                .thenExecute(() -> {
                    h.assertTrue(!f.actor.isOnFire() && f.actor.getTicksFrozen() == 0, "native player tick applies equipped frost");
                    h.assertTrue(AnvilPigmeeEffects.unarmedAttackBonus(f.actor) == 3, "actor equipment supplies enchantment bonus");
                    h.assertTrue(f.act(0, PigmeeNativeActions.ATTACK, 15), "native attack accepted");
                    h.assertTrue(cow.getHealth() <= 6 && f.lease.actionResult.equals("attacked"), "native attack uses frost unarmed bonus");
                    cow.discard(); f.finish();
                });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void emberContinuousUseStopsWithHeartbeat(GameTestHelper h) {
        var f = new Fixture(h);
        f.actor.setItemInHand(InteractionHand.MAIN_HAND, AnvilPigmees.item(Variant.EMBER).getDefaultInstance());
        h.runAfterDelay(3, () -> {
            f.heartbeat(0); h.assertTrue(f.act(0, PigmeeNativeActions.USE_MAIN, -60) && f.actor.isUsingItem(), "native ember use starts");
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(!f.actor.isUsingItem() && f.actor.getMainHandItem().getCount() == 1,
                    "lost heartbeat stops continuous fire without consuming held equipment"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void chargedThrowOnlyConsumesActorItemAndTimeoutDoesNotThrow(GameTestHelper h) {
        var f = new Fixture(h);
        if (!AnvilPigmees.loaded()) { f.finish(); return; }
        var stack = AnvilPigmees.item(Variant.TRANSCENDENT).getDefaultInstance();
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Remote shot"));
        var replacement = stack.copy();
        f.actor.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.runAfterDelay(3, () -> { f.heartbeat(0); f.act(0, PigmeeNativeActions.USE_MAIN, -60); });
        for (int tick = 7; tick <= 23; tick += 4) {
            int sequence = tick; h.runAfterDelay(tick, () -> f.heartbeat(sequence));
        }
        h.runAfterDelay(25, () -> {
            h.assertTrue(f.actor.isUsingItem() && f.actor.getTicksUsingItem() >= 20, "native charge completed");
            f.act(1, PigmeeNativeActions.RELEASE_USE, -60);
            h.assertTrue(f.actor.getMainHandItem().isEmpty(), "one shot consumes actor item once");
            h.assertTrue(f.level.getEntitiesOfClass(net.minecraft.world.entity.item.FallingBlockEntity.class,
                    f.actor.getBoundingBox().inflate(8)).stream().anyMatch(e -> e.getBlockState().is(AnvilPigmees.block(Variant.TRANSCENDENT))),
                    "native thrown pigmee exists");
            f.actor.setItemInHand(InteractionHand.MAIN_HAND, replacement);
        });
        h.runAfterDelay(28, () -> { f.heartbeat(28); f.act(2, PigmeeNativeActions.USE_MAIN, -60); });
        for (int tick = 32; tick <= 48; tick += 4) {
            int sequence = tick; h.runAfterDelay(tick, () -> f.heartbeat(sequence));
        }
        h.runAfterDelay(57, () -> {
            h.assertTrue(!f.actor.isUsingItem() && f.actor.getMainHandItem().getCount() == 1,
                    "heartbeat loss aborts a fully charged throw without release side effects"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void smithingResultUsesNativeMenuAndReturnsCursorOnRelease(GameTestHelper h) {
        var f = new Fixture(h);
        var pos = f.base.east(); f.level.setBlockAndUpdate(pos, Blocks.SMITHING_TABLE.defaultBlockState());
        var menu = new SmithingMenu(1, f.actor.getInventory(), ContainerLevelAccess.create(f.level, pos));
        f.actor.containerMenu = menu;
        menu.getSlot(0).set(AnvilPigmees.item(Variant.TRANSCENDENT).getDefaultInstance());
        menu.getSlot(1).set(Items.DIAMOND_SWORD.getDefaultInstance()); menu.getSlot(2).set(Items.NETHERITE_INGOT.getDefaultInstance());
        menu.createResult();
        h.assertTrue(menu.getSlot(3).getItem().is(Items.NETHERITE_SWORD), "pigmee template resolves native smithing recipe");
        f.actor.beginAction(() -> true);
        try { h.assertTrue(f.lease.menus.adopt(), "native smithing menu bridged"); } finally { f.actor.endAction(); }
        h.runAfterDelay(3, () -> {
            f.heartbeat(0); var s = f.lease.menus.snapshot();
            h.assertTrue(f.manager.controls().menuClick(f.owner, new PigmeeMenuClickPacket(s.token(), s.menuToken(), s.revision(), 0, 3, 0, ClickType.PICKUP.ordinal())),
                    "native result pickup accepted");
            h.assertTrue(menu.getCarried().is(Items.NETHERITE_SWORD) && menu.getSlot(1).getItem().isEmpty()
                    && menu.getSlot(2).getItem().isEmpty(), "native result consumes input once");
            f.manager.controls().release(f.owner, f.lease.token);
            h.assertTrue(f.actor.getInventory().hasAnyMatching(sword -> sword.is(Items.NETHERITE_SWORD))
                    && f.actor.inventoryMenu.getCarried().isEmpty(), "release returns smithing cursor to proxy");
            f.finish();
        });
    }

    private static final class Fixture {
        final ServerLevel level; final GameTestHelper h; final PigmeeActorManager manager;
        final BlockPos base; final ServerPlayer owner; final PigmeeServerPlayer actor;
        final PigmeeControlLeases.Lease lease; final ListTag ownerInventory;
        Fixture(GameTestHelper h) {
            this.h = h; level = h.getLevel(); manager = PigmeeWorkstationRuntime.manager(level.getServer());
            base = new BlockPos(66008 + nextFixture++ * 32, 100, 66008);
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 6; z++) {
                level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y <= 5; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            owner = new Principal(level); owner.moveTo(base.getX() + .5, 100, base.getZ() - 1.5, 0, 0);
            actor = manager.create(owner.getUUID(), level, Vec3.atBottomCenterOf(base), 0);
            owner.setItemInHand(InteractionHand.MAIN_HAND, PigmeeItems.PIGMEE_REMOTE_CONTROL.get().getDefaultInstance());
            owner.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 19));
            PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
            owner.moveTo(base.getX() + .5, 100, base.getZ() - 3.5, 0, 0);
            ownerInventory = owner.getInventory().save(new ListTag()); lease = manager.controls().acquire(owner, actor.getUUID());
        }
        void heartbeat(int sequence) { manager.controls().input(owner, lease.token, sequence, 0, 0, -60); }
        boolean act(int sequence, int action, float pitch) { return manager.controls().action(owner, lease.token, sequence, action, 0, 0, pitch); }
        void finish() {
            manager.controls().release(owner, lease.token);
            h.assertTrue(owner.getInventory().save(new ListTag()).equals(ownerInventory) && owner.getHealth() == 20, "owner resources remain independent");
            manager.deactivate(actor.getUUID()); h.succeed();
        }
    }
    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level) { super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "EquipmentQA"), ClientInformation.createDefault()); }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}

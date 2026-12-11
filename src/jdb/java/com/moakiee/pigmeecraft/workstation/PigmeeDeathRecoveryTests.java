package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_recovery")
@PrefixGameTestTemplate(false)
public final class PigmeeDeathRecoveryTests {
    @GameTest(template = "empty", timeoutTicks = 140)
    public static void claimsOnlyWhatFitsAndSurvivesReload(GameTestHelper helper) {
        var f = new Fixture(helper, 79552);
        f.actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
        f.actor.setItemSlot(EquipmentSlot.CHEST, Items.IRON_CHESTPLATE.getDefaultInstance());
        f.actor.getEnderChestInventory().setItem(3, new ItemStack(Items.EMERALD, 11));
        if (f.curios) {
            var head = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(f.actor).orElseThrow()
                    .getStacksHandler("head").orElseThrow();
            head.getStacks().setStackInSlot(0, PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.toStack());
            head.getCosmeticStacks().setStackInSlot(0, PigmeeFumos.PIGMEE_FUMO_ITEM.toStack());
        }
        // Exactly four matching items fit before the other inventory slots are emptied.
        for (int slot = 1; slot < 36; slot++) f.owner.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        f.owner.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 60));
        f.kill(true, () -> {
            var id = f.actor.getUUID();
            var stranger = new Principal(f.level, UUID.randomUUID());
            stranger.setItemInHand(InteractionHand.MAIN_HAND, f.owner.getMainHandItem().copy());
            try {
                f.manager.recoverDeathInventory(stranger, id);
                helper.fail("a copied remote must not authorize a different player");
            } catch (IllegalStateException expected) { }
            int total = f.curios ? 21 : 19;
            var remote = f.owner.getMainHandItem();
            f.owner.setShiftKeyDown(true);
            remote.getItem().use(f.level, f.owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(f.owner.getInventory().countItem(Items.DIAMOND) == 64, "partial native use fills the first stack");
            var full = f.manager.recoverDeathInventory(f.owner, id);
            helper.assertTrue(full.received() == 0 && full.remaining() == total - 4, "full inventory keeps exact remainder available");
            var reloaded = f.reloadOwner();
            reloaded.getInventory().setItem(1, ItemStack.EMPTY);
            for (int slot = 2; slot <= 7; slot++) reloaded.getInventory().setItem(slot, ItemStack.EMPTY);
            var claim = f.manager.recoverDeathInventory(reloaded, id);
            helper.assertTrue(claim.received() == total - 4 && claim.remaining() == 0
                            && reloaded.getInventory().countItem(Items.DIAMOND) == 3
                            && reloaded.getInventory().countItem(Items.EMERALD) == 11
                            && reloaded.getInventory().countItem(Items.IRON_CHESTPLATE) == 1,
                    "saved owner receipt resumes the exact remainder including armor and Ender inventory");
            if (f.curios) helper.assertTrue(reloaded.getInventory().countItem(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get()) == 1
                            && reloaded.getInventory().countItem(PigmeeFumos.PIGMEE_FUMO_ITEM.get()) == 1,
                    "functional and cosmetic Curios remain recoverable");
            var primary = f.level.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR)
                    .resolve(f.owner.getStringUUID() + ".dat");
            try { java.nio.file.Files.writeString(primary, "corrupt primary"); }
            catch (java.io.IOException failure) { throw new AssertionError(failure); }
            var backup = f.reloadOwner();
            helper.assertTrue(backup.getInventory().countItem(Items.DIAMOND) == 3,
                    "vanilla fallback keeps the same inventory as its recovery receipt");
            var again = f.manager.recoverDeathInventory(backup, id);
            helper.assertTrue(again.received() == 0 && again.remaining() == 0 && f.manager.death(id) != null,
                    "replaying after a second independent load spends nothing and keeps the death record");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeDropsAreNotPaidAgain(GameTestHelper helper) {
        var f = new Fixture(helper, 79808);
        f.actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
        f.kill(false, () -> {
            var result = f.manager.recoverDeathInventory(f.owner, f.actor.getUUID());
            helper.assertTrue(result.received() == 0 && result.remaining() == 0
                    && f.owner.getInventory().countItem(Items.DIAMOND) == 0, "ordinary death settles the diamonds as drops only");
            helper.succeed();
        });
    }

    private static final class Fixture {
        final GameTestHelper helper;
        final ServerLevel level;
        final Principal owner;
        final PigmeeActorManager manager;
        final PigmeeServerPlayer actor;
        final boolean curios = ModList.get().isLoaded("curios");

        Fixture(GameTestHelper helper, int coordinate) {
            this.helper = helper;
            level = helper.getLevel();
            var floor = new BlockPos(coordinate, 99, coordinate);
            PigmeeCarrierGameTests.buildSpace(level, floor);
            owner = new Principal(level, UUID.randomUUID());
            PigmeeCarrierGameTests.standNear(owner, level, floor);
            owner.setItemInHand(InteractionHand.MAIN_HAND, PigmeeItems.PIGMEE_REMOTE_CONTROL.toStack());
            manager = PigmeeWorkstationRuntime.manager(level.getServer());
            actor = manager.create(owner.getUUID(), level, Vec3.atBottomCenterOf(floor.above()), 0);
            PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
        }

        void kill(boolean keep, Runnable whenSettled) {
            var rule = level.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
            boolean prior = rule.get();
            rule.set(keep, level.getServer());
            try { actor.hurt(level.damageSources().genericKill(), 1000); }
            finally { rule.set(prior, level.getServer()); }
            helper.startSequence().thenWaitUntil(() ->
                    helper.assertTrue(manager.death(actor.getUUID()) != null, "death is settled")).thenExecute(whenSettled);
        }

        Principal reloadOwner() {
            var loaded = new Principal(level, owner.getUUID());
            helper.assertTrue(level.getServer().getPlayerList().load(loaded).isPresent(), "recovery must save real playerdata");
            return loaded;
        }
    }

    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level, UUID id) {
            super(level.getServer(), level, new GameProfile(id, "RecoveryQA"), ClientInformation.createDefault());
            connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), this,
                    CommonListenerCookie.createInitial(getGameProfile(), false)) {
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener callback) { }
            };
        }

        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
        @Override public void displayClientMessage(net.minecraft.network.chat.Component message, boolean actionBar) { }
    }
}

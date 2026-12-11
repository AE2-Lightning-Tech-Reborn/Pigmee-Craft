package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_carrier")
@PrefixGameTestTemplate(false)
public final class PigmeeCarrierGameTests {
    @GameTest(template = "empty", timeoutTicks = 140)
    public static void packsOriginalInventoryAndDeploysInNether(GameTestHelper h) {
        var origin = h.getLevel();
        var nether = origin.getServer().getLevel(Level.NETHER);
        var floor = new BlockPos(78720, 99, 78720);
        buildSpace(origin, floor);
        buildSpace(nether, floor);
        var owner = new Principal(origin);
        standNear(owner, origin, floor);
        owner.setGameMode(GameType.SURVIVAL);
        var stranger = new Principal(origin);
        standNear(stranger, origin, floor);
        var manager = PigmeeWorkstationRuntime.manager(origin.getServer());
        var actor = manager.activate(manager.prepare(owner.getUUID(), origin, Vec3.atBottomCenterOf(floor.above()),
                0, PigmeeVariant.HYPERDIMENSIONAL).id);
        var id = actor.getUUID();
        actor.setHealth(12);
        actor.getFoodData().setFoodLevel(9);
        actor.getEnderChestInventory().setItem(2, Items.ENDER_PEARL.getDefaultInstance());
        owner.setItemInHand(InteractionHand.MAIN_HAND, PigmeeItems.PIGMEE_REMOTE_CONTROL.toStack());
        PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
        var lease = manager.controls().acquire(owner, id);
        lease.menus.inventory();
        actor.inventoryMenu.setCarried(new ItemStack(Items.DIAMOND, 7));
        stranger.setItemInHand(InteractionHand.OFF_HAND, PigmeeItems.PIGMEE_CARRIER.toStack());
        stranger.interactOn(actor, InteractionHand.OFF_HAND);
        h.assertTrue(manager.active(id) == actor && PigmeeCarrierItem.empty(stranger.getOffhandItem()),
                "stranger cannot pack a body");
        owner.setItemInHand(InteractionHand.OFF_HAND, PigmeeItems.PIGMEE_CARRIER.toStack());
        owner.interactOn(actor, InteractionHand.OFF_HAND);
        var carrier = owner.getOffhandItem();
        var copied = carrier.copy();
        h.assertTrue(PigmeeCarrierItem.claim(carrier).actor().equals(id)
                        && manager.active(id) == null && origin.getEntity(id) == null
                        && manager.controls().count() == 0 && manager.death(id) == null,
                "capture revokes control, removes the original body and keeps its authoritative identity");
        denied(h, () -> manager.activate(id), "ordinary activation cannot spend a carried body");
        standNear(stranger, nether, floor);
        stranger.setItemInHand(InteractionHand.OFF_HAND, copied);
        click(stranger, InteractionHand.OFF_HAND, floor);
        h.assertTrue(manager.active(id) == null, "carrier possession alone does not authorize deployment");
        standNear(owner, nether, floor);
        click(owner, InteractionHand.OFF_HAND, floor);
        var restored = manager.active(id);
        h.assertTrue(restored != null && nether.getEntity(id) == restored && origin.getEntity(id) == null
                        && restored.position().equals(Vec3.atBottomCenterOf(floor.above()))
                        && restored.variant() == PigmeeVariant.HYPERDIMENSIONAL && !restored.isCreative(),
                "owner deploys exactly one original survival body in the target dimension");
        h.assertTrue(restored.getInventory().countItem(Items.DIAMOND) == 7
                        && restored.getEnderChestInventory().getItem(2).is(Items.ENDER_PEARL)
                        && restored.getHealth() == 12 && restored.getFoodData().getFoodLevel() == 9
                        && PigmeeRemoteControlItem.bound(owner.getMainHandItem()).equals(id)
                        && PigmeeCarrierItem.empty(carrier) && owner.getInventory().countItem(Items.DIAMOND) == 0,
                "inventory, health, hunger, cursor and bound remote survive without paying out to the owner");
        owner.setItemInHand(InteractionHand.OFF_HAND, copied);
        click(owner, InteractionHand.OFF_HAND, floor.east());
        h.assertTrue(manager.active(id) == restored && nether.getEntity(id) == restored, "copy cannot deploy a second body");
        owner.setItemInHand(InteractionHand.OFF_HAND, carrier);
        owner.interactOn(restored, InteractionHand.OFF_HAND);
        var end = origin.getServer().getLevel(Level.END);
        buildSpace(end, floor);
        standNear(owner, end, floor);
        owner.setItemInHand(InteractionHand.OFF_HAND, copied);
        click(owner, InteractionHand.OFF_HAND, floor);
        h.assertTrue(manager.active(id) == null && nether.getEntity(id) == null,
                "an earlier token remains invalid after the same Pigmee is repacked");
        owner.setItemInHand(InteractionHand.OFF_HAND, carrier);
        click(owner, InteractionHand.OFF_HAND, floor);
        var inEnd = manager.active(id);
        h.assertTrue(inEnd != null && end.getEntity(id) == inEnd && inEnd.getInventory().countItem(Items.DIAMOND) == 7,
                "the current carrier restores the original body and inventory in the End");
        manager.deactivate(id);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void refusesBlockedPlacementAndCanReissueOrRetry(GameTestHelper h) {
        var level = h.getLevel();
        var floor = new BlockPos(78912, 99, 78912);
        buildSpace(level, floor);
        var owner = new Principal(level);
        standNear(owner, level, floor);
        owner.setGameMode(GameType.CREATIVE);
        var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        var actor = manager.create(owner.getUUID(), level, Vec3.atBottomCenterOf(floor.above()), 0);
        var id = actor.getUUID();
        owner.setItemInHand(InteractionHand.MAIN_HAND, PigmeeItems.PIGMEE_CARRIER.toStack());
        owner.interactOn(actor, InteractionHand.MAIN_HAND);
        var stale = owner.getMainHandItem().copy();
        owner.setItemInHand(InteractionHand.MAIN_HAND, PigmeeItems.PIGMEE_CARRIER.toStack());
        manager.reissueCarrier(owner, id);
        var replacement = owner.getMainHandItem();
        var token = PigmeeCarrierItem.claim(replacement).token();
        owner.setItemInHand(InteractionHand.MAIN_HAND, stale);
        click(owner, InteractionHand.MAIN_HAND, floor);
        h.assertTrue(manager.active(id) == null, "reissue invalidates the misplaced original claim");
        owner.setItemInHand(InteractionHand.MAIN_HAND, replacement);
        level.setBlockAndUpdate(floor.above(2), Blocks.STONE.defaultBlockState());
        click(owner, InteractionHand.MAIN_HAND, floor);
        h.assertTrue(manager.active(id) == null && PigmeeCarrierItem.claim(replacement).token().equals(token),
                "blocked headroom preserves the carrier");
        level.setBlockAndUpdate(floor.above(2), Blocks.AIR.defaultBlockState());
        Consumer<EntityJoinLevelEvent> deny = event -> {
            if (event.getEntity().getUUID().equals(id)) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(deny);
        try {
            click(owner, InteractionHand.MAIN_HAND, floor);
            h.assertTrue(manager.active(id) == null && manager.status(id).contains("CARRIED")
                            && PigmeeCarrierItem.claim(replacement).token().equals(token),
                    "native entity admission veto leaves the same claim available");
        } finally {
            NeoForge.EVENT_BUS.unregister(deny);
        }
        var snapshot = manager.store.save(new CompoundTag(), level.registryAccess());
        var loaded = PigmeeActorStore.FACTORY.deserializer().apply(snapshot, level.registryAccess());
        h.assertTrue(loaded.writable() && loaded.records.get(id).carrierToken.equals(token), "carrier survives save codec");
        var rows = snapshot.getList("Actors", Tag.TAG_COMPOUND);
        for (Tag entry : rows) {
            if (((CompoundTag) entry).getUUID("Id").equals(id)) ((CompoundTag) entry).remove("Carrier");
        }
        var corrupt = PigmeeActorStore.FACTORY.deserializer().apply(snapshot, level.registryAccess());
        h.assertTrue(!corrupt.writable() && corrupt.save(new CompoundTag(), level.registryAccess()).equals(snapshot),
                "malformed carried state preserves the original record");
        click(owner, InteractionHand.MAIN_HAND, floor);
        h.assertTrue(manager.active(id) != null && PigmeeCarrierItem.empty(replacement), "valid retry after veto");
        manager.deactivate(id);
        h.succeed();
    }

    static void click(ServerPlayer owner, InteractionHand hand, BlockPos floor) {
        var hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, .5, 0), Direction.UP, floor, false);
        owner.gameMode.useItemOn(owner, owner.level(), owner.getItemInHand(hand), hand, hit);
    }

    static void standNear(ServerPlayer owner, ServerLevel level, BlockPos floor) {
        owner.setServerLevel(level);
        owner.moveTo(floor.getX() + .5, floor.getY() + 1, floor.getZ() - 1.5, 0, 0);
    }

    static void buildSpace(ServerLevel level, BlockPos floor) {
        for (int x = -2; x <= 2; x++) for (int z = -3; z <= 2; z++) {
            var pos = floor.offset(x, 0, z);
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            for (int y = 1; y <= 3; y++) level.setBlockAndUpdate(pos.above(y), Blocks.AIR.defaultBlockState());
        }
    }

    private static void denied(GameTestHelper helper, Runnable action, String message) {
        try { action.run(); } catch (IllegalStateException expected) { return; }
        helper.fail(message);
    }

    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "CarrierQA"), ClientInformation.createDefault());
            connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                    new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), this,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(getGameProfile(), false)) {
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener listener) { }
            };
        }

        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
        @Override public void displayClientMessage(net.minecraft.network.chat.Component message, boolean actionBar) { }
    }
}

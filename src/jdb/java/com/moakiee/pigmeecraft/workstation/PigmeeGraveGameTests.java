package com.moakiee.pigmeecraft.workstation;

import com.mojang.authlib.GameProfile;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_grave")
@PrefixGameTestTemplate(false)
public final class PigmeeGraveGameTests {
    @GameTest(template = "empty", timeoutTicks = 160)
    public static void finalDropsReachOwnerOnce(GameTestHelper helper) {
        var f = new Fixture(helper, 79104);
        var trinket = PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get();
        boolean curios = ModList.get().isLoaded("curios");
        f.prepare(() -> {
            if (curios) {
                top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(f.actor).orElseThrow()
                        .getStacksHandler("head").orElseThrow().getStacks().setStackInSlot(0, trinket.getDefaultInstance());
            }
            f.kill(false);
            f.actor.die(f.level.damageSources().genericKill());
        });
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(f.manager.active(f.id) == null && f.manager.death(f.id) != null, "original death recorded independently");
            if (f.corpse) {
                helper.assertTrue(f.corpses().size() == 1, "one native Corpse entity carries the drops");
            } else {
                helper.assertTrue(f.drops(Items.DIAMOND) == 7 && (!curios || f.drops(trinket) == 1),
                        "Corail leaves exactly the native inventory and Curios drops for the proxy");
            }
        }).thenExecute(() -> {
            if (f.corpse) {
                helper.assertTrue(f.drops(Items.DIAMOND) == 0 && (!curios || f.drops(trinket) == 0),
                        "Corpse storage owns all actor drops");
                var corpse = f.corpses().getFirst();
                var setting = onlyOwnerAccess();
                var old = setting.get();
                setting.set(true);
                try {
                    var visitor = new Principal(f.level);
                    PigmeeCarrierGameTests.standNear(visitor, f.level, f.floor);
                    visitor.interactOn(corpse, InteractionHand.MAIN_HAND);
                    helper.assertTrue(visitor.containerMenu == visitor.inventoryMenu, "restricted Corpse denies a different player");
                    f.owner.interactOn(corpse, InteractionHand.MAIN_HAND);
                    helper.assertTrue(f.owner.containerMenu != f.owner.inventoryMenu, "restricted Corpse opens for the Pigmee owner");
                    take(f, Items.DIAMOND, 7);
                    if (curios) {
                        f.owner.closeContainer();
                        f.owner.interactOn(corpse, InteractionHand.MAIN_HAND);
                        take(f, trinket, 1);
                    }
                    f.owner.closeContainer();
                } finally {
                    setting.set(old);
                }
            }
            helper.assertTrue(f.owner.getInventory().countItem(Items.STICK) == 19, "operator's existing inventory survives the death");
            f.close();
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void keepInventoryKeepsResourcesOutOfGraveAndDrops(GameTestHelper helper) {
        var f = new Fixture(helper, 79360);
        f.prepare(() -> f.kill(true));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(f.manager.death(f.id) != null, "death is settled"))
                .thenExecuteAfter(10, () -> {
                    var player = f.manager.store.records.get(f.id).playerData;
                    var stacks = player.getList("Inventory", Tag.TAG_COMPOUND);
                    helper.assertTrue(stacks.stream().map(tag -> ItemStack.parse(f.level.registryAccess(), tag).orElse(ItemStack.EMPTY))
                                    .filter(stack -> stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum() == 7
                                    && f.drops(Items.DIAMOND) == 0 && f.corpses().stream().noneMatch(PigmeeGraveGameTests::hasCorpseItems)
                                    && f.owner.getInventory().countItem(Items.DIAMOND) == 0,
                            "keepInventory keeps the seven items in the dead body's record without a parallel payout");
                    f.close();
                }).thenSucceed();
    }

    private static void take(Fixture f, Item item, int count) {
        var menu = f.owner.containerMenu;
        int slot = menu.slots.stream().filter(s -> s.getItem().is(item)).mapToInt(s -> s.index).findFirst().orElse(-1);
        f.helper.assertTrue(slot >= 0, "native corpse menu contains " + item);
        menu.clicked(slot, 0, ClickType.QUICK_MOVE, f.owner);
        f.helper.assertTrue(f.owner.getInventory().countItem(item) == count && menu.slots.stream()
                        .filter(s -> s.container != f.owner.getInventory()).noneMatch(s -> s.getItem().is(item)),
                "native corpse menu transfers " + item + " exactly once");
    }

    private static ModConfigSpec.BooleanValue onlyOwnerAccess() {
        try {
            var config = Class.forName("de.maxhenkel.corpse.Main").getField("SERVER_CONFIG").get(null);
            return (ModConfigSpec.BooleanValue) config.getClass().getField("onlyOwnerAccess").get(config);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Corpse owner-only test configuration missing", failure);
        }
    }

    private static boolean hasCorpseItems(Entity corpse) {
        try {
            var death = corpse.getClass().getMethod("getDeath").invoke(corpse);
            return ((List<?>) death.getClass().getMethod("getAllItems").invoke(death)).stream()
                    .anyMatch(value -> value instanceof ItemStack stack && !stack.isEmpty());
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Corpse item contents unavailable", failure);
        }
    }

    private static final class Fixture {
        final GameTestHelper helper;
        final ServerLevel level;
        final Principal owner;
        final PigmeeActorManager manager;
        final PigmeeServerPlayer actor;
        final UUID id;
        final BlockPos floor;
        final List<ChunkPos> tickets = new ArrayList<>();
        final boolean corpse = ModList.get().isLoaded("corpse");

        Fixture(GameTestHelper helper, int coordinate) {
            this.helper = helper;
            level = helper.getLevel();
            helper.assertTrue(corpse ^ ModList.get().isLoaded("tombstone"), "load exactly one grave mod");
            floor = new BlockPos(coordinate, 99, coordinate);
            PigmeeCarrierGameTests.buildSpace(level, floor);
            owner = new Principal(level);
            PigmeeCarrierGameTests.standNear(owner, level, floor);
            owner.getInventory().setItem(0, new ItemStack(Items.STICK, 19));
            manager = PigmeeWorkstationRuntime.manager(level.getServer());
            actor = manager.create(owner.getUUID(), level, Vec3.atBottomCenterOf(floor.above()), 0);
            id = actor.getUUID();
            actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
        }

        void prepare(Runnable death) {
            var center = new ChunkPos(floor);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                var chunk = new ChunkPos(center.x + x, center.z + z);
                if (level.setChunkForced(chunk.x, chunk.z, true)) tickets.add(chunk);
            }
            helper.startSequence().thenWaitUntil(() ->
                    helper.assertTrue(level.isPositionEntityTicking(floor.above()), "death site is ticking"))
                    .thenExecute(death);
        }

        void kill(boolean keepInventory) {
            var rule = level.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
            boolean prior = rule.get();
            rule.set(keepInventory, level.getServer());
            try { actor.hurt(level.damageSources().genericKill(), 1000); }
            finally { rule.set(prior, level.getServer()); }
            helper.assertTrue(actor.deathSettled(), "native death reached completion");
        }

        int drops(Item item) {
            return level.getEntitiesOfClass(ItemEntity.class, actor.getBoundingBox().inflate(5)).stream()
                    .map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
        }

        List<Entity> corpses() {
            return level.getEntities(actor, actor.getBoundingBox().inflate(5),
                    entity -> "corpse".equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace()));
        }

        void close() {
            for (var ticket : tickets) level.setChunkForced(ticket.x, ticket.z, false);
        }
    }

    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "GraveQA"), ClientInformation.createDefault());
            connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                    new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), this,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(getGameProfile(), false)) {
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener listener) { }
            };
        }

        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
        // GameTestServer reports operator level zero, while these principals represent non-operators.
        @Override public boolean hasPermissions(int level) { return false; }
    }
}

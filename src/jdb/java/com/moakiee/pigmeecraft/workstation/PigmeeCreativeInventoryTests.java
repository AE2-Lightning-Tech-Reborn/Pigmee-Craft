package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_creative")
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeCreativeInventoryTests {
    private static int fixture;
    private static final Map<UUID, Consumer<LivingSwapItemsEvent.Hands>> SWAPS = new HashMap<>();
    private static final Map<UUID, Consumer<ItemTossEvent>> TOSSES = new HashMap<>();
    private static final Map<UUID, Runnable> PRE_DROPS = new HashMap<>();
    @EventBusSubscriber(modid = "pigmeecraft", bus = EventBusSubscriber.Bus.MOD)
    public static final class DropItemRegistration {
        static net.minecraft.world.item.Item ITEM;
        @SubscribeEvent public static void register(net.neoforged.neoforge.registries.RegisterEvent event) {
            event.register(net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.ResourceLocation.parse("pigmeecraft:pigmee_drop_test"), () -> {
                ITEM = new net.minecraft.world.item.Item(new net.minecraft.world.item.Item.Properties()) {
                    @Override public boolean onDroppedByPlayer(ItemStack stack, net.minecraft.world.entity.player.Player player) {
                        var hook = PRE_DROPS.get(player.getUUID()); if (hook != null) hook.run(); return true;
                    }
                };
                return ITEM;
            });
        }
    }
    @SubscribeEvent public static void swap(LivingSwapItemsEvent.Hands event) {
        var hook = SWAPS.get(event.getEntity().getUUID()); if (hook != null) hook.accept(event);
    }
    @SubscribeEvent public static void toss(ItemTossEvent event) {
        var hook = TOSSES.get(event.getPlayer().getUUID()); if (hook != null) hook.accept(event);
    }

    // Reload closes every creative menu; isolate it from concurrent inventory tests.
    @GameTest(template = "empty", batch = "pigmee_creative_reload", timeoutTicks = 100)
    public static void nativeCatalogIncludesComponentsWithoutMutatingSharedTabs(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.CREATIVE);
        var before = new ArrayList<List<ItemStack>>();
        for (var tab : BuiltInRegistries.CREATIVE_MODE_TAB) before.add(tab.getDisplayItems().stream().map(ItemStack::copy).toList());
        var entries = f.manager.creativeCatalog().entries(f.actor);
        h.assertTrue(entries.size() > 500 && entries.size() <= PigmeeCreativeCatalog.MAX_ENTRIES, "bounded native creative catalog built on dedicated server");
        h.assertTrue(entries.stream().anyMatch(s -> s.is(PigmeeItems.PIGMEE_CORE.get())), "mod-generated entries included");
        h.assertTrue(entries.stream().filter(s -> s.is(Items.POTION)).count() > 1 && entries.stream().anyMatch(s -> s.is(Items.ENCHANTED_BOOK)), "native potion and enchantment variants retain components");
        h.assertTrue(entries.stream().noneMatch(s -> s.is(Items.COMMAND_BLOCK)) && entries.stream().allMatch(s -> s.getCount() == 1 && s.isItemEnabled(f.level.enabledFeatures())), "catalog uses non-administrator feature rules");
        int index = 0;
        for (var tab : BuiltInRegistries.CREATIVE_MODE_TAB) {
            var prior = before.get(index++); var after = List.copyOf(tab.getDisplayItems());
            h.assertTrue(prior.size() == after.size(), "shared creative tab size unchanged");
            for (int i = 0; i < prior.size(); i++) h.assertTrue(ItemStack.matches(prior.get(i), after.get(i)), "shared tab content unchanged");
        }
        h.assertTrue(entries == f.manager.creativeCatalog().entries(f.actor), "repeat query reuses per-server catalog");
        h.assertTrue(f.action(0, PigmeeNativeActions.OPEN_CREATIVE) && f.lease.menus.visible(), "catalog opens through native menu provider");
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.OnDatapackSyncEvent(f.level.getServer().getPlayerList(), null));
        h.assertTrue(!f.lease.menus.visible(), "datapack reload closes old catalog generation");
        h.assertTrue(entries != f.manager.creativeCatalog().entries(f.actor), "data reload can invalidate catalog snapshot");
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void virtualPickupTransferAndCloseBelongToCreativeActor(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.CREATIVE); f.synthetic(List.of(new ItemStack(Items.DIAMOND)));
        h.runAfterDelay(2, () -> {
            h.assertTrue(f.click(1, 0, 1, ClickType.PICKUP), "right catalog click accepted");
            h.assertTrue(f.actor.containerMenu.getCarried().getCount() == 1, "right click creates exactly one catalog item");
            h.assertTrue(!f.click(1, 0, 1, ClickType.PICKUP), "replayed creative request rejected");
        });
        h.runAfterDelay(4, () -> {
            h.assertTrue(f.click(2, f.inventorySlot(2), 0, ClickType.PICKUP), "native cursor transfer accepted");
            h.assertTrue(f.actor.getInventory().getItem(2).is(Items.DIAMOND) && f.actor.getInventory().getItem(2).getCount() == 1, "generated item enters proxy inventory");
        });
        h.runAfterDelay(6, () -> {
            h.assertTrue(f.click(3, 0, 0, ClickType.QUICK_MOVE), "creative native slot request accepted");
            h.assertTrue(f.actor.getInventory().getItem(2).getCount() == 64, "native creative slot handler fills matching proxy stack");
        });
        h.runAfterDelay(8, () -> {
            h.assertTrue(f.click(4, 0, 2, ClickType.CLONE), "catalog clone accepted for trusted creative actor");
            h.assertTrue(f.actor.containerMenu.getCarried().getCount() == 64, "clone creates native maximum stack");
            f.manager.controls().release(f.owner, f.lease.token);
            h.assertTrue(f.count(Items.DIAMOND) == 128 && f.actor.inventoryMenu.getCarried().isEmpty(), "closing returns creative cursor once");
            f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void virtualSlotsRejectInventoryOperationsAndSnapshotWrites(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.CREATIVE); var source = new ItemStack(Items.DIAMOND); f.synthetic(List.of(source));
        h.runAfterDelay(2, () -> {
            h.assertTrue(!f.click(1, 0, 0, ClickType.SWAP) && !f.click(2, 0, 0, ClickType.THROW) && !f.click(3, 0, 0, ClickType.PICKUP_ALL), "virtual sources reject swap, throw and pickup-all");
            var view = f.lease.menus.snapshot();
            h.assertTrue(view.slots().getFirst().inventoryIndex() == -2 && view.slots().size() == 95, "virtual sources distinguished in bounded snapshot");
            view.slots().getFirst().stack().setCount(17);
            h.assertTrue(source.getCount() == 1 && f.actor.containerMenu.getSlot(0).getItem().getCount() == 1, "snapshot mutation cannot change catalog source");
            f.actor.containerMenu.setCarried(new ItemStack(Items.STICK, 7));
        });
        h.runAfterDelay(4, () -> {
            f.click(4, 0, 0, ClickType.PICKUP);
            h.assertTrue(f.actor.containerMenu.getCarried().is(Items.STICK) && f.actor.containerMenu.getCarried().getCount() == 7 && f.count(Items.DIAMOND) == 0, "foreign cursor cannot be overwritten by virtual source");
            f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void trustedKindAndActualModeAreBothRequired(GameTestHelper h) {
        var normal = new Fixture(h, PigmeeVariant.NORMAL); var hyper = new Fixture(h, PigmeeVariant.HYPERDIMENSIONAL); var creative = new Fixture(h, PigmeeVariant.CREATIVE);
        normal.actor.setGameMode(GameType.CREATIVE); hyper.actor.setGameMode(GameType.CREATIVE);
        h.assertTrue(normal.action(1, PigmeeNativeActions.OPEN_CREATIVE) && !normal.lease.menus.visible(), "normal kind cannot open catalog even if mode changed");
        h.assertTrue(hyper.action(1, PigmeeNativeActions.OPEN_CREATIVE) && !hyper.lease.menus.visible(), "hyper kind cannot open catalog even if mode changed");
        creative.synthetic(List.of(new ItemStack(Items.DIAMOND))); creative.actor.containerMenu.setCarried(new ItemStack(Items.DIAMOND, 7)); creative.actor.setGameMode(GameType.SURVIVAL);
        h.runAfterDelay(2, () -> {
            h.assertTrue(!creative.lease.menus.visible() && creative.count(Items.DIAMOND) == 7, "loss of actual creative mode closes menu and settles cursor");
            h.assertTrue(!creative.click(1, 0, 0, ClickType.PICKUP), "old creative generation cannot create after mode change");
            normal.finish(false); hyper.finish(false); creative.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void catalogPageChangesInvalidateOldClicksAndKeepNativeSlotIndices(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.CREATIVE); var entries = new ArrayList<ItemStack>();
        for (int i = 0; i < 54; i++) entries.add(new ItemStack(Items.STONE)); entries.add(new ItemStack(Items.DIAMOND));
        var indices = f.actor.inventoryMenu.slots.stream().map(s -> s.index).toList(); f.synthetic(entries); var old = f.lease.menus.snapshot(); int[] pageTick = {-1};
        h.runAfterDelay(2, () -> {
            pageTick[0] = f.level.getServer().getTickCount();
            h.assertTrue(f.action(1, PigmeeNativeActions.CATALOG_NEXT), "next catalog page accepted; visible=" + f.lease.menus.visible()
                    + " current=" + f.manager.controls().isCurrent(f.owner, f.lease.token));
            var next = f.lease.menus.snapshot();
            h.assertTrue(next.slots().getFirst().stack().is(Items.DIAMOND) && next.slots().get(1).stack().isEmpty(), "final page contains only its real sources");
            h.assertTrue(!f.manager.controls().menuClick(f.owner, new PigmeeMenuClickPacket(old.token(), old.menuToken(), old.revision(), 2, 0, 0, ClickType.PICKUP.ordinal())), "old page revision cannot create a new page item");
            h.assertTrue(!f.click(3, 1, 0, ClickType.PICKUP), "empty catalog entry rejected");
        });
        h.runAfterDelay(4, () -> {
            boolean clicked = f.click(3, 0, 1, ClickType.PICKUP);
            h.assertTrue(clicked, "fresh final-page request accepted; visible=" + f.lease.menus.visible()
                    + " current=" + f.manager.controls().isCurrent(f.owner, f.lease.token)
                    + " reply=" + f.lease.menus.snapshot().replyStatus() + " tickDelta=" + (f.level.getServer().getTickCount() - pageTick[0]));
            f.manager.controls().release(f.owner, f.lease.token);
            h.assertTrue(f.actor.inventoryMenu.slots.stream().map(s -> s.index).toList().equals(indices), "catalog never rewrites original inventory slot indices");
            h.assertTrue(f.count(Items.DIAMOND) == 1 && f.count(Items.STONE) == 3, "exactly one final-page item and original stock retained"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void handSwapUsesNativeCancellationReplacementAndLeaseGuard(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); f.actor.getInventory().setItem(40, new ItemStack(Items.DIAMOND, 7));
        int[] callbacks = {0};
        SWAPS.put(f.actor.getUUID(), event -> { callbacks[0]++; event.setCanceled(true); });
        h.assertTrue(f.action(1, PigmeeNativeActions.SWAP_HANDS) && callbacks[0] == 1, "native cancellable swap event fired for proxy");
        h.assertTrue(f.actor.getMainHandItem().is(Items.STONE) && f.actor.getOffhandItem().is(Items.DIAMOND), "cancelled swap preserves both hands");
        h.runAfterDelay(2, () -> {
            SWAPS.put(f.actor.getUUID(), event -> { callbacks[0]++; event.setItemSwappedToMainHand(new ItemStack(Items.DIAMOND, 5)); });
            h.assertTrue(f.action(2, PigmeeNativeActions.SWAP_HANDS), "native swap accepted");
            h.assertTrue(f.actor.getMainHandItem().getCount() == 5 && f.actor.getOffhandItem().is(Items.STONE), "native event replacement applied");
        });
        h.runAfterDelay(4, () -> {
            SWAPS.put(f.actor.getUUID(), event -> { callbacks[0]++; h.assertTrue(!f.action(4, PigmeeNativeActions.SWAP_HANDS), "nested swap rejected"); f.manager.controls().release(f.owner, f.lease.token); });
            f.action(3, PigmeeNativeActions.SWAP_HANDS);
            h.assertTrue(callbacks[0] == 3 && f.actor.getMainHandItem().is(Items.DIAMOND) && f.actor.getOffhandItem().is(Items.STONE), "revoked native callback cannot apply later hand transfers"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void directDropUsesNativeTossAndSavesAfterCallbackStop(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); f.actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
        var observer = f.manager.create(f.owner.getUUID(), f.level, Vec3.atBottomCenterOf(f.base.east(5)), 0);
        int[] callbacks = {0}; TOSSES.put(f.actor.getUUID(), event -> callbacks[0]++);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.level.isPositionEntityTicking(f.base), "native entity chunk is ready for toss observation")).thenExecute(() -> {
            h.assertTrue(f.action(1, PigmeeNativeActions.DROP_ONE), "drop one accepted");
            h.assertTrue(callbacks[0] == 1 && f.count(Items.DIAMOND) == 6, "one native toss callback and one inventory debit");
            h.assertTrue(!f.action(1, PigmeeNativeActions.DROP_ONE), "drop replay rejected");
        }).thenIdle(2).thenExecute(() -> {
            h.assertTrue(f.dropped(Items.DIAMOND) == 1, "one native toss visible after chunk admission: " + f.dropped(Items.DIAMOND));
            TOSSES.put(f.actor.getUUID(), event -> { callbacks[0]++; f.manager.deactivate(f.actor.getUUID()); });
            h.assertTrue(f.action(2, PigmeeNativeActions.DROP_STACK), "drop stack accepted during native callback stop");
        }).thenIdle(2).thenExecute(() -> {
            h.assertTrue(callbacks[0] == 2 && f.manager.active(f.actor.getUUID()) == null && f.dropped(Items.DIAMOND) == 7, "native toss settles before body stop");
            var restored = f.manager.activate(f.actor.getUUID());
            h.assertTrue(restored.getInventory().getItem(0).isEmpty(), "restored inventory does not recreate dropped stack"); f.manager.deactivate(observer.getUUID()); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void itemDropHookCannotRemoveReplacementOrActAfterRevocation(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); f.actor.getInventory().setItem(0, new ItemStack(DropItemRegistration.ITEM, 7));
        PRE_DROPS.put(f.actor.getUUID(), () -> f.actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7)));
        h.assertTrue(f.action(1, PigmeeNativeActions.DROP_ONE), "drop reaches native item callback");
        h.assertTrue(f.count(Items.DIAMOND) == 7 && f.dropped(Items.DIAMOND) == 0, "callback replacement cannot be removed as stale selected item");
        h.runAfterDelay(2, () -> {
            f.actor.getInventory().setItem(0, new ItemStack(DropItemRegistration.ITEM, 7));
            PRE_DROPS.put(f.actor.getUUID(), () -> { h.assertTrue(!f.action(3, PigmeeNativeActions.DROP_STACK), "nested pre-drop request rejected"); f.manager.controls().release(f.owner, f.lease.token); });
            f.action(2, PigmeeNativeActions.DROP_ONE);
            h.assertTrue(f.count(DropItemRegistration.ITEM) == 7 && f.dropped(DropItemRegistration.ITEM) == 0, "revoked callback preserves selected stack"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 170)
    public static void creativeFlightUsesNativeMovementAndSurvivesParking(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.CREATIVE);
        double[] apex = {0};
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.actor.bodyTicks() > 0, "native body is ticking"))
                .thenExecute(() -> {
                    h.assertTrue(f.action(1, PigmeeControlActionPacket.TOGGLE_FLIGHT) && f.actor.getAbilities().flying,
                            "survival owner can enable trusted creative flight");
                    h.assertTrue(!f.action(1, PigmeeControlActionPacket.TOGGLE_FLIGHT), "repeated toggle packet is rejected");
                    f.movement = 16;
                }).thenIdle(10).thenExecute(() -> {
                    apex[0] = f.actor.getY();
                    h.assertTrue(apex[0] > f.base.getY() + 0.8, "held jump raises the flying body");
                    f.movement = 32;
                }).thenIdle(10).thenExecute(() -> {
                    h.assertTrue(f.actor.getY() < apex[0] - 0.5, "held sneak lowers the flying body");
                    f.movement = 0;
                    f.manager.controls().release(f.owner, f.lease.token);
                    h.assertTrue(f.actor.getAbilities().flying && !f.actor.hasControlInput(), "release preserves legitimate hover and clears input");
                    f.manager.deactivate(f.actor.getUUID());
                    var restored = f.manager.activate(f.actor.getUUID());
                    h.assertTrue(restored.getAbilities().flying && !restored.hasControlInput(), "parking preserves native creative flight without restoring input");
                    h.assertTrue(!f.owner.getAbilities().flying && !f.owner.mayFly(), "owner's survival flight flags are unchanged");
                    f.finish();
                });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void creativeFlightRequiresTrustedTypeAndActualMode(GameTestHelper h) {
        var normal = new Fixture(h, PigmeeVariant.NORMAL);
        var hyper = new Fixture(h, PigmeeVariant.HYPERDIMENSIONAL);
        var creative = new Fixture(h, PigmeeVariant.CREATIVE);
        normal.actor.setGameMode(GameType.CREATIVE);
        hyper.actor.setGameMode(GameType.CREATIVE);
        for (var fixture : List.of(normal, hyper)) {
            h.assertTrue(fixture.action(1, PigmeeControlActionPacket.TOGGLE_FLIGHT) && !fixture.actor.getAbilities().flying,
                    "changing mode alone does not grant the creative workstation action");
        }
        h.assertTrue(creative.action(1, PigmeeControlActionPacket.TOGGLE_FLIGHT) && creative.actor.getAbilities().flying,
                "trusted creative body can take off");
        h.runAfterDelay(2, () -> {
            h.assertTrue(creative.action(2, PigmeeControlActionPacket.TOGGLE_FLIGHT) && !creative.actor.getAbilities().flying,
                    "second flight action switches back to native gravity");
            creative.actor.setGameMode(GameType.SURVIVAL);
        });
        h.runAfterDelay(4, () -> {
            h.assertTrue(creative.action(3, PigmeeControlActionPacket.TOGGLE_FLIGHT) && !creative.actor.getAbilities().flying,
                    "loss of creative mode prevents takeoff");
            normal.finish(false);
            hyper.finish(false);
            creative.finish();
        });
    }

    private static final class Fixture {
        final GameTestHelper h; final ServerLevel level; final PigmeeActorManager manager; final ServerPlayer owner; final PigmeeServerPlayer actor; final PigmeeControlLeases.Lease lease;
        final BlockPos base; final net.minecraft.nbt.ListTag ownerInventory; int heartbeat, movement; boolean done;
        Fixture(GameTestHelper h, PigmeeVariant kind) {
            this.h = h; level = h.getLevel(); manager = PigmeeWorkstationRuntime.manager(level.getServer());
            base = new BlockPos(52000 + 32 * fixture++, 100, 52000);
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 4; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            owner = new Principal(level); owner.moveTo(base.getX() + .5, 100, base.getZ() - 2, 0, 0); owner.setGameMode(GameType.SURVIVAL);
            actor = manager.activate(manager.prepare(owner.getUUID(), level, Vec3.atBottomCenterOf(base), 0, kind).id);
            actor.getInventory().setItem(0, new ItemStack(Items.STONE, 3)); owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get())); owner.getInventory().setItem(1, new ItemStack(Items.STICK, 19));
            PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor); ownerInventory = owner.getInventory().save(new net.minecraft.nbt.ListTag()); lease = manager.controls().acquire(owner, actor.getUUID());
            h.onEachTick(() -> { if (!done) manager.controls().input(owner, lease.token, heartbeat++, movement, 0, 0); });
        }
        boolean action(int sequence, int action) { return manager.controls().action(owner, lease.token, sequence, action, 0, 0, 0); }
        void synthetic(List<ItemStack> sources) { actor.containerMenu = new PigmeeCreativeMenu(42, actor, sources); lease.menus.adopt(); }
        boolean click(int sequence, int slot, int button, ClickType type) { var state = lease.menus.snapshot(); return manager.controls().menuClick(owner, new PigmeeMenuClickPacket(state.token(), state.menuToken(), state.revision(), sequence, slot, button, type.ordinal())); }
        int inventorySlot(int index) { var views = lease.menus.snapshot().slots(); for (int i = 0; i < views.size(); i++) if (views.get(i).inventoryIndex() == index) return i; throw new AssertionError("Missing inventory slot"); }
        int count(net.minecraft.world.item.Item item) { int count = 0; for (int i = 0; i < 41; i++) { var stack = actor.getInventory().getItem(i); if (stack.is(item)) count += stack.getCount(); } return count; }
        int dropped(net.minecraft.world.item.Item item) { return level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(12)).stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum(); }
        void finish() { finish(true); }
        void finish(boolean success) { done = true; SWAPS.remove(actor.getUUID()); TOSSES.remove(actor.getUUID()); PRE_DROPS.remove(actor.getUUID()); h.assertTrue(!owner.isCreative() && owner.getInventory().save(new net.minecraft.nbt.ListTag()).equals(ownerInventory), "survival owner mode and inventory remain independent"); manager.deactivate(actor.getUUID()); if (success) h.succeed(); }
    }
    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "CreativeQA"), ClientInformation.createDefault());
            connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server, new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), this,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(getGameProfile(), false)) {
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener listener) { }
            };
        }
        @Override protected int getPermissionLevel() { return 0; }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}

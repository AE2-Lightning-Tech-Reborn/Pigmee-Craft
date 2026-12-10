package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.block.FumoBlock;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_activation")
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeControllerActivationTests {
    private static int nextFixture;
    private static final Map<UUID, Consumer<BlockEvent.BreakEvent>> BREAK_HOOKS = new HashMap<>();
    private static final Map<UUID, Consumer<EntityJoinLevelEvent>> JOIN_HOOKS = new HashMap<>();
    private static final Map<UUID, Runnable> MODE_HOOKS = new HashMap<>();

    @SubscribeEvent public static void breaking(BlockEvent.BreakEvent event) {
        var hook = BREAK_HOOKS.get(event.getPlayer().getUUID());
        if (hook != null) hook.accept(event);
    }
    @SubscribeEvent public static void joining(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof PigmeeServerPlayer actor) {
            var hook = JOIN_HOOKS.get(actor.owner());
            if (hook != null) hook.accept(event);
        }
    }
    @SubscribeEvent public static void mode(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangeGameModeEvent event) {
        if (event.getEntity() instanceof PigmeeServerPlayer actor) {
            var hook = MODE_HOOKS.remove(actor.owner());
            if (hook != null) hook.run();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void survivalConvertsAllVariantsAndBothHands(GameTestHelper h) {
        var f = new Fixture(h);
        for (var variant : PigmeeVariant.values()) {
            var hand = variant == PigmeeVariant.HYPERDIMENSIONAL ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            var stack = new ItemStack(PigmeeItems.PIGMEE_CORE.get(), 2);
            f.owner.setItemInHand(hand, stack);
            f.source(variant, variant == PigmeeVariant.HYPERDIMENSIONAL);
            int before = f.manager.ids().size();
            f.use(hand);
            h.assertTrue(f.manager.ids().size() == before + 1 && stack.getCount() == 1, "one identity and one controller debit in survival");
            var actor = f.manager.active(f.manager.ids().getLast());
            h.assertTrue(actor.variant() == variant && actor.gameMode.getGameModeForPlayer() == variant.gameType()
                    && !actor.hasPermissions(1) && !f.owner.isCreative(), "trusted actor mode, unprivileged actor, unchanged survival owner");
            h.assertTrue(variant != PigmeeVariant.HYPERDIMENSIONAL || f.level.getFluidState(f.pos).is(Fluids.WATER), "water survives conversion");
            var record = f.manager.store.records.get(actor.getUUID());
            h.assertTrue(record.origin.getBoolean("ControllerCommitted") && record.origin.getInt("ControllerCost") == 1, "durable controller receipt commits once");
            f.use(hand);
            h.assertTrue(f.manager.ids().size() == before + 1 && stack.getCount() == 1, "repeat native use cannot convert or debit twice");
            var id = actor.getUUID();
            f.manager.deactivate(id);
            f.manager.activate(id);
            h.assertTrue(stack.getCount() == 1, "restoring a committed identity does not charge a second controller");
            f.manager.deactivate(id);
        }
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void creativeWaiverAndLoadedLtController(GameTestHelper h) {
        var f = new Fixture(h);
        f.owner.setGameMode(GameType.CREATIVE);
        f.owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeItems.PIGMEE_CORE.get(), 3));
        f.source(PigmeeVariant.NORMAL, false);
        f.use(InteractionHand.MAIN_HAND);
        var id = f.manager.ids().getLast();
        h.assertTrue(f.owner.getMainHandItem().getCount() == 3 && f.manager.store.records.get(id).origin.getInt("ControllerCost") == 0
                && f.manager.store.records.get(id).origin.getBoolean("ControllerCommitted"), "creative core activation commits without debit");
        f.manager.deactivate(id);
        if (net.neoforged.fml.ModList.get().isLoaded("ae2lt")) {
            var controller = BuiltInRegistries.ITEM.get(ResourceLocation.parse("ae2lt:overloaded_controller"));
            h.assertTrue(controller != Items.AIR, "requested LT controller is registered");
            f.owner.setGameMode(GameType.SURVIVAL);
            f.owner.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(controller, 2));
            f.source(PigmeeVariant.NORMAL, false);
            f.use(InteractionHand.OFF_HAND);
            var ltId = f.manager.ids().getLast();
            h.assertTrue(f.owner.getOffhandItem().getCount() == 1 && f.manager.active(ltId) != null, "native LT offhand controller charges survival once");
            f.manager.deactivate(ltId);
        }
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void protectionAndControllerChangesPreserveSource(GameTestHelper h) {
        var f = new Fixture(h);
        var stack = new ItemStack(PigmeeItems.PIGMEE_CORE.get(), 2);
        f.owner.setItemInHand(InteractionHand.MAIN_HAND, stack);
        f.source(PigmeeVariant.NORMAL, false);
        int before = f.manager.ids().size();
        BREAK_HOOKS.put(f.owner.getUUID(), event -> event.setCanceled(true));
        try { f.use(InteractionHand.MAIN_HAND); } finally { BREAK_HOOKS.remove(f.owner.getUUID()); }
        h.assertTrue(f.manager.ids().size() == before && stack.getCount() == 2 && PigmeeVariant.fromBlock(f.level.getBlockState(f.pos)) != null, "cancelled native protection consumes neither source nor controller");
        BREAK_HOOKS.put(f.owner.getUUID(), event -> f.owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 3)));
        try { f.use(InteractionHand.MAIN_HAND); } finally { BREAK_HOOKS.remove(f.owner.getUUID()); }
        h.assertTrue(f.manager.ids().size() == before && stack.getCount() == 2 && f.owner.getMainHandItem().getCount() == 3
                && PigmeeVariant.fromBlock(f.level.getBlockState(f.pos)) != null, "changed hand cannot charge a substitute item or create an identity");
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void reentrantSourceConversionIsRejected(GameTestHelper h) {
        var f = new Fixture(h);
        f.owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeItems.PIGMEE_CORE.get(), 2));
        f.source(PigmeeVariant.NORMAL, false);
        int before = f.manager.ids().size();
        int[] rejected = {0};
        BREAK_HOOKS.put(f.owner.getUUID(), event -> {
            try { PigmeeFumoActivation.activateWithController(f.owner, f.pos, InteractionHand.MAIN_HAND); }
            catch (IllegalStateException expected) { rejected[0]++; }
        });
        try { f.use(InteractionHand.MAIN_HAND); } finally { BREAK_HOOKS.remove(f.owner.getUUID()); }
        h.assertTrue(rejected[0] == 1 && f.manager.ids().size() == before + 1 && f.owner.getMainHandItem().getCount() == 1, "same source has one native transaction and one debit");
        f.manager.deactivate(f.manager.ids().getLast());
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void admissionCancellationAndHandChangesRollBack(GameTestHelper h) {
        var f = new Fixture(h);
        f.owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeItems.PIGMEE_CORE.get(), 2));
        f.source(PigmeeVariant.NORMAL, false);
        var source = ((FumoBlockEntity) f.level.getBlockEntity(f.pos)).workstationSourceId();
        JOIN_HOOKS.put(f.owner.getUUID(), event -> event.setCanceled(true));
        try { f.use(InteractionHand.MAIN_HAND); } finally { JOIN_HOOKS.remove(f.owner.getUUID()); }
        var deniedId = f.manager.ids().getLast();
        h.assertTrue(f.manager.active(deniedId) == null && f.owner.getMainHandItem().getCount() == 2
                && ((FumoBlockEntity) f.level.getBlockEntity(f.pos)).workstationSourceId().equals(source), "native join rejection restores the source and leaves controller cost untouched");
        h.assertTrue(!f.manager.store.records.get(deniedId).origin.getBoolean("ControllerCommitted"), "failed receipt remains uncommitted");
        JOIN_HOOKS.put(f.owner.getUUID(), event -> f.owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 3)));
        try { f.use(InteractionHand.MAIN_HAND); } finally { JOIN_HOOKS.remove(f.owner.getUUID()); }
        var changedId = f.manager.ids().getLast();
        h.assertTrue(!changedId.equals(deniedId) && f.manager.active(changedId) == null && f.owner.getMainHandItem().getCount() == 3
                && ((FumoBlockEntity) f.level.getBlockEntity(f.pos)).workstationSourceId().equals(source), "post-admission hand replacement removes the new body and restores one source");
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void receiptRoundTripAndMalformedData(GameTestHelper h) {
        var f = new Fixture(h);
        f.owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeItems.PIGMEE_CORE.get(), 1));
        f.source(PigmeeVariant.NORMAL, false);
        f.use(InteractionHand.MAIN_HAND);
        var id = f.manager.ids().getLast();
        f.manager.deactivate(id);
        var tag = f.manager.store.save(new CompoundTag(), f.level.registryAccess());
        var roundTrip = PigmeeActorStore.FACTORY.deserializer().apply(tag, f.level.registryAccess());
        h.assertTrue(roundTrip.writable() && roundTrip.records.get(id).origin.getBoolean("ControllerCommitted")
                && f.owner.getMainHandItem().isEmpty(), "one-item debit and committed receipt survive native saved-data round trip");
        var row = tag.getList("Actors", 10).stream().map(value -> (CompoundTag) value)
                .filter(value -> value.getUUID("Id").equals(id)).findFirst().orElseThrow();
        row.getCompound("Origin").putString("ControllerCommitted", "invalid");
        var malformed = PigmeeActorStore.FACTORY.deserializer().apply(tag, f.level.registryAccess());
        h.assertTrue(!malformed.writable() && malformed.save(new CompoundTag(), f.level.registryAccess()).equals(tag), "malformed receipt is preserved and never interpreted as committed");
        var record = f.manager.store.records.get(id);
        record.origin.putBoolean("ControllerCommitted", false);
        boolean rejected = false;
        try { f.manager.activate(id); } catch (IllegalStateException expected) { rejected = true; }
        h.assertTrue(rejected && f.manager.active(id) == null, "uncommitted receipt cannot restore a spendable body");
        record.origin.putBoolean("ControllerCommitted", true);
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void rolledBackAttemptsDoNotExhaustOwnerQuota(GameTestHelper h) {
        var f = new Fixture(h);
        f.owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeItems.PIGMEE_CORE.get(), 2));
        f.source(PigmeeVariant.NORMAL, false);
        JOIN_HOOKS.put(f.owner.getUUID(), event -> event.setCanceled(true));
        try {
            for (int i = 0; i < 9; i++) {
                f.use(InteractionHand.MAIN_HAND);
                h.assertTrue(f.owner.getMainHandItem().getCount() == 2 && PigmeeVariant.fromBlock(f.level.getBlockState(f.pos)) != null,
                        "rolled-back attempt preserves the held controller and source");
            }
        } finally { JOIN_HOOKS.remove(f.owner.getUUID()); }
        f.use(InteractionHand.MAIN_HAND);
        var id = f.manager.ids().getLast();
        h.assertTrue(f.manager.active(id) != null && f.owner.getMainHandItem().getCount() == 1,
                "nine confirmed rollbacks do not exhaust the eight real-identity quota");
        f.manager.deactivate(id);
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void preparationCallbacksPreserveLatestSourceMetadata(GameTestHelper h) {
        var f = new Fixture(h);
        f.owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeItems.PIGMEE_CORE.get(), 2));
        f.source(PigmeeVariant.CREATIVE, false);
        int[] callbacks = {0};
        MODE_HOOKS.put(f.owner.getUUID(), () -> {
            callbacks[0]++;
            var source = (FumoBlockEntity) f.level.getBlockEntity(f.pos);
            source.setCustomName(Component.literal("prepared-name"));
            source.toggleSpinning();
        });
        f.use(InteractionHand.MAIN_HAND);
        h.assertTrue(callbacks[0] == 1, "the native creative-mode preparation callback actually ran");
        var actor = f.manager.active(f.manager.ids().getLast());
        h.assertTrue(actor != null && actor.getCustomName() != null && actor.getCustomName().getString().equals("prepared-name"),
                "native preparation callback name becomes the actor name");
        var origin = f.manager.store.records.get(actor.getUUID()).origin.getCompound("BlockEntity");
        var sourceCopy = new FumoBlockEntity(f.pos, BuiltInRegistries.BLOCK.get(PigmeeVariant.CREATIVE.blockId()).defaultBlockState());
        sourceCopy.loadWithComponents(origin, f.level.registryAccess());
        h.assertTrue(sourceCopy.isSpinning() && sourceCopy.getCustomName().getString().equals("prepared-name"),
                "latest source metadata becomes the durable conversion snapshot");
        f.manager.deactivate(actor.getUUID());
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void replacementSourceDuringPreparationIsNotConverted(GameTestHelper h) {
        var f = new Fixture(h);
        f.owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeItems.PIGMEE_CORE.get(), 2));
        f.source(PigmeeVariant.CREATIVE, false);
        UUID[] replacement = {null};
        MODE_HOOKS.put(f.owner.getUUID(), () -> {
            f.level.setBlockAndUpdate(f.pos, Blocks.AIR.defaultBlockState());
            f.source(PigmeeVariant.CREATIVE, false);
            var source = (FumoBlockEntity) f.level.getBlockEntity(f.pos);
            source.setCustomName(Component.literal("replacement-source"));
            replacement[0] = source.workstationSourceId();
        });
        f.use(InteractionHand.MAIN_HAND);
        h.assertTrue(replacement[0] != null, "the native preparation callback actually replaced the source");
        h.assertTrue(f.owner.getMainHandItem().getCount() == 2 && f.manager.active(f.manager.ids().getLast()) == null
                && f.level.getBlockEntity(f.pos) instanceof FumoBlockEntity source && source.workstationSourceId().equals(replacement[0])
                && source.getCustomName().getString().equals("replacement-source"),
                "an identical block state with a new source identity is preserved rather than overwritten");
        f.finish();
    }

    private static final class Fixture {
        final GameTestHelper h;
        final ServerLevel level;
        final PigmeeActorManager manager;
        final Principal owner;
        final BlockPos pos;
        Fixture(GameTestHelper h) {
            this.h = h;
            level = h.getLevel();
            manager = PigmeeWorkstationRuntime.manager(level.getServer());
            owner = new Principal(level);
            pos = new BlockPos(48000 + nextFixture++ * 32, 96, 48000);
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                level.setBlockAndUpdate(pos.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y <= 3; y++) level.setBlockAndUpdate(pos.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            owner.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() - 1.5, 0, 0);
            owner.setGameMode(GameType.SURVIVAL);
        }
        void source(PigmeeVariant variant, boolean waterlogged) {
            level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(variant.blockId()).defaultBlockState().setValue(FumoBlock.WATERLOGGED, waterlogged));
            ((FumoBlockEntity) level.getBlockEntity(pos)).setCustomName(Component.literal("controller-fixture"));
            ((FumoBlockEntity) level.getBlockEntity(pos)).workstationSourceId();
        }
        void use(InteractionHand hand) {
            owner.gameMode.useItemOn(owner, level, owner.getItemInHand(hand), hand,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        }
        void finish() { BREAK_HOOKS.remove(owner.getUUID()); JOIN_HOOKS.remove(owner.getUUID()); MODE_HOOKS.remove(owner.getUUID()); h.succeed(); }
    }

    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "ControllerQA"), ClientInformation.createDefault());
            connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                    new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), this,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(getGameProfile(), false)) {
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener listener) { }
            };
        }
        @Override protected int getPermissionLevel() { return 0; }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}

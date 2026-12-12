package com.moakiee.pigmeecraft.workstation;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_state")
@PrefixGameTestTemplate(false)
public final class PigmeeRenderStateGameTests {
    @GameTest(template = "empty")
    public static void allAbilityFlagsAndNativeNumericValuesRoundTrip(GameTestHelper h) {
        for (int flags = 0; flags < 32; flags++) {
            var value = new PigmeeRenderState(flags, -.05F, -0F, 1.5F, 2.75F, Integer.MAX_VALUE, Integer.MAX_VALUE, 1F, Integer.MIN_VALUE, Float.MAX_VALUE);
            var buffer = buffer(h);
            try {
                PigmeeRenderState.STREAM_CODEC.encode(buffer, value); var copy = PigmeeRenderState.STREAM_CODEC.decode(buffer);
                h.assertTrue(copy.equals(value) && Float.floatToRawIntBits(copy.walkingSpeed()) == Float.floatToRawIntBits(-0F) && !buffer.isReadable(), "all flags and native signed/large values preserved");
            } finally { buffer.release(); }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void unknownFlagsAndIncompletePacketsFailBeforeApplyingState(GameTestHelper h) {
        for (int flags : new int[]{32, 128, 255}) {
            var buffer = buffer(h);
            try {
                buffer.writeByte(flags); boolean rejected = false;
                try { PigmeeRenderState.STREAM_CODEC.decode(buffer); } catch (io.netty.handler.codec.DecoderException expected) { rejected = true; }
                h.assertTrue(rejected && buffer.readerIndex() == 1, "unknown flags fail at the header without reading resource fields");
            } finally { buffer.release(); }
        }
        var buffer = buffer(h);
        try {
            PigmeeRenderState.STREAM_CODEC.encode(buffer, new PigmeeRenderState(31, .05F, .1F, 0, 0, 0, 0, 0, 0, 0));
            byte[] complete = new byte[buffer.readableBytes()]; buffer.readBytes(complete);
            for (int size = 0; size < complete.length; size++) {
                buffer.clear(); buffer.writeBytes(complete, 0, size); boolean rejected = false;
                try { PigmeeRenderState.STREAM_CODEC.decode(buffer); } catch (RuntimeException expected) { rejected = true; }
                h.assertTrue(rejected, "every truncated resource packet is rejected");
            }
        } finally { buffer.release(); }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void serverCaptureRetainsValuesAfterBodyChanges(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer());
        var actor = manager.create(java.util.UUID.randomUUID(), h.getLevel(), new net.minecraft.world.phys.Vec3(31000.5, 150, 31000.5), 0);
        try {
            var a = actor.getAbilities(); a.flying = true; a.mayfly = true; a.invulnerable = true; a.instabuild = false; a.mayBuild = false; a.setFlyingSpeed(.075F); a.setWalkingSpeed(.125F);
            actor.getFoodData().setSaturation(3.5F); actor.getFoodData().setExhaustion(1.75F); actor.experienceLevel = 19; actor.totalExperience = 600; actor.experienceProgress = .375F;
            var captured = PigmeeRenderState.of(actor);
            a.flying = false; a.setFlyingSpeed(.1F); actor.getFoodData().setSaturation(0); actor.experienceLevel = 0;
            h.assertTrue(captured.abilities() == 7 && captured.flyingSpeed() == .075F && captured.walkingSpeed() == .125F
                    && captured.saturation() == 3.5F && captured.exhaustion() == 1.75F && captured.experienceLevel() == 19 && captured.totalExperience() == 600 && captured.experienceProgress() == .375F,
                    "capture is independent of subsequent body changes");
        } finally { manager.deactivate(actor.getUUID()); }
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void invalidSelectedSlotFailsBeforeReadingInventory(GameTestHelper h) {
        for (int selected : new int[]{-1, 9, Integer.MAX_VALUE}) {
            var buffer = buffer(h);
            try {
                buffer.writeUUID(java.util.UUID.randomUUID()); buffer.writeUUID(java.util.UUID.randomUUID()); buffer.writeBoolean(true); buffer.writeBoolean(false);
                buffer.writeFloat(20); buffer.writeVarInt(20); buffer.writeFloat(0); buffer.writeFloat(0); buffer.writeBoolean(false); buffer.writeVarInt(selected);
                boolean rejected = false; try { PigmeeControlStatePacket.STREAM_CODEC.decode(buffer); } catch (io.netty.handler.codec.DecoderException expected) { rejected = true; }
                h.assertTrue(rejected && !buffer.isReadable(), "invalid selection rejected before absent metadata and inventory");
            } finally { buffer.release(); }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void overviewSnapshotActionsAndOwnerIsolation(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var manager = PigmeeWorkstationRuntime.manager(server);
        var owner = testPlayer(server, level, "OverviewOwner");
        var outsider = testPlayer(server, level, "OverviewOutsider");
        var mine = manager.create(owner.getUUID(), level, new net.minecraft.world.phys.Vec3(31100.5, 150, 31100.5), 0);
        var foreign = manager.create(outsider.getUUID(), level, new net.minecraft.world.phys.Vec3(31108.5, 150, 31100.5), 0);
        try {
            owner.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(
                    com.moakiee.pigmeecraft.registry.PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
            owner.getInventory().selected = 0;

            var snap = PigmeeWorkstationOverview.snapshot(owner, manager, true, net.minecraft.network.chat.Component.literal("ok"));
            h.assertTrue(snap.entries().size() == 1 && snap.entries().get(0).actorId().equals(mine.getUUID()),
                    "overview snapshot only exposes the requesting owner's Pigmees");
            h.assertTrue(snap.holdingRemote() && snap.heldBoundActor() == null, "unbound held remote detected");

            // Round-trip codecs
            var buf = buffer(h);
            try {
                PigmeeOverviewPacket.STREAM_CODEC.encode(buf, snap);
                var decoded = PigmeeOverviewPacket.STREAM_CODEC.decode(buf);
                h.assertTrue(decoded.entries().size() == 1 && decoded.entries().get(0).actorId().equals(mine.getUUID())
                        && decoded.openScreen() && !buf.isReadable(), "overview packet round-trips cleanly");
            } finally { buf.release(); }
            var abuf = buffer(h);
            try {
                var act = new PigmeeOverviewActionPacket(PigmeeOverviewActionPacket.BIND, mine.getUUID());
                PigmeeOverviewActionPacket.STREAM_CODEC.encode(abuf, act);
                var decoded = PigmeeOverviewActionPacket.STREAM_CODEC.decode(abuf);
                h.assertTrue(decoded.equals(act) && !abuf.isReadable(), "overview action packet round-trips cleanly");
            } finally { abuf.release(); }

            // Unbound remote right-click consumes (opens overview); foreign remote fails.
            var useUnbound = owner.getMainHandItem().use(level, owner, net.minecraft.world.InteractionHand.MAIN_HAND);
            h.assertTrue(useUnbound.getResult().consumesAction(), "unbound remote right-click opens overview");

            owner.setPos(0, 100, 0);
            PigmeeWorkstationOverview.handleAction(owner, manager,
                    new PigmeeOverviewActionPacket(PigmeeOverviewActionPacket.CONTROL, mine.getUUID()));
            h.assertTrue(PigmeeRemoteControlItem.bound(owner.getMainHandItem()) == null,
                    "failed out-of-range control leaves the held remote unbound");

            // Bind via overview action, verify ownership check blocks outsider's Pigmee.
            PigmeeWorkstationOverview.handleAction(owner, manager,
                    new PigmeeOverviewActionPacket(PigmeeOverviewActionPacket.BIND, foreign.getUUID()));
            h.assertTrue(PigmeeRemoteControlItem.bound(owner.getMainHandItem()) == null,
                    "overview bind rejects another owner's Pigmee");

            PigmeeWorkstationOverview.handleAction(owner, manager,
                    new PigmeeOverviewActionPacket(PigmeeOverviewActionPacket.BIND, mine.getUUID()));
            h.assertTrue(mine.getUUID().equals(PigmeeRemoteControlItem.bound(owner.getMainHandItem())),
                    "overview bind updates held remote");

            // A second click may arrive after the state has already changed.
            for (int attempt = 0; attempt < 2; attempt++) {
                PigmeeWorkstationOverview.handleAction(owner, manager,
                        new PigmeeOverviewActionPacket(PigmeeOverviewActionPacket.PARK, mine.getUUID()));
                h.assertTrue(manager.active(mine.getUUID()) == null, "repeated park keeps Pigmee dormant");
            }
            for (int attempt = 0; attempt < 2; attempt++) {
                PigmeeWorkstationOverview.handleAction(owner, manager,
                        new PigmeeOverviewActionPacket(PigmeeOverviewActionPacket.WAKE, mine.getUUID()));
                h.assertTrue(manager.active(mine.getUUID()) != null, "repeated wake keeps Pigmee active");
            }

            // Unbind via overview action.
            PigmeeWorkstationOverview.handleAction(owner, manager,
                    new PigmeeOverviewActionPacket(PigmeeOverviewActionPacket.UNBIND, null));
            h.assertTrue(PigmeeRemoteControlItem.bound(owner.getMainHandItem()) == null,
                    "overview unbind clears held remote");
        } finally {
            manager.deactivate(mine.getUUID());
            manager.deactivate(foreign.getUUID());
        }
        h.succeed();
    }

    private static net.minecraft.server.level.ServerPlayer testPlayer(
            net.minecraft.server.MinecraftServer server, net.minecraft.server.level.ServerLevel level, String name) {
        return new net.minecraft.server.level.ServerPlayer(
                server, level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name),
                net.minecraft.server.level.ClientInformation.createDefault()) {
            @Override public net.minecraft.core.BlockPos adjustSpawnLocation(
                    net.minecraft.server.level.ServerLevel world, net.minecraft.core.BlockPos pos) { return pos; }
        };
    }

    private static RegistryFriendlyByteBuf buffer(GameTestHelper h) { return new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess()); }
}

package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.item.PigmeeFlightSpeed;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_phase_flight")
@PrefixGameTestTemplate(false)
public final class PigmeePhaseFlightGameTests {
    @GameTest(template = "empty", timeoutTicks = 260)
    public static void phaseMovementAndParkingInsideSolidBlocks(GameTestHelper helper) {
        var fixture = new FlightFixture(helper, new BlockPos(54000, 100, 54000));
        var wall = fixture.base.south(2);
        for (int x = -2; x <= 2; x++) for (int y = 0; y <= 3; y++) {
            fixture.level.setBlockAndUpdate(wall.offset(x, y, 0), Blocks.STONE.defaultBlockState());
        }
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(fixture.actor.bodyTicks() > 0, "body is ticking"))
                .thenExecute(() -> {
                    helper.assertTrue(!fixture.actor.mayFly() && !fixture.actor.isCreative(), "survival body begins without active flight");
                    fixture.actor.setDeltaMovement(0, -0.0784, 0);
                    helper.assertTrue(fixture.toggle() && fixture.actor.getAbilities().flying && fixture.actor.mayFly(), "empty equipment phase flight starts");
                    fixture.flags = 1;
                }).thenWaitUntil(() -> helper.assertTrue(fixture.inBlock(), "native travel reaches the wall interior"))
                .thenExecute(() -> {
                    fixture.flags = 0;
                    helper.assertTrue(fixture.actor.getY() >= fixture.base.getY(), "takeoff cancels residual downward motion before passing through the floor");
                    fixture.actor.setDeltaMovement(Vec3.ZERO);
                    helper.assertTrue(fixture.toggle() && fixture.lease.actionResult.equals("phase_inside_block")
                            && fixture.actor.getAbilities().flying && !fixture.actor.isInWall(), "the full body must clear the wall before landing");
                    var id = fixture.actor.getUUID();
                    var position = fixture.actor.position();
                    fixture.manager.deactivate(id);
                    fixture.lease = fixture.manager.controls().acquire(fixture.owner, id);
                    fixture.actor = fixture.lease.actor;
                    helper.assertTrue(fixture.actor.position().equals(position) && fixture.inBlock()
                            && fixture.actor.hasIntrinsicPhaseFlight() && fixture.actor.getAbilities().flying,
                            "parked body restores phase flight in place without unsafe collision activation");
                    fixture.flags = 1;
                }).thenWaitUntil(() -> helper.assertTrue(fixture.actor.getZ() > fixture.base.getZ() + 3.4 && !fixture.inBlock(), "restored body clears the far face"))
                .thenExecute(() -> {
                    fixture.flags = 0;
                    helper.assertTrue(fixture.toggle() && !fixture.actor.hasIntrinsicPhaseFlight() && !fixture.actor.mayFly()
                            && !fixture.actor.getAbilities().flying && !fixture.actor.noPhysics, "flight is removed in clear space");
                    helper.assertTrue(fixture.level.getBlockState(wall).is(Blocks.STONE) && !fixture.owner.mayFly(),
                            "flight changes neither the wall nor the operator");
                    fixture.finish();
                });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void phaseRespectsLoadedBoundsAndRetainsOneFlightIntent(GameTestHelper helper) {
        var fixture = new FlightFixture(helper, new BlockPos(54128, 100, 54128));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(fixture.actor.bodyTicks() > 0, "body is ticking"))
                .thenExecute(() -> {
                    if (PigmeeCompat.hasLightningTech()) NativePhaseFlight.activate(fixture.actor);
                    helper.assertTrue(fixture.toggle() && fixture.actor.hasIntrinsicPhaseFlight(), "shared movement starts");
                    fixture.actor.setItemSlot(EquipmentSlot.HEAD, PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.toStack());
                    helper.assertTrue(PigmeeFlightSpeed.scale(fixture.actor, .05F) == .05F, "equipped Flying Pigmee does not rescale intrinsic phase flight");
                    if (PigmeeCompat.hasLightningTech()) NativePhaseFlight.assertIntent(helper, fixture.actor, true);
                    var before = fixture.actor.position();
                    fixture.actor.noPhysics = true;
                    try { fixture.actor.move(MoverType.SELF, new Vec3(18, 0, 0)); }
                    finally { fixture.actor.noPhysics = false; }
                    helper.assertTrue(fixture.actor.position().equals(before), "oversized displacement cannot bypass the phase movement bounds");
                    fixture.actor.setPos(fixture.actor.getX(), fixture.level.getMaxBuildHeight() - 2, fixture.actor.getZ());
                    helper.assertTrue(!PigmeePhaseFlight.allowsMove(fixture.actor, new Vec3(0, 4, 0)), "flight is bounded by build height");
                    fixture.actor.setPos(before);
                    var collisionBox = fixture.actor.getBoundingBox();
                    fixture.actor.setBoundingBox(collisionBox.move(512, 0, 0));
                    try {
                        helper.assertTrue(!PigmeePhaseFlight.allowsMove(fixture.actor, new Vec3(1, 0, 0)),
                                "phase movement cannot advance through an unloaded chunk");
                    } finally {
                        fixture.actor.setBoundingBox(collisionBox);
                    }
                    var border = fixture.level.getWorldBorder();
                    double centerX = border.getCenterX(), centerZ = border.getCenterZ(), size = border.getSize();
                    try {
                        border.setCenter(before.x, before.z);
                        border.setSize(4);
                        helper.assertTrue(!PigmeePhaseFlight.allowsMove(fixture.actor, new Vec3(3, 0, 0)),
                                "a swept hitbox partially outside the border cannot phase through");
                    } finally {
                        border.setCenter(centerX, centerZ);
                        border.setSize(size);
                    }
                }).thenIdle(3).thenExecute(() -> {
                    helper.assertTrue(fixture.toggle() && !fixture.actor.getAbilities().flying, "clearing intrinsic intent ends hover");
                    helper.assertTrue(fixture.actor.getItemBySlot(EquipmentSlot.HEAD).is(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get()),
                            "flight leaves equipped items intact");
                    if (PigmeeCompat.hasLightningTech()) NativePhaseFlight.assertIntent(helper, fixture.actor, false);
                    fixture.finish();
                });
    }

    private static final class NativePhaseFlight {
        static void activate(PigmeeServerPlayer actor) {
            com.moakiee.ae2lt.celestweave.PhaseFlightPlayerState.activate(actor);
        }

        static void assertIntent(GameTestHelper helper, PigmeeServerPlayer actor, boolean flying) {
            helper.assertTrue(com.moakiee.ae2lt.celestweave.PhaseFlightPlayerState.isFlying(actor) == flying,
                    "the LT flight projection agrees with the intrinsic command");
        }
    }

    private static final class FlightFixture {
        final GameTestHelper helper;
        final ServerLevel level;
        final BlockPos base;
        final PigmeeActorManager manager;
        final ServerPlayer owner;
        PigmeeServerPlayer actor;
        PigmeeControlLeases.Lease lease;
        int flags, movementSequence, actionSequence;
        boolean done;

        FlightFixture(GameTestHelper helper, BlockPos base) {
            this.helper = helper;
            this.base = base;
            level = helper.getLevel();
            manager = PigmeeWorkstationRuntime.manager(level.getServer());
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 6; z++) {
                level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y <= 5; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            owner = new Principal(level);
            owner.moveTo(base.getX() + .5, base.getY(), base.getZ() - 1.5, 0, 0);
            actor = manager.activate(manager.prepare(owner.getUUID(), level, Vec3.atBottomCenterOf(base), 0, PigmeeVariant.HYPERDIMENSIONAL).id);
            owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
            PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
            lease = manager.controls().acquire(owner, actor.getUUID());
            helper.onEachTick(() -> {
                if (!done) manager.controls().input(owner, lease.token, movementSequence++, flags, 0, 0);
            });
        }

        boolean toggle() {
            return manager.controls().action(owner, lease.token, actionSequence++, PigmeeControlActionPacket.TOGGLE_FLIGHT, 0, 0, 0);
        }

        boolean inBlock() {
            return level.getBlockCollisions(actor, actor.getBoundingBox()).iterator().hasNext();
        }

        void finish() {
            done = true;
            manager.deactivate(actor.getUUID());
            helper.succeed();
        }
    }

    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "PhaseQA"), ClientInformation.createDefault());
        }

        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}

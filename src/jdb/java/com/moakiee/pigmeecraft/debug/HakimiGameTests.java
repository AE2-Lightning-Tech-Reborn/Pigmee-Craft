package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.item.HakimiItem;
import com.moakiee.pigmeecraft.item.PigmeeEquipment;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class HakimiGameTests {
    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void honeyRecipeReturnsBottleInEitherOrder(GameTestHelper h) {
        for (boolean reverse : new boolean[]{false, true}) {
            var honey = new ItemStack(Items.HONEY_BOTTLE);
            var pigmee = PigmeeFumos.PIGMEE_FUMO_ITEM.toStack();
            var input = CraftingInput.of(2, 1, reverse ? List.of(pigmee, honey) : List.of(honey, pigmee));
            var recipe = h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel()).orElseThrow().value();
            var output = recipe.assemble(input, h.getLevel().registryAccess());
            h.assertTrue(output.is(PigmeeFumos.HAKIMI_FUMO_ITEM) && output.getCount() == 1, "Recipe must produce one Hakimi");
            var remaining = recipe.getRemainingItems(input);
            h.assertTrue(remaining.get(reverse ? 1 : 0).is(Items.GLASS_BOTTLE)
                    && remaining.get(reverse ? 0 : 1).isEmpty(), "Only the empty honey bottle should remain");
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void spitUsesVanillaProjectileAndSharedCooldown(GameTestHelper h) {
        var player = player(h);
        var item = PigmeeFumos.HAKIMI_FUMO_ITEM.get();
        player.setItemInHand(InteractionHand.OFF_HAND, PigmeeFumos.HAKIMI_FUMO_ITEM.toStack());
        h.assertTrue(item.use(h.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(), "Use failed");
        var spits = spits(h, player);
        h.assertTrue(spits.size() == 1 && spits.getFirst().getOwner() == player, "One player-owned vanilla spit required");
        h.assertTrue(spits.getFirst().getDeltaMovement().normalize().dot(player.getLookAngle()) > 0.99, "Spit must follow aim");
        item.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        item.use(h.getLevel(), player, InteractionHand.OFF_HAND);
        h.assertTrue(spits(h, player).size() == 1, "Both hands must share a cooldown");
        for (int tick = 0; tick < HakimiItem.COOLDOWN_TICKS; tick++) player.getCooldowns().tick();
        item.use(h.getLevel(), player, InteractionHand.OFF_HAND);
        h.assertTrue(spits(h, player).size() == 2, "Offhand must fire after cooldown");
        h.assertTrue(player.getMainHandItem().getCount() == 1 && player.getOffhandItem().getCount() == 1,
                "Spitting must not consume either Hakimi");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void normalBlockClickSpitsAndSneakPlacesRecoverableDoll(GameTestHelper h) {
        var player = player(h);
        var pos = new BlockPos(4, 1, 4);
        h.setBlock(pos, Blocks.STONE);
        var hit = new BlockHitResult(Vec3.atCenterOf(h.absolutePos(pos)).add(0, 0.5, 0),
                Direction.UP, h.absolutePos(pos), false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        var item = PigmeeFumos.HAKIMI_FUMO_ITEM.get();
        h.assertTrue(item.onItemUseFirst(player.getMainHandItem(), context).consumesAction(), "Block click should spit");
        h.assertTrue(h.getBlockState(pos.above()).isAir() && spits(h, player).size() == 1, "Ordinary click must not place");
        player.setShiftKeyDown(true);
        h.assertTrue(item.onItemUseFirst(player.getMainHandItem(), context) == InteractionResult.PASS, "Sneaking must permit placement");
        h.assertTrue(item.useOn(context).consumesAction(), "Sneaking must place even during spit cooldown");
        var state = h.getBlockState(pos.above());
        h.assertTrue(state.is(PigmeeFumos.HAKIMI_FUMO.get()) && h.getBlockEntity(pos.above()) instanceof FumoBlockEntity,
                "Placed Hakimi requires its doll block entity");
        var drops = Block.getDrops(state, h.getLevel(), h.absolutePos(pos.above()), h.getBlockEntity(pos.above()));
        h.assertTrue(drops.size() == 1 && drops.getFirst().is(item), "Breaking must return the Hakimi");
        h.assertTrue(player.getMainHandItem().isEmpty() && spits(h, player).size() == 1, "Placement consumes one doll and no extra spit");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 40)
    public static void realSpitHitsTargetForHalfHeart(GameTestHelper h) {
        var player = player(h);
        var target = h.spawn(EntityType.COW, new BlockPos(2, 2, 3));
        target.setNoAi(true);
        target.setNoGravity(true);
        target.setPos(player.getX(), player.getY(), player.getZ() + 1.5);
        var aim = target.getBoundingBox().getCenter().subtract(player.getEyePosition().add(0, -0.1, 0));
        player.setXRot((float) -Math.toDegrees(Math.atan2(aim.y, Math.sqrt(aim.x * aim.x + aim.z * aim.z))));
        float health = target.getHealth();
        PigmeeFumos.HAKIMI_FUMO_ITEM.get().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        var projectile = spits(h, player).getFirst();
        h.succeedWhen(() -> {
            h.assertTrue(target.getHealth() == health - 1.0F, "Vanilla spit must deal one point of damage; health="
                    + target.getHealth() + "; target=" + target.position() + "; spit=" + projectile.position()
                    + "; removed=" + projectile.isRemoved() + "; motion=" + projectile.getDeltaMovement());
            h.assertTrue(target.getLastHurtByMob() == player, "Damage must be credited to the player");
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 40)
    public static void spitStopsAtWalls(GameTestHelper h) {
        var player = player(h);
        for (int x = 1; x <= 3; x++) for (int y = 1; y <= 5; y++) h.setBlock(new BlockPos(x, y, 4), Blocks.STONE);
        PigmeeFumos.HAKIMI_FUMO_ITEM.get().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        var spit = spits(h, player).getFirst();
        h.succeedWhen(() -> h.assertTrue(spit.isRemoved(), "Spit must be discarded at the wall"));
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void sneakInAirDoesNotShootAndHelmetRetainsPigmeeIdentity(GameTestHelper h) {
        var player = player(h);
        player.setShiftKeyDown(true);
        var result = PigmeeFumos.HAKIMI_FUMO_ITEM.get().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        h.assertTrue(result.getResult() == InteractionResult.PASS && spits(h, player).isEmpty(), "Sneak in air should do nothing");
        player.setItemSlot(EquipmentSlot.HEAD, PigmeeFumos.HAKIMI_FUMO_ITEM.toStack());
        h.assertTrue(PigmeeEquipment.isWearingPigmee(player), "Hakimi must retain Pigmee head equipment behavior");
        h.assertTrue(!PigmeeEquipment.isWearingFlyingPigmee(player), "Hakimi must not grant flight");
        h.succeed();
    }

    private static FakePlayer player(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "HakimiQA"));
        player.setGameMode(GameType.SURVIVAL);
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setYRot(0);
        player.setXRot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, PigmeeFumos.HAKIMI_FUMO_ITEM.toStack());
        return player;
    }

    private static List<LlamaSpit> spits(GameTestHelper h, FakePlayer player) {
        return h.getLevel().getEntitiesOfClass(LlamaSpit.class, player.getBoundingBox().inflate(16),
                spit -> spit.getOwner() == player);
    }
}

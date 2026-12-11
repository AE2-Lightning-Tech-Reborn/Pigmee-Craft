package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.item.HoneyGlazedCarrotItem;
import com.moakiee.pigmeecraft.mixin.core.pigfriendship.LivingEntityJumpingAccessor;
import com.moakiee.pigmeecraft.registry.PigmeeEffects;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PigmeeCraft.MODID)
@PrefixGameTestTemplate(false)
public final class PigFriendshipGameTests {
    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void commandsApplyAndClearRegisteredEffect(GameTestHelper h) throws Exception {
        var player = player(h, 8, 2, 2);
        try {
            var source = h.getLevel().getServer().createCommandSourceStack().withEntity(player);
            var dispatcher = h.getLevel().getServer().getCommands().getDispatcher();
            dispatcher.execute("effect give @s pigmeecraft:pig_friendship 180 0", source);
            var effect = player.getEffect(PigmeeEffects.PIG_FRIENDSHIP);
            h.assertTrue(effect != null && effect.getDuration() == 3600, "Command must apply the registered effect");
            h.assertTrue(effect.getEffect().value().isBeneficial(), "Pig friendship must be beneficial");
            h.assertTrue(BuiltInRegistries.POTION.keySet().stream().noneMatch(id -> id.getNamespace().equals(PigmeeCraft.MODID)),
                    "Effect registration must not add potions");
            dispatcher.execute("effect clear @s pigmeecraft:pig_friendship", source);
            h.assertTrue(!player.hasEffect(PigmeeEffects.PIG_FRIENDSHIP), "Command must clear the effect");
            h.succeed();
        } finally {
            player.discard();
        }
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void honeyGlazedCarrotCraftsGrantsFriendshipCuresPoisonAndFeedsPigs(GameTestHelper h) {
        var honey = new ItemStack(Items.HONEY_BOTTLE);
        var input = CraftingInput.of(3, 3, List.of(
                honey.copy(), honey.copy(), honey.copy(),
                honey.copy(), new ItemStack(Items.CARROT), honey.copy(),
                honey.copy(), honey.copy(), honey.copy()));
        var recipe = h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel()).orElseThrow().value();
        var crafted = recipe.assemble(input, h.getLevel().registryAccess());
        h.assertTrue(crafted.is(PigmeeItems.HONEY_GLAZED_CARROT) && crafted.getCount() == 1,
                "8 honey bottles around 1 carrot must craft 1 honey-glazed carrot");
        var remaining = recipe.getRemainingItems(input);
        for (int slot = 0; slot < 9; slot++) {
            if (slot == 4) {
                h.assertTrue(remaining.get(slot).isEmpty(), "Center carrot must not leave a remainder");
            } else {
                h.assertTrue(remaining.get(slot).is(Items.GLASS_BOTTLE), "Honey bottle slot " + slot + " must return glass bottle");
            }
        }
        withPlayer(h, player -> {
            player.getFoodData().setFoodLevel(20);
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 400));
            var food = PigmeeItems.HONEY_GLAZED_CARROT.toStack();
            h.assertTrue(player.canEat(food.getFoodProperties(player).canAlwaysEat()),
                    "Honey-glazed carrot must remain edible when full");
            food.finishUsingItem(h.getLevel(), player);
            var effect = player.getEffect(PigmeeEffects.PIG_FRIENDSHIP);
            h.assertTrue(effect != null && effect.getDuration() == HoneyGlazedCarrotItem.PIG_FRIENDSHIP_DURATION_TICKS,
                    "Eating honey-glazed carrot must grant 3 minutes of Pig Friendship");
            h.assertTrue(!player.hasEffect(MobEffects.POISON), "Eating honey-glazed carrot must cure Poison");
            h.assertTrue(pig(h).isFood(PigmeeItems.HONEY_GLAZED_CARROT.toStack()),
                    "Vanilla pigs must recognize honey-glazed carrot as pig food");
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void emptyHandsAndBuildingItemsAttractAdultsAndBabies(GameTestHelper h) {
        withPlayer(h, player -> {
            var pig = pig(h);
            var goals = temptations(pig);
            h.assertTrue(goals.size() == 2 && goals.stream().noneMatch(TemptGoal::canUse),
                    "An empty-handed player without the effect must not tempt pigs");
            befriend(player);
            h.assertTrue(goals.stream().allMatch(TemptGoal::canUse), "Both vanilla pig temptation goals must accept the effect");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
            pig.setBaby(true);
            h.assertTrue(goals.stream().allMatch(TemptGoal::canUse), "A baby pig must follow despite unrelated held items");
            player.removeEffect(PigmeeEffects.PIG_FRIENDSHIP);
            h.assertTrue(goals.stream().noneMatch(TemptGoal::canUse), "Removing the effect must invalidate the target");
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.CARROT));
            h.assertTrue(goals.stream().anyMatch(TemptGoal::canUse), "Vanilla offhand carrot temptation must remain available");
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void vanillaRangeAndPlayerEligibilityRemainInForce(GameTestHelper h) {
        withPlayer(h, player -> {
            var pig = pig(h);
            var goal = temptations(pig).getFirst();
            befriend(player);
            player.setPos(pig.position().add(9.5, 0, 0));
            h.assertTrue(goal.canUse(), "A visible player at 9.5 blocks must be eligible");
            player.setPos(pig.position().add(10.5, 0, 0));
            h.assertTrue(!goal.canUse(), "A player at 10.5 blocks must be outside the vanilla range");
            player.setPos(pig.position().add(0, 10.5, 0));
            h.assertTrue(!goal.canUse(), "Vertical separation must count toward range");
            player.setPos(pig.position().add(6, 0, 0));
            for (var mode : new GameType[]{GameType.SURVIVAL, GameType.ADVENTURE, GameType.CREATIVE}) {
                player.setGameMode(mode);
                h.assertTrue(goal.canUse(), "Living players in " + mode + " must be eligible");
            }
            player.setGameMode(GameType.SPECTATOR);
            h.assertTrue(!goal.canUse(), "Spectators must not attract pigs");
            player.setGameMode(GameType.SURVIVAL);
            player.setHealth(0);
            h.assertTrue(!goal.canUse(), "Dead players must not attract pigs");
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void otherAnimalsAndNonPlayerEffectCarriersKeepVanillaBehavior(GameTestHelper h) {
        withPlayer(h, player -> {
            befriend(player);
            for (var type : List.of(EntityType.COW, EntityType.SHEEP, EntityType.CHICKEN, EntityType.RABBIT)) {
                var animal = type.create(h.getLevel());
                animal.setPos(pig(h).position());
                var goals = temptations(animal);
                h.assertTrue(!goals.isEmpty() && goals.stream().noneMatch(TemptGoal::canUse),
                        type + " must not be tempted by pig friendship");
            }
            player.removeEffect(PigmeeEffects.PIG_FRIENDSHIP);
            var pig = pig(h);
            pig.addEffect(new MobEffectInstance(PigmeeEffects.PIG_FRIENDSHIP, 600));
            h.assertTrue(temptations(pig).stream().noneMatch(TemptGoal::canUse),
                    "An effect on a pig must not turn it into an attraction source");
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void nearestEffectPlayerBecomesNavigationTarget(GameTestHelper h) {
        floor(h);
        var far = player(h, 10, 2, 2);
        var near = player(h, 6, 2, 2);
        try {
            befriend(far);
            befriend(near);
            var pig = pig(h);
            pig.setOnGround(true);
            var goal = temptations(pig).getFirst();
            h.assertTrue(goal.canUse(), "An effect player must be found");
            goal.start();
            goal.tick();
            h.assertTrue(near.blockPosition().equals(pig.getNavigation().getTargetPos()),
                    "Navigation must target the nearest eligible player");
            near.removeEffect(PigmeeEffects.PIG_FRIENDSHIP);
            h.assertTrue(goal.canContinueToUse(), "The farther effect player must remain eligible");
            goal.tick();
            h.assertTrue(far.blockPosition().equals(pig.getNavigation().getTargetPos()),
                    "Navigation must switch after the nearer player loses the effect");
            goal.stop();
            h.succeed();
        } finally {
            far.discard();
            near.discard();
        }
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", batch = "pig_friendship_movement", timeoutTicks = 80)
    public static void actualPigGroupWalksToPlayerAndStopsTemptationWhenCleared(GameTestHelper h) {
        floor(h);
        var player = player(h, 10, 2, 2);
        befriend(player);
        var adult = h.spawn(EntityType.PIG, new Vec3(2.5, 2, 2.5));
        var baby = h.spawn(EntityType.PIG, new Vec3(2.5, 2, 3.5));
        baby.setBaby(true);
        var fixed = h.spawn(EntityType.PIG, new Vec3(2.5, 2, 5.5));
        fixed.setNoAi(true);
        var fixedPosition = fixed.position();
        double startDistance = adult.distanceTo(player);
        double babyStartDistance = baby.distanceTo(player);
        h.runAfterDelay(40, () -> {
            try {
                h.assertTrue(adult.distanceTo(player) < startDistance - 1, "Adult pig must actually walk toward the player");
                h.assertTrue(baby.distanceTo(player) < babyStartDistance - 1, "Baby pig must actually walk toward the player");
                h.assertTrue(fixed.position().distanceTo(fixedPosition) < 0.1, "NoAI pig must stay still");
                h.assertTrue(temptations(adult).stream().anyMatch(TemptGoal::isRunning), "Vanilla temptation must be running");
                player.removeEffect(PigmeeEffects.PIG_FRIENDSHIP);
                adult.goalSelector.tick();
                h.assertTrue(temptations(adult).stream().noneMatch(TemptGoal::isRunning),
                        "Clearing the effect must stop the running temptation");
                h.succeed();
            } finally {
                player.discard();
            }
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void pigFriendshipAllowsHorseLikeRidingWithoutCarrotStick(GameTestHelper h) throws Exception {
        floor(h);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var position = h.absolutePos(new BlockPos(4, 2, 2));
        player.setPos(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
        try {
            var pig = h.spawn(EntityType.PIG, new Vec3(4.5, 2, 2.5));
            pig.setOnGround(true);
            h.assertTrue(player.startRiding(pig, true), "Player must mount the pig");
            player.addEffect(new MobEffectInstance(PigmeeEffects.PIG_FRIENDSHIP, 600));
            h.assertTrue(pig.getControllingPassenger() == null, "Unsaddled pig must not be controlled");

            pig.equipSaddle(new ItemStack(Items.SADDLE), null);
            h.assertTrue(pig.getControllingPassenger() == player,
                    "Saddled pig must be controlled by a Pig Friendship rider without a carrot on a stick");
            h.assertTrue(pig.maxUpStep() >= 1.0F, "Controlled pig must step up 1 full block like a horse");

            Method getRiddenInput = Pig.class.getDeclaredMethod("getRiddenInput", Player.class, Vec3.class);
            getRiddenInput.setAccessible(true);
            Method getRiddenSpeed = Pig.class.getDeclaredMethod("getRiddenSpeed", Player.class);
            getRiddenSpeed.setAccessible(true);
            Method tickRidden = Pig.class.getDeclaredMethod("tickRidden", Player.class, Vec3.class);
            tickRidden.setAccessible(true);

            player.xxa = 0.0F;
            player.zza = 0.0F;
            h.assertTrue(Vec3.ZERO.equals(getRiddenInput.invoke(pig, player, Vec3.ZERO)),
                    "Idle Pig Friendship rider must keep the pig stationary");
            player.xxa = 1.0F;
            player.zza = 1.0F;
            Vec3 forwardStrafe = (Vec3) getRiddenInput.invoke(pig, player, Vec3.ZERO);
            h.assertTrue(Math.abs(forwardStrafe.x - 0.5D) < 1e-4 && Math.abs(forwardStrafe.z - 1.0D) < 1e-4,
                    "Forward and strafe input must match horse steering, got " + forwardStrafe);
            player.xxa = 0.0F;
            player.zza = -1.0F;
            Vec3 backward = (Vec3) getRiddenInput.invoke(pig, player, Vec3.ZERO);
            h.assertTrue(Math.abs(backward.z - (-0.25D)) < 1e-4,
                    "Reverse input must scale by 0.25 like a horse, got " + backward);

            float friendSpeed = (float) getRiddenSpeed.invoke(pig, player);
            double expectedFriendSpeed = pig.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.65D;
            h.assertTrue(Math.abs(friendSpeed - expectedFriendSpeed) < 1e-4,
                    "Pig Friendship riding speed mismatch: " + friendSpeed);

            player.setJumping(true);
            pig.setOnGround(true);
            pig.setDeltaMovement(Vec3.ZERO);
            tickRidden.invoke(pig, player, Vec3.ZERO);
            h.assertTrue(pig.getDeltaMovement().y > 0.2D,
                    "Grounded pig must jump immediately inside tickRidden without waiting for aiStep delay");
            h.assertTrue(!((LivingEntityJumpingAccessor) pig).pigmeecraft$isJumping(),
                    "Grounded immediate jump must not leave pig.jumping stuck true");
            player.setJumping(false);
            tickRidden.invoke(pig, player, Vec3.ZERO);
            h.assertTrue(!((LivingEntityJumpingAccessor) pig).pigmeecraft$isJumping(),
                    "Releasing jump must keep the pig's jump flag clear");

            player.removeEffect(PigmeeEffects.PIG_FRIENDSHIP);
            h.assertTrue(pig.getControllingPassenger() == null,
                    "Clearing Pig Friendship must remove stick-free control");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT_ON_A_STICK));
            h.assertTrue(pig.getControllingPassenger() == player,
                    "Vanilla carrot-on-a-stick control must still work without Pig Friendship");
            Vec3 vanillaInput = (Vec3) getRiddenInput.invoke(pig, player, Vec3.ZERO);
            h.assertTrue(Math.abs(vanillaInput.z - 1.0D) < 1e-4 && Math.abs(vanillaInput.x) < 1e-4,
                    "Vanilla carrot-on-a-stick must keep constant forward steering");
            float vanillaSpeed = (float) getRiddenSpeed.invoke(pig, player);
            double expectedVanillaSpeed = pig.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.225D;
            h.assertTrue(Math.abs(vanillaSpeed - expectedVanillaSpeed) < 1e-4,
                    "Vanilla carrot-on-a-stick speed must remain unchanged: " + vanillaSpeed);
            h.succeed();
        } finally {
            player.stopRiding();
            player.discard();
        }
    }

    private static Pig pig(GameTestHelper h) {
        var pig = EntityType.PIG.create(h.getLevel());
        var position = h.absolutePos(new BlockPos(2, 2, 2));
        pig.setPos(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
        return pig;
    }

    private static List<TemptGoal> temptations(Mob mob) {
        return mob.goalSelector.getAvailableGoals().stream()
                .map(wrapped -> wrapped.getGoal()).filter(TemptGoal.class::isInstance)
                .map(TemptGoal.class::cast).toList();
    }

    private static FakePlayer player(GameTestHelper h, int x, int y, int z) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "PigFriendQA"));
        player.setGameMode(GameType.SURVIVAL);
        var position = h.absolutePos(new BlockPos(x, y, z));
        player.setPos(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
        h.getLevel().addNewPlayer(player);
        return player;
    }

    private static void befriend(FakePlayer player) {
        player.addEffect(new MobEffectInstance(PigmeeEffects.PIG_FRIENDSHIP, 600));
    }

    private static void withPlayer(GameTestHelper h, Consumer<FakePlayer> assertion) {
        var player = player(h, 8, 2, 2);
        try {
            assertion.accept(player);
            h.succeed();
        } finally {
            player.discard();
        }
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 7; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
}

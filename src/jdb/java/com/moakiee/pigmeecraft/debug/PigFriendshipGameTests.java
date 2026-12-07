package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.registry.PigmeeEffects;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigFriendshipGameTests {
    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void honeyGlazedCarrotCraftsAndGrantsPigFriendship(GameTestHelper helper) {
        Player player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "PigmeeFoodTest"));
        var grid = new TransientCraftingContainer(player.inventoryMenu, 3, 3);
        for (int slot = 0; slot < grid.getContainerSize(); slot++) {
            grid.setItem(slot, new ItemStack(slot == 4 ? Items.CARROT : Items.HONEY_BOTTLE));
        }
        var level = helper.getLevel();
        var recipes = level.getRecipeManager();
        var carrotRecipe = recipes.getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow();
        var carrot = carrotRecipe.assemble(grid, level.registryAccess());
        helper.assertTrue(carrot.is(PigmeeItems.HONEY_GLAZED_CARROT.get())
                        && carrotRecipe.getRemainingItems(grid).stream().filter(s -> s.is(Items.GLASS_BOTTLE)).count() == 8,
                "The recipe must produce a honey-glazed carrot and return eight bottles");

        grid.clearContent();
        grid.setItem(0, carrot.copy());
        grid.setItem(1, new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get()));
        var hakimiRecipe = recipes.getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow();
        helper.assertTrue(hakimiRecipe.getId().equals(PigmeeCraft.id("hakimi_fumo")), "Expected the Hakimi recipe");

        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        carrot.getItem().finishUsingItem(carrot, level, player);
        var friendship = player.getEffect(PigmeeEffects.PIG_FRIENDSHIP.get());
        helper.assertTrue(friendship != null && friendship.getDuration() == 3600 && !player.hasEffect(MobEffects.POISON),
                "Eating must grant 180 seconds of Pig Friendship and cure Poison");
        helper.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void pigFriendshipControlsSaddledPig(GameTestHelper helper) throws ReflectiveOperationException {
        var pig = helper.spawn(EntityType.PIG, 2, 2, 2);
        Player player = helper.makeMockSurvivalPlayer();
        helper.assertTrue(pig.isFood(new ItemStack(PigmeeItems.HONEY_GLAZED_CARROT.get())), "Pigs must accept the tagged food");
        helper.assertTrue(player.startRiding(pig, true), "Mounting must succeed");
        try {
            player.addEffect(new MobEffectInstance(PigmeeEffects.PIG_FRIENDSHIP.get(), 600));
            helper.assertTrue(pig.getControllingPassenger() == null, "An unsaddled pig cannot be controlled");
            pig.equipSaddle(null);
            helper.assertTrue(pig.getControllingPassenger() == player && pig.maxUpStep() >= 1.0F,
                    "A saddled pig must accept the friendly rider and step one block");

            var riddenInput = Pig.class.getDeclaredMethod("getRiddenInput", Player.class, Vec3.class);
            riddenInput.setAccessible(true);
            player.xxa = 1.0F;
            player.zza = -1.0F;
            helper.assertTrue(new Vec3(0.5, 0, -0.25).equals(riddenInput.invoke(pig, player, Vec3.ZERO)),
                    "Pig Friendship must enable strafe and reverse input");

            var tickRidden = Pig.class.getDeclaredMethod("tickRidden", Player.class, Vec3.class);
            tickRidden.setAccessible(true);
            player.setJumping(true);
            pig.setOnGround(true);
            tickRidden.invoke(pig, player, Vec3.ZERO);
            helper.assertTrue(pig.getDeltaMovement().y > 0.2, "A grounded pig must jump on rider input");

            player.removeEffect(PigmeeEffects.PIG_FRIENDSHIP.get());
            helper.assertTrue(pig.getControllingPassenger() == null, "The effect must grant stick-free control only while active");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT_ON_A_STICK));
            helper.assertTrue(pig.getControllingPassenger() == player
                            && new Vec3(0, 0, 1).equals(riddenInput.invoke(pig, player, Vec3.ZERO)),
                    "Vanilla carrot-on-a-stick control must retain its forward movement");
            helper.succeed();
        } finally {
            player.stopRiding();
            player.discard();
        }
    }
}

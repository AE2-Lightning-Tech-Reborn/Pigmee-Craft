package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilCraftRuntime;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeBlock;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeEffects;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeSmithing;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PigmeeCraft.MODID)
@PrefixGameTestTemplate(false)
public final class PigmeeAnvilCraftGameTests {
    private static final String TEMPLATE = "pigmee_station_empty";

    @GameTest(template = TEMPLATE)
    public static void recipesFollowAnvilCraftAvailability(GameTestHelper helper) {
        boolean anvilCraft = AnvilPigmees.loaded();
        for (String path : List.of("royal_pigmee_fumo", "ember_pigmee_fumo",
                "frost_pigmee_fumo", "transcendent_pigmee_fumo")) {
            helper.assertTrue(BuiltInRegistries.BLOCK.getOptional(PigmeeCraft.id(path)).isPresent() == anvilCraft,
                    "Unexpected AnvilCraft Pigmee block registration: " + path);
            helper.assertTrue(BuiltInRegistries.ITEM.getOptional(PigmeeCraft.id(path)).isPresent() == anvilCraft,
                    "Unexpected AnvilCraft Pigmee item registration: " + path);
        }
        helper.assertTrue(BuiltInRegistries.ITEM.getOptional(PigmeeCraft.id("enchanted_golden_carrot")).isPresent() == anvilCraft,
                "Unexpected AnvilCraft ingredient registration");
        helper.assertTrue(BuiltInRegistries.RECIPE_SERIALIZER.getOptional(PigmeeCraft.id("feed_transcendent_pigmee")).isPresent() == anvilCraft,
                "Unexpected AnvilCraft recipe serializer registration");
        var manager = helper.getLevel().getRecipeManager();
        for (String recipe : List.of("royal_pigmee", "ember_pigmee", "frost_pigmee", "transcendent_pigmee",
                "enchanted_golden_carrot", "feed_transcendent_pigmee")) {
            helper.assertTrue(manager.byKey(PigmeeCraft.id("anvilcraft/" + recipe)).isPresent() == AnvilPigmees.loaded(),
                    "Forge conditions gate the " + recipe + " recipe");
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void fallingAnvilCrystallizesRoyalPigmee(GameTestHelper helper) {
        if (!AnvilPigmees.loaded()) {
            helper.succeed();
            return;
        }
        var level = helper.getLevel();
        var cauldron = new BlockPos(2, 1, 2);
        var above = cauldron.above(3);
        helper.setBlock(cauldron, Blocks.POWDER_SNOW_CAULDRON);
        var center = Vec3.atBottomCenterOf(helper.absolutePos(cauldron)).add(0, 0.35, 0);
        var royal = new ItemEntity(level, center.x, center.y, center.z,
                new ItemStack(AnvilPigmees.item(Variant.ROYAL)), 0, 0, 0);
        level.addFreshEntity(royal);
        helper.setBlock(above, Blocks.ANVIL);
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.CAULDRON, cauldron);
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(cauldron)).inflate(1),
                    item -> item.getItem().is(AnvilPigmees.item(Variant.FROST))).size() == 1,
                    "AnvilCraft crystallization drops a Frost Pigmee");
        });
    }

    @GameTest(template = TEMPLATE)
    public static void feedingPlacementAndDropsPreserveData(GameTestHelper helper) {
        if (!AnvilPigmees.loaded()) {
            helper.succeed();
            return;
        }
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var recipe = (CraftingRecipe) level.getRecipeManager()
                .byKey(PigmeeCraft.id("anvilcraft/feed_transcendent_pigmee")).orElseThrow();
        var grid = new TransientCraftingContainer(player.inventoryMenu, 2, 2);
        var start = namedTranscendentPigmee();
        PigmeeStackData.setTemplate(start, new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        PigmeeStackData.toggleMode(start);
        grid.setItem(0, start);
        grid.setItem(3, new ItemStack(AnvilPigmees.enchantedGoldenCarrot().get()));
        for (int chance : new int[]{30, 10, 0}) {
            helper.assertTrue(recipe.matches(grid, level), "Feeding below the cap matches the recipe");
            var next = recipe.assemble(grid, level.registryAccess());
            helper.assertTrue(PigmeeStackData.consumptionPercent(next) == chance, "Feeding reduces consumption");
            grid.setItem(0, next);
        }
        helper.assertTrue(!recipe.matches(grid, level), "Three feedings reach the cap");
        var stack = grid.getItem(0);
        var expected = stack.copy();
        var support = new BlockPos(2, 1, 2);
        helper.setBlock(support, Blocks.STONE);
        var pos = helper.absolutePos(support);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var item = AnvilPigmees.item(Variant.TRANSCENDENT);
        helper.assertTrue(item.place(new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, hit))
                .consumesAction(), "Pigmee places");
        var fumo = (FumoBlockEntity) helper.getBlockEntity(support.above());
        helper.assertTrue(fumo.getBlockState().getValue(AnvilPigmeeBlock.EMBER_MODE), "Placement preserves Ember mode");
        fumo.load(fumo.saveWithoutMetadata());
        var drops = Block.getDrops(fumo.getBlockState(), level, fumo.getBlockPos(), fumo);
        helper.assertTrue(drops.size() == 1 && ItemStack.matches(expected, drops.get(0)), "Loot preserves complete item data");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void smithingAcceptsPigmeeTemplates(GameTestHelper helper) {
        if (!AnvilPigmees.loaded()) {
            helper.succeed();
            return;
        }
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        for (var table : List.of(Blocks.SMITHING_TABLE, anvilTable("royal_smithing_table"), anvilTable("ember_smithing_table"))) {
            if (table == Blocks.AIR) continue;
            var pos = new BlockPos(2, 1, 2);
            helper.setBlock(pos, table);
            var menu = table.defaultBlockState().getMenuProvider(level, helper.absolutePos(pos))
                    .createMenu(1, player.getInventory(), player);
            var template = namedTranscendentPigmee();
            for (int feeding = 0; feeding < 3; feeding++) template = PigmeeStackData.feed(template);
            helper.assertTrue(PigmeeSmithing.bindTemplate(template, new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE), level),
                    "Armor trim template can be copied");
            helper.assertTrue(menu.getSlot(0).mayPlace(template), "Table accepts the copied template");
            menu.getSlot(0).set(template);
            menu.getSlot(1).set(new ItemStack(Items.DIAMOND_CHESTPLATE));
            menu.getSlot(2).set(new ItemStack(Items.REDSTONE));
            var result = menu.getSlot(3).getItem();
            helper.assertTrue(ArmorTrim.getTrim(level.registryAccess(), result).isPresent(), "Copied template produces armor trim");
            menu.getSlot(3).onTake(player, result);
            helper.assertTrue(menu.getSlot(0).getItem() == template, "Fed template survives taking the output");
            helper.assertTrue(menu.getSlot(1).getItem().isEmpty() && menu.getSlot(2).getItem().isEmpty(),
                    "The result consumes base and addition");

            var royal = new ItemStack(AnvilPigmees.item(Variant.ROYAL));
            helper.assertTrue(menu.getSlot(0).mayPlace(royal), "Royal Pigmee fits upgrade template slot");
            menu.getSlot(0).set(royal);
            menu.getSlot(1).set(new ItemStack(Items.DIAMOND_CHESTPLATE));
            menu.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT));
            helper.assertTrue(menu.getSlot(3).getItem().is(Items.NETHERITE_CHESTPLATE), "Royal Pigmee substitutes for Netherite");
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void frostEffectsUseForgeDamageAndEquipment(GameTestHelper helper) {
        if (!AnvilPigmees.loaded()) {
            helper.succeed();
            return;
        }
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        var frost = new ItemStack(AnvilPigmees.item(Variant.FROST));
        frost.enchant(Enchantments.SHARPNESS, 3);
        player.setItemSlot(EquipmentSlot.HEAD, frost);
        try {
            helper.assertTrue(AnvilPigmeeEffects.unarmedAttackBonus(player) == 3, "Helmet enchantments add unarmed damage once");
            helper.assertTrue(!player.hurt(player.damageSources().freeze(), 2.0F), "Frost cancels freeze damage");
        } finally {
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void thrownPigmeeRetainsDataOnLanding(GameTestHelper helper) {
        if (!AnvilPigmees.loaded()) {
            helper.succeed();
            return;
        }
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var start = helper.absolutePos(new BlockPos(2, 3, 2));
        var landing = new BlockPos(2, 2, 2);
        helper.setBlock(landing.below(), Blocks.STONE);
        player.setPos(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
        player.setXRot(90.0F);
        var stack = namedTranscendentPigmee();
        var expected = stack.copy();
        AnvilCraftRuntime.throwPigmee(level, player, stack);
        helper.assertTrue(stack.isEmpty(), "Survival throws remove one Pigmee");
        var falling = level.getEntitiesOfClass(FallingBlockEntity.class, new AABB(start).inflate(3),
                entity -> entity.getBlockState().is(AnvilPigmees.block(Variant.TRANSCENDENT)));
        helper.assertTrue(falling.size() == 1 && ItemStack.matches(expected, PigmeeStackData.recoverProjectile(falling.get(0))),
                "The projectile stores the exact thrown stack");
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(AnvilPigmees.block(Variant.TRANSCENDENT), landing);
            var fumo = (FumoBlockEntity) helper.getBlockEntity(landing);
            var drops = Block.getDrops(fumo.getBlockState(), level, fumo.getBlockPos(), fumo);
            helper.assertTrue(drops.size() == 1 && ItemStack.matches(expected, drops.get(0)), "Landing retains item data");
        });
    }

    private static Block anvilTable(String id) {
        return BuiltInRegistries.BLOCK.get(new ResourceLocation("anvilcraft", id));
    }

    private static ItemStack namedTranscendentPigmee() {
        var stack = new ItemStack(AnvilPigmees.item(Variant.TRANSCENDENT)).setHoverName(Component.literal("Test Pigmee"));
        stack.enchant(Enchantments.SHARPNESS, 2);
        stack.getOrCreateTag().putInt("RepairCost", 4);
        return stack;
    }
}

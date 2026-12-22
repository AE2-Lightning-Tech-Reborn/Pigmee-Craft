package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeBlock;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeEffects;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import com.mojang.authlib.GameProfile;
import dev.dubhe.anvilcraft.api.event.AnvilEvent;
import dev.dubhe.anvilcraft.entity.RailgunAnvilEntity;
import dev.dubhe.anvilcraft.init.item.ModComponents;
import dev.dubhe.anvilcraft.inventory.EmberSmithingMenu;
import dev.dubhe.anvilcraft.inventory.RoyalSmithingMenu;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PowderSnowBlock;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigmeeAnvilCraftGameTests {
    @GameTest(template = "pigmee_station_empty")
    public static void anvilCraftRegistrationsAndPigsPlusGateTheirRecipes(GameTestHelper h) {
        boolean anvilCraft = AnvilPigmees.loaded();
        for (String path : List.of("royal_pigmee_fumo", "ember_pigmee_fumo",
                "frost_pigmee_fumo", "transcendent_pigmee_fumo")) {
            h.assertTrue(
                    BuiltInRegistries.BLOCK.getOptional(PigmeeCraft.id(path)).isPresent() == anvilCraft,
                    "Unexpected AnvilCraft Pigmee block registration: " + path);
            h.assertTrue(
                    BuiltInRegistries.ITEM.getOptional(PigmeeCraft.id(path)).isPresent() == anvilCraft,
                    "Unexpected AnvilCraft Pigmee item registration: " + path);
        }
        h.assertTrue(
                BuiltInRegistries.ITEM.getOptional(PigmeeCraft.id("enchanted_golden_carrot")).isPresent() == anvilCraft,
                "Unexpected AnvilCraft ingredient registration");
        h.assertTrue(
                BuiltInRegistries.RECIPE_SERIALIZER.getOptional(PigmeeCraft.id("feed_transcendent_pigmee")).isPresent() == anvilCraft,
                "Unexpected AnvilCraft recipe serializer registration");
        for (String path : List.of("royal_pigmee", "ember_pigmee", "frost_pigmee", "transcendent_pigmee",
                "enchanted_golden_carrot", "feed_transcendent_pigmee", "transcendium_ingots_from_pigmee",
                "transcendence_deco_block", "transcendence_deco_outline")) {
            h.assertTrue(h.getLevel().getRecipeManager().byKey(recipeId(path)).isPresent() == AnvilPigmees.loaded(),
                    "Unexpected AnvilCraft recipe availability: " + path);
        }
        boolean pigsPlus = ModList.get().isLoaded("anvilcraft_pigsplus");
        h.assertTrue(h.getLevel().getRecipeManager().byKey(recipeId("transcendent_pigmee_collision")).isPresent() == pigsPlus,
                "Collision recipe must require PigsPlus");
        if (pigsPlus) AnvilTests.testCollision(h);
        h.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void pigmeesCraftFeedAndSmithInTheirMenus(GameTestHelper h) {
        if (!AnvilPigmees.loaded()) {
            h.succeed();
            return;
        }

        AnvilTests.checkRecipesAndMenus(h);
    }

    @GameTest(template = "pigmee_station_empty")
    public static void frostAndEmberAffectTheWorldAndKeepTheirData(GameTestHelper h) {
        if (skipWithoutAnvilCraft(h)) return;
        var level = h.getLevel();
        var pos = new BlockPos(3, 2, 3);
        var water = pos.east();
        h.setBlock(water, Blocks.WATER);
        h.setBlock(pos, AnvilPigmees.block(Variant.FROST));
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack frost = AnvilPigmees.item(Variant.FROST).getDefaultInstance();
        frost.enchant(level.holderLookup(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
        frost.enchant(level.holderLookup(Registries.ENCHANTMENT).getOrThrow(Enchantments.MENDING), 1);
        player.setItemSlot(EquipmentSlot.HEAD, frost);
        h.assertTrue(PowderSnowBlock.canEntityWalkOnPowderSnow(player) && !player.hurt(level.damageSources().freeze(), 1),
                "Frost equipment did not protect the wearer");
        h.assertTrue(AnvilPigmeeEffects.unarmedAttackBonus(player) == 4, "Unarmed damage did not count enchantment levels");
        player.setItemInHand(InteractionHand.MAIN_HAND, Items.STICK.getDefaultInstance());
        h.assertTrue(AnvilPigmeeEffects.unarmedAttackBonus(player) == 0, "A held weapon must suppress the unarmed bonus");

        var absolutePos = h.absolutePos(pos);
        var frostState = level.getBlockState(absolutePos);
        h.assertTrue(level.getBlockTicks().hasScheduledTick(absolutePos, frostState.getBlock()), "Placement did not schedule the frost effect");
        frostState.tick(level, absolutePos, level.getRandom());
        h.assertBlockPresent(Blocks.ICE, water);

        var transcendent = AnvilPigmees.item(Variant.TRANSCENDENT).getDefaultInstance();
        transcendent.set(DataComponents.CUSTOM_NAME, Component.literal("Warm Pigmee"));
        PigmeeStackData.toggleMode(transcendent);
        transcendent = PigmeeStackData.feed(transcendent);
        var state = AnvilPigmees.block(Variant.TRANSCENDENT).projectileState(transcendent);
        h.setBlock(pos, state);
        FumoBlockEntity doll = h.getBlockEntity(pos);
        doll.applyComponentsFromItemStack(transcendent);
        h.assertTrue(doll.getBlockState().getLightEmission(level, absolutePos) == 5, "Placed Ember mode must emit light level 5");
        var drops = Block.getDrops(state, level, absolutePos, doll);
        h.assertTrue(drops.size() == 1 && ItemStack.matches(drops.getFirst(), transcendent), "Breaking a doll must preserve mode and feeding");
        state.tick(level, absolutePos, level.getRandom());
        h.assertBlockPresent(Blocks.WATER, water);
        h.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void railgunAndManualThrowRetainPigmeeComponents(GameTestHelper h) {
        if (!AnvilPigmees.loaded()) {
            h.succeed();
            return;
        }
        AnvilTests.fireRailgun(h);
        h.succeed();
    }

    @GameTest(template = "pigmee_station_empty", timeoutTicks = 200)
    public static void piglinApproachesAndWearsEmberPigmee(GameTestHelper h) {
        if (skipWithoutAnvilCraft(h)) return;
        for (int x = 0; x <= 4; x++) {
            for (int z = 1; z <= 3; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        var piglin = h.spawn(EntityType.PIGLIN, new BlockPos(0, 2, 2));
        piglin.setCanPickUpLoot(true);
        piglin.setImmuneToZombification(true);
        var ember = h.spawnItem(AnvilPigmees.item(Variant.EMBER), new Vec3(4.5, 2.0, 2.5));

        h.succeedWhen(() -> h.assertTrue(ember.isRemoved()
                && PigmeeStackData.is(piglin.getItemBySlot(EquipmentSlot.HEAD), Variant.EMBER),
                "Piglin must walk to the Ember Pigmee and equip it"));
    }

    @GameTest(template = "pigmee_station_empty")
    public static void royalPigmeeDiscountsVillagerOffers(GameTestHelper h) {
        if (skipWithoutAnvilCraft(h)) return;
        var villager = h.spawn(EntityType.VILLAGER, new BlockPos(2, 2, 2));
        villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.LIBRARIAN));
        var offer = new MerchantOffer(new ItemCost(Items.EMERALD, 10), Items.BOOK.getDefaultInstance(), 4, 1, 0.0F);
        villager.getOffers().clear();
        villager.getOffers().add(offer);

        var player = h.makeMockPlayer(GameType.SURVIVAL);
        villager.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(offer.getCostA().getCount() == 10, "Normal trade price changed");
        villager.setTradingPlayer(null);
        player.setItemSlot(EquipmentSlot.HEAD, AnvilPigmees.item(Variant.ROYAL).getDefaultInstance());
        villager.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(offer.getCostA().getCount() == 8, "Royal Pigmee did not discount the trade");
        villager.setTradingPlayer(null);
        h.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void royalPigmeeIncreasesRiptideDamage(GameTestHelper h) {
        if (skipWithoutAnvilCraft(h)) return;
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(40.0);
        var trident = Items.TRIDENT.getDefaultInstance();
        var control = h.spawn(EntityType.VILLAGER, new BlockPos(1, 2, 2));
        player.startAutoSpinAttack(20, 8.0F, trident);
        player.attack(control);
        h.assertTrue(control.getHealth() == 12.0F, "Expected an unmodified Riptide hit");

        var boosted = h.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 2));
        player.setItemSlot(EquipmentSlot.HEAD, AnvilPigmees.item(Variant.ROYAL).getDefaultInstance());
        player.startAutoSpinAttack(20, 8.0F, trident);
        player.attack(boosted);
        h.assertTrue(boosted.getHealth() == 8.0F, "Royal Pigmee must add four damage to the Riptide hit");
        h.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void elementalPigmeesApplyBiomePenalties(GameTestHelper h) {
        if (skipWithoutAnvilCraft(h)) return;
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var origin = h.absolutePos(new BlockPos(2, 2, 2));
        var pos = new BlockPos((origin.getX() & ~15) + 8, (origin.getY() & ~15) + 8, (origin.getZ() & ~15) + 8);
        player.setPos(Vec3.atCenterOf(pos));
        player.setItemSlot(EquipmentSlot.OFFHAND, AnvilPigmees.item(Variant.EMBER).getDefaultInstance());
        withBiome(h.getLevel(), pos, Biomes.DESERT, () -> {
            tickPigmeeEffects(player);
            h.assertTrue(player.hasEffect(MobEffects.WEAKNESS), "Carrying Ember Pigmee in a desert must cause Weakness");
        });
        player.setItemSlot(EquipmentSlot.OFFHAND, AnvilPigmees.item(Variant.FROST).getDefaultInstance());
        withBiome(h.getLevel(), pos, Biomes.SNOWY_PLAINS, () -> {
            float before = player.getHealth();
            tickPigmeeEffects(player);
            h.assertTrue(player.getHealth() == before - 1.0F && player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "Carrying Frost Pigmee in a snowy biome must damage and slow the player");
        });
        h.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void emberPigmeeBurnsItsCarrierInTheNether(GameTestHelper h) {
        if (skipWithoutAnvilCraft(h)) return;
        var nether = h.getLevel().getServer().getLevel(Level.NETHER);
        var player = new Player(nether, BlockPos.ZERO, 0.0F, new GameProfile(UUID.randomUUID(), "NetherPigmeeQA")) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
        tickPigmeeEffects(player);
        h.assertTrue(!player.isOnFire(), "Nether player without Ember Pigmee caught fire");

        player.getInventory().setItem(9, AnvilPigmees.item(Variant.EMBER).getDefaultInstance());
        tickPigmeeEffects(player);
        h.assertTrue(player.isOnFire(), "Ember Pigmee in the backpack must ignite its Nether carrier");
        float before = player.getHealth();
        player.hurt(nether.damageSources().inFire(), 2.0F);
        h.assertTrue(player.getHealth() == before - 4.0F, "Ember Pigmee carrier must receive double fire damage");
        h.succeed();
    }

    private static boolean skipWithoutAnvilCraft(GameTestHelper h) {
        if (AnvilPigmees.loaded()) return false;
        h.succeed();
        return true;
    }

    private static void withBiome(ServerLevel level, BlockPos pos, ResourceKey<Biome> key, Runnable test) {
        var biome = level.holderLookup(Registries.BIOME).getOrThrow(key);
        var chunk = level.getChunkAt(pos);
        var sections = chunk.getSections();
        int index = chunk.getSectionIndex(pos.getY());
        var original = sections[index];
        var fixture = new LevelChunkSection(original.getStates(), original.getBiomes());
        fixture.fillBiomesFromNoise((x, y, z, sampler) -> biome, level.getChunkSource().randomState().sampler(),
                SectionPos.blockToSectionCoord(pos.getX()) * 4, SectionPos.blockToSectionCoord(pos.getY()) * 4,
                SectionPos.blockToSectionCoord(pos.getZ()) * 4);
        sections[index] = fixture;
        try {
            if (!level.getBiome(pos).is(key)) throw new AssertionError("Incorrect test biome at " + pos);
            test.run();
        } finally {
            sections[index] = original;
        }
    }

    private static void tickPigmeeEffects(Player player) {
        player.tickCount = 20;
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
    }

    private static ItemStack craft(GameTestHelper h, String path, ItemStack... ingredients) {
        var recipe = (CraftingRecipe) h.getLevel().getRecipeManager().byKey(recipeId(path)).orElseThrow().value();
        var input = CraftingInput.of(ingredients.length, 1, List.of(ingredients));
        h.assertTrue(recipe.matches(input, h.getLevel()), "Recipe rejected inputs: " + path);
        return recipe.assemble(input, h.getLevel().registryAccess());
    }

    private static ItemStack smith(GameTestHelper h, SmithingMenu menu, ItemStack template, ItemStack base, ItemStack addition) {
        h.assertTrue(menu.getSlot(0).mayPlace(template), "Smithing table rejected template " + template);
        menu.getSlot(0).set(template);
        menu.getSlot(1).set(base);
        menu.getSlot(2).set(addition);
        return menu.getSlot(3).getItem().copy();
    }

    private static ResourceLocation recipeId(String path) {
        return PigmeeCraft.id("anvilcraft/" + path);
    }

    private static ItemStack anvilItem(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("anvilcraft", path)).getDefaultInstance();
    }

    private static final class AnvilTests {
        private static void testCollision(GameTestHelper h) {
            var level = h.getLevel();
            var pos = h.absolutePos(new BlockPos(4, 6, 4));
            Block alloy = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("anvilcraft:transcendium_block"));
            Block pigAnvil = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("anvilcraft_pigsplus:pig_anvil"));
            level.setBlockAndUpdate(pos, alloy.defaultBlockState());
            var falling = FallingBlockEntity.fall(level, pos.above(), pigAnvil.defaultBlockState());
            NeoForge.EVENT_BUS.post(new AnvilEvent.CollisionBlock(level, pos, falling, 32));
            h.assertTrue(level.getBlockState(pos).isAir() && falling.isRemoved(), "Accelerator collision must consume both inputs");
            h.assertItemEntityCountIs(AnvilPigmees.item(Variant.TRANSCENDENT), new BlockPos(4, 6, 4), 3, 1);
        }

        private static void checkRecipesAndMenus(GameTestHelper h) {
            var level = h.getLevel();
            var player = h.makeMockPlayer(GameType.SURVIVAL);
            var menu = new SmithingMenu(0, player.getInventory());
            ItemStack royal = craft(h, "royal_pigmee", anvilItem("royal_steel_upgrade_smithing_template"), anvilItem("royal_steel_block"));
            h.assertTrue(royal.is(AnvilPigmees.item(Variant.ROYAL)), "Royal Pigmee crafting failed");

            ItemStack ember = smith(h, menu, anvilItem("ember_metal_upgrade_smithing_template"),
                    royal.copy(), anvilItem("ember_metal_block"));
            ItemStack frost = smith(h, menu, anvilItem("frost_metal_upgrade_smithing_template"),
                    royal.copy(), anvilItem("frost_metal_block"));
            h.assertTrue(ember.is(AnvilPigmees.item(Variant.EMBER)) && frost.is(AnvilPigmees.item(Variant.FROST)), "Elemental upgrade failed");

            var forge = new EmberSmithingMenu(0, player.getInventory());
            forge.getSlot(0).set(anvilItem("two_to_one_smithing_template"));
            forge.getSlot(1).set(anvilItem("multiphase_transcendium"));
            forge.getSlot(2).set(ember);
            forge.getSlot(3).set(frost);
            ItemStack transcendent = forge.getSlot(10).getItem().copy();
            h.assertTrue(transcendent.is(AnvilPigmees.item(Variant.TRANSCENDENT)) && transcendent.has(ModComponents.ETERNAL),
                    "Two-to-one forge must yield the eternal pigmee");

            checkForgeTemplate(h, new EmberSmithingMenu(0, player.getInventory()), transcendent.copy(),
                    anvilItem("two_to_one_smithing_template"), anvilItem("multiphase_transcendium"), transcendent, ember, frost);
            checkForgeTemplate(h, new EmberSmithingMenu(0, player.getInventory()), transcendent.copy(),
                    anvilItem("four_to_one_smithing_template"), anvilItem("heavy_halberd_core"), anvilItem("ember_metal_heavy_halberd"),
                    anvilItem("ember_metal_sword"), anvilItem("ember_metal_axe"), Items.TRIDENT.getDefaultInstance(), Items.MACE.getDefaultInstance());
            checkForgeTemplate(h, new EmberSmithingMenu(0, player.getInventory()), transcendent.copy(),
                    anvilItem("eight_to_one_smithing_template"), anvilItem("multiphase_matter"), anvilItem("multitool"),
                    Items.SHEARS.getDefaultInstance(), Items.FLINT_AND_STEEL.getDefaultInstance(), Items.BRUSH.getDefaultInstance(),
                    Items.SPYGLASS.getDefaultInstance(), anvilItem("magnet"), Items.FISHING_ROD.getDefaultInstance(),
                    Items.CARROT_ON_A_STICK.getDefaultInstance(), Items.WARPED_FUNGUS_ON_A_STICK.getDefaultInstance());

            transcendent.set(DataComponents.CUSTOM_NAME, Component.literal("Test Pigmee"));
            PigmeeStackData.toggleMode(transcendent);
            ItemStack carrot = craft(h, "enchanted_golden_carrot", Items.GOLDEN_CARROT.getDefaultInstance(), anvilItem("enchanted_gold_ingot"));
            for (int chance : new int[]{30, 10, 0}) {
                transcendent = craft(h, "feed_transcendent_pigmee", transcendent, carrot);
                h.assertTrue(PigmeeStackData.consumptionPercent(transcendent) == chance
                        && PigmeeStackData.ember(transcendent) && transcendent.has(DataComponents.CUSTOM_NAME), "Feeding must preserve pigmee data");
            }

            var royalMenu = new RoyalSmithingMenu(0, player.getInventory());
            h.assertTrue(royalMenu.getSlot(0).mayPlace(royal), "Royal smithing table rejected the Royal Pigmee");
            royalMenu.getSlot(0).set(royal);
            royalMenu.getSlot(1).set(Items.DIAMOND_SWORD.getDefaultInstance());
            royalMenu.getSlot(2).set(anvilItem("royal_steel_ingot"));
            h.assertTrue(royalMenu.getSlot(3).getItem().is(anvilItem("royal_steel_sword").getItem()), "Royal Pigmee did not match Royal Steel smithing");
            h.assertTrue(smith(h, menu, royal.copy(), Items.DIAMOND_SWORD.getDefaultInstance(),
                    Items.NETHERITE_INGOT.getDefaultInstance()).is(Items.NETHERITE_SWORD), "Royal Pigmee did not match Netherite smithing");

            h.assertTrue(smith(h, menu, transcendent, Items.DIAMOND_SWORD.getDefaultInstance(),
                    Items.NETHERITE_INGOT.getDefaultInstance()).is(Items.NETHERITE_SWORD), "Transcendent Pigmee did not match Netherite smithing");
            Slot result = menu.getSlot(3);
            h.assertTrue(result.mayPickup(player), "Substituted result cannot be taken");
            result.onTake(player, result.remove(1));
            h.assertTrue(ItemStack.matches(menu.getSlot(0).getItem(), transcendent) && menu.getSlot(1).getItem().isEmpty()
                    && menu.getSlot(2).getItem().isEmpty(), "Taking a fed recipe must preserve the pigmee and consume both materials");

            PigmeeStackData.setTemplate(transcendent, Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE.getDefaultInstance());
            ItemStack trimmed = smith(h, menu, transcendent, Items.DIAMOND_CHESTPLATE.getDefaultInstance(), Items.GOLD_INGOT.getDefaultInstance());
            h.assertTrue(trimmed.has(DataComponents.TRIM), "Bound armor trim failed to apply");
            h.assertTrue(craft(h, "transcendium_ingots_from_pigmee", transcendent).getCount() == 9, "Pigmee substitution did not yield the same metal");
            h.succeed();
        }

        private static void checkForgeTemplate(GameTestHelper h, EmberSmithingMenu forge, ItemStack pigmee, ItemStack template,
                ItemStack material, ItemStack result, ItemStack... inputs) {
            PigmeeStackData.setTemplate(pigmee, template);
            h.assertTrue(forge.getSlot(0).mayPlace(pigmee), "Ember forge rejected Pigmee bound to " + template);
            forge.getSlot(0).set(pigmee);
            h.assertTrue(forge.getInputSize() == inputs.length, "Incorrect input count for " + template);
            h.assertTrue(forge.getSlot(1).mayPlace(material), "Ember forge rejected material for " + template);
            forge.getSlot(1).set(material);

            ItemStack shears = Items.SHEARS.getDefaultInstance();
            for (int slot = 2; slot < 10; slot++) {
                int input = slot - 2;
                boolean active = input < inputs.length;
                ItemStack stack = active ? inputs[input] : shears;
                h.assertTrue(forge.getSlot(slot).mayPlace(stack) == active, "Incorrect availability of slot " + slot + " for " + template);
                if (active) forge.getSlot(slot).set(stack);
            }

            h.assertTrue(forge.getSlot(10).getItem().is(result.getItem()), "Incorrect forge result for " + template);
        }

        private static void fireRailgun(GameTestHelper h) {
            var level = h.getLevel();
            var player = new ServerPlayer(level.getServer(), level,
                    new GameProfile(UUID.randomUUID(), "RailgunTest"), ClientInformation.createDefault());
            player.setPos(h.absoluteVec(new Vec3(2, 2, 2)));
            var pigmee = PigmeeStackData.feed(AnvilPigmees.item(Variant.TRANSCENDENT).getDefaultInstance());
            PigmeeStackData.toggleMode(pigmee);
            player.setItemInHand(InteractionHand.MAIN_HAND, pigmee);
            pigmee.getItem().releaseUsing(pigmee, level, player, pigmee.getUseDuration(player) - 20);
            var bounds = new AABB(player.blockPosition()).inflate(5);
            var shots = level.getEntitiesOfClass(RailgunAnvilEntity.class, bounds);
            h.assertTrue(shots.size() == 1, "Manual charged throw did not spawn an anvil projectile");
            ItemStack expected = PigmeeStackData.feed(AnvilPigmees.item(Variant.TRANSCENDENT).getDefaultInstance());
            PigmeeStackData.toggleMode(expected);
            h.assertTrue(pigmee.isEmpty() && ItemStack.matches(shots.getFirst().getReturnedItem(), expected),
                    "Thrown pigmee lost its stack data");
            shots.getFirst().discard();

            ItemStack railgun = anvilItem("anvil_railgun");
            player.setItemInHand(InteractionHand.MAIN_HAND, railgun);
            player.setItemInHand(InteractionHand.OFF_HAND, expected.copy());
            h.assertTrue(railgun.getItem().use(level, player, InteractionHand.MAIN_HAND).getResult().consumesAction(),
                    "Anvil railgun rejected Pigmee ammunition");
            railgun.getItem().releaseUsing(railgun, level, player, railgun.getUseDuration(player) - 80);
            if (level.getEntitiesOfClass(RailgunAnvilEntity.class, bounds).isEmpty() && player.getOffhandItem().isEmpty()) {
                // AnvilCraft 1.6.0 loads a magazine on the first release.
                railgun.getItem().use(level, player, InteractionHand.MAIN_HAND);
                railgun.getItem().releaseUsing(railgun, level, player, railgun.getUseDuration(player) - 80);
            }
            shots = level.getEntitiesOfClass(RailgunAnvilEntity.class, bounds);
            h.assertTrue(shots.size() == 1 && shots.getFirst().getBlockState().getValue(AnvilPigmeeBlock.EMBER_MODE)
                    && ItemStack.matches(shots.getFirst().getReturnedItem(), expected)
                    && player.getOffhandItem().isEmpty(), "Railgun shot lost Pigmee mode or feeding");
            shots.getFirst().discard();
        }
    }
}

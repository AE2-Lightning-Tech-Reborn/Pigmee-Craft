package com.moakiee.pigmeecraft.blockentity;

import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.ae2lt.blockentity.CrystalCatalyzerBlockEntity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.moakiee.ae2lt.machine.crystalcatalyzer.CrystalCatalyzerInventory;
import com.moakiee.ae2lt.machine.crystalcatalyzer.recipe.CrystalCatalyzerLockedRecipe;
import com.moakiee.ae2lt.machine.crystalcatalyzer.recipe.CrystalCatalyzerRecipe;
import com.moakiee.ae2lt.machine.crystalcatalyzer.recipe.CrystalCatalyzerRecipeService;
import com.moakiee.ae2lt.machine.crystalcatalyzer.recipe.CrystalHarvestOutput;
import com.moakiee.ae2lt.me.key.LightningKey;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Isolated reload suite; its temporary datapack never enters the published mod. */
public final class CrystalHarvestReloadGameTests {
    private static final String RECIPE = "budding_amethyst";
    private static final String PACK = "ae2lt-harvest-test";
    private static final Identifier MODIFIER = Identifier.parse("pigmeecraft:harvest_test");
    private static final BlockPos POS = new BlockPos(2, 2, 2);

    public static void actualHarvestReloadAndClientSync(GameTestHelper h) throws Exception {
        var server = h.getLevel().getServer();
        var originalPacks = List.copyOf(server.getPackRepository().getSelectedIds());
        h.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) {}
            @Override public void testAddedForRerun(GameTestInfo info, GameTestInfo copy, GameTestRunner runner) {}
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) {
                server.reloadResources(originalPacks).join();
            }
        });
        var original = recipe(h);
        var originalOutput = (CrystalHarvestOutput) original.outputSpec();
        check(original.getOutputTemplate().is(Items.AMETHYST_SHARD), "startup harvest was not resolved");
        var stale = new CrystalCatalyzerLockedRecipe(Identifier.parse("ae2lt:crystal_catalyzer/" + RECIPE),
                original.getOutputTemplate(), 0, 1, 0, LightningKey.Tier.HIGH_VOLTAGE);

        var pack = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve(PACK);
        int format = net.minecraft.SharedConstants.getCurrentVersion()
                .packVersion(net.minecraft.server.packs.PackType.SERVER_DATA).major();
        write(pack, "pack.mcmeta", """
                {"pack":{"min_format":%1$d,"max_format":%1$d,"description":"Isolated mother rock harvest test"}}
                """.formatted(format));
        writeLoot(pack, "minecraft:quartz");
        writeModifiers(pack, false);
        server.getPackRepository().reload();
        var selected = new ArrayList<>(originalPacks);
        selected.add("file/" + PACK);
        server.reloadResources(selected).join();
        verify(h, Items.QUARTZ);
        originalOutput.resolveHarvest(h.getLevel());
        check(originalOutput.resolve().is(Items.QUARTZ), "harvest cache survived a loot reload");

        h.setBlock(POS, Ae2Blocks.PIGMEE_CRYSTAL_CATALYZER.get());
        CrystalCatalyzerBlockEntity host = h.getBlockEntity(POS, CrystalCatalyzerBlockEntity.class);
        var tag = host.saveWithoutMetadata(h.getLevel().registryAccess());
        tag.put("LockedRecipe", stale.toTag(h.getLevel().registryAccess()));
        host.loadWithComponents(com.moakiee.pigmeecraft.util.PigmeeValueIo.input(tag, h.getLevel().registryAccess()));
        host.getInventory().setItemDirect(CrystalCatalyzerInventory.SLOT_CATALYST,
                new ItemStack(Items.BUDDING_AMETHYST, 64));
        host.getTank().setFluid(recipe(h).fluidInput());
        host.getLogic().tickStandalone();
        check(!host.hasLockedRecipe(), "old harvest survived the reload");

        h.runAfterDelay(130, () -> {
            var output = host.getInventory().getStackInSlot(CrystalCatalyzerInventory.SLOT_OUTPUT);
            check(output.is(Items.QUARTZ) && output.getCount() == 16,
                    "Pigmee did not produce sixteen ordinary crystals after reload: " + output);
            check(host.getFluid().isEmpty()
                            && host.getInventory().getStackInSlot(CrystalCatalyzerInventory.SLOT_CATALYST).getCount() == 64,
                    "harvest reload changed water use or consumed mother rocks");
            try {
                writeModifiers(pack, true);
                server.reloadResources(selected).join();
                verify(h, Items.PRISMARINE_CRYSTALS);

                writeModifiers(pack, false);
                writeLoot(pack);
                server.reloadResources(selected).join();
                verifyDisabled(h, host);

                writeLoot(pack, "minecraft:quartz", "minecraft:amethyst_shard");
                server.reloadResources(selected).join();
                verifyDisabled(h, host);

                server.reloadResources(originalPacks).join();
                verify(h, Items.AMETHYST_SHARD);
                h.succeed();
            } catch (Exception e) {
                throw new RuntimeException("harvest reload fixture failed", e);
            }
        });
    }

    private static CrystalCatalyzerRecipe recipe(GameTestHelper h) {
        return CrystalCatalyzerRecipeService.findRecipeById(h.getLevel(),
                Identifier.parse("ae2lt:crystal_catalyzer/" + RECIPE)).orElseThrow().recipe().value();
    }

    private static void verify(GameTestHelper h, Item expected) {
        var current = recipe(h);
        check(current.getOutputTemplate().is(expected) && current.getOutputTemplate().getCount() == 16,
                "server output did not follow current harvest: " + current.getOutputTemplate());
        var drops = Block.getDrops(Blocks.AMETHYST_CLUSTER.defaultBlockState(), h.getLevel(),
                BlockPos.ZERO, null, null, new ItemStack(Items.DIAMOND_PICKAXE));
        check(drops.stream().anyMatch(stack -> stack.is(expected)), "fixture did not change actual harvest");
        verifyWire(h, current);
    }

    private static void verifyDisabled(GameTestHelper h, CrystalCatalyzerBlockEntity host) {
        var current = recipe(h);
        check(current.getOutputTemplate().isEmpty(), "ambiguous or empty harvest was substituted");
        host.getTank().setFluid(current.fluidInput());
        check(host.findProcessableRecipe().isEmpty(), "disabled harvest was selected by the machine");
        verifyWire(h, current);
    }

    private static void verifyWire(GameTestHelper h, CrystalCatalyzerRecipe recipe) {
        var serializer = CrystalCatalyzerRecipe.Serializer.INSTANCE;
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        try {
            serializer.streamCodec().encode(buffer, recipe);
            var client = serializer.streamCodec().decode(buffer);
            check(ItemStack.matches(client.getOutputTemplate(), recipe.getOutputTemplate()),
                    "client recipe differs from actual harvest after reload");
        } finally { buffer.release(); }
    }

    private static void writeLoot(Path pack, String... products) throws Exception {
        var pools = new ArrayList<String>();
        for (var product : products) {
            pools.add("{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"" + product + "\"}]}");
        }
        write(pack, "data/minecraft/loot_table/blocks/amethyst_cluster.json",
                "{\"type\":\"minecraft:block\",\"pools\":[" + String.join(",", pools) + "]}");
    }

    private static void writeModifiers(Path pack, boolean enabled) throws Exception {
        if (!enabled) {
            java.nio.file.Files.deleteIfExists(pack.resolve("data/pigmeecraft/loot_modifiers/harvest_test.json"));
            return;
        }
        write(pack, "data/pigmeecraft/loot_modifiers/harvest_test.json", """
                {"type":"pigmeecraft:harvest_test","condition":
                  {"type":"neoforge:loot_table_id","loot_table_id":"minecraft:blocks/amethyst_cluster"}}
                """);
    }

    private static void write(Path root, String path, String content) throws Exception {
        var file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new net.minecraft.gametest.framework.GameTestAssertException(net.minecraft.network.chat.Component.literal(message), 0);
    }

    @EventBusSubscriber(modid = "pigmeecraft")
    public static final class TestLootModifier extends LootModifier {
        private static final MapCodec<TestLootModifier> CODEC = RecordCodecBuilder.mapCodec(
                instance -> codecStart(instance).apply(instance, TestLootModifier::new));

        public TestLootModifier(Optional<Holder<LootItemCondition>> condition, int priority) {
            super(condition, priority);
        }

        @SubscribeEvent
        public static void register(RegisterEvent event) {
            event.register(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MODIFIER, () -> CODEC);
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
            return new ObjectArrayList<>(List.of(new ItemStack(Items.PRISMARINE_CRYSTALS, 4)));
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() {
            return CODEC;
        }
    }
}

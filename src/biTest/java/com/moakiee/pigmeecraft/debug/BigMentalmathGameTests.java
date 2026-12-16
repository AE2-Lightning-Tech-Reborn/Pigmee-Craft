package com.moakiee.pigmeecraft.debug;

import appeng.capabilities.Capabilities;
import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.GridHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import com.moakiee.ae2lt.block.TianshuSupercomputerControllerBlock;
import com.moakiee.ae2lt.blockentity.TianshuSupercomputerControllerBlockEntity;
import com.moakiee.ae2lt.blockentity.TianshuSupercomputerPortBlockEntity;
import com.moakiee.ae2lt.crafting.big.BigCraftingMenus;
import com.moakiee.ae2lt.crafting.big.BigCraftingPlan;
import com.moakiee.ae2lt.crafting.big.TianshuExactCraftingBackend;
import com.moakiee.ae2lt.item.ClosedLoopPatternItem;
import com.moakiee.ae2lt.logic.tianshu.CpuInternalCoreCalculator;
import com.moakiee.ae2lt.logic.tianshu.CpuMainCoreTier;
import com.moakiee.ae2lt.logic.tianshu.TianshuMultiblockScanner;
import com.moakiee.ae2lt.logic.tianshu.TianshuMultiblockTemplate;
import com.moakiee.ae2lt.logic.tianshu.loop.ClosedLoopMemberPattern;
import com.moakiee.ae2lt.logic.tianshu.loop.ClosedLoopPatternPayload;
import com.moakiee.ae2lt.logic.tianshu.maintenance.InventoryMaintenanceRepository;
import com.moakiee.ae2lt.logic.tianshu.maintenance.InventoryMaintenanceRule;
import com.moakiee.ae2lt.logic.tianshu.maintenance.InventoryMaintenanceStatus;
import com.moakiee.ae2lt.logic.tianshu.terminal.TianshuEncodingMode;
import com.moakiee.ae2lt.logic.tianshu.terminal.TianshuTerminalHost;
import com.moakiee.ae2lt.logic.tianshu.terminal.TianshuTerminalTarget;
import com.moakiee.ae2lt.menu.TianshuPatternEncodingTermMenu;
import com.moakiee.ae2lt.network.tianshu.SaveMaintenanceRulePacket;
import com.moakiee.ae2lt.overload.runtime.pattern.SourcePatternSnapshot;
import com.moakiee.ae2lt.registry.ModBlocks;
import com.moakiee.ae2lt.registry.ModItems;
import com.moakiee.pigmeecraft.blockentity.BigPigmeeMentalmathUnitBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeBankBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeePatternProviderBlockEntity;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.logic.bank.PigmeeBankLedger;
import com.moakiee.pigmeecraft.menu.BigMentalmathMenu;
import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.thunderbolt.core.storage.big.BigStorageOps;
import com.mojang.authlib.GameProfile;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class BigMentalmathGameTests {
    private static final BlockPos POS = new BlockPos(1, 2, 2);

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void ordinaryUnitHasNoMultidimensionalCraftingUpgrade(GameTestHelper h) {
        var ordinary = new ItemStack(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get());
        var hyperdimensional = craftingInput(h,
                List.of(new ItemStack(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get()), ordinary));
        h.assertTrue(h.getLevel().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, hyperdimensional, h.getLevel()).isEmpty(),
                "hyperdimensional Pigmee cannot upgrade an ordinary unit");

        var creative = craftingInput(h,
                List.of(new ItemStack(PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get()), ordinary));
        var recipe = h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, creative, h.getLevel())
                .orElseThrow();
        h.assertTrue(ItemStack.matches(recipe.assemble(creative, h.getLevel().registryAccess()),
                new ItemStack(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get(), 64)), "creative Pigmee duplicates ordinary units");
        var remainder = recipe.getRemainingItems(creative);
        h.assertTrue(remainder.get(0).is(PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get())
                && remainder.get(1).isEmpty(), "creative Pigmee is retained");
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void bankLongThresholdAndRemainder(GameTestHelper h) {
        h.setBlock(POS, PigmeeBlocks.PIGMEE_BANK.get());
        PigmeeBankBlockEntity bank = (PigmeeBankBlockEntity) h.getBlockEntity(POS);
        var input = bank.getCapability(Capabilities.STORAGE, Direction.UP).orElse(null);
        var ordinary = AEItemKey.of(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get().asItem());
        var source = IActionSource.empty();
        h.assertTrue(input != null && input.insert(ordinary, Long.MAX_VALUE, Actionable.SIMULATE, source) == Long.MAX_VALUE
                && !bank.hasContents(), "full long simulation must be side effect free");
        h.assertTrue(input.insert(AEItemKey.of(Items.STONE), 2, Actionable.MODULATE, source) == 0, "ordinary items stay manual");
        h.assertTrue(input.insert(ordinary, Long.MAX_VALUE - 1, Actionable.MODULATE, source) == Long.MAX_VALUE - 1
                && bank.outputStack().is(ordinary.getItem()), "no early conversion");
        h.assertTrue(bank.deposit(ordinary.toStack(7)) && bank.principalUnits().equals(PigmeeBankLedger.UNIT.multiply(BigInteger.valueOf(6))),
                "exchange unspent principal, not the after-fee balance");
        h.assertTrue(input.insert(ordinary, Long.MAX_VALUE, Actionable.MODULATE, source) == Long.MAX_VALUE, "second full batch");
        var registries = h.getLevel().registryAccess();
        bank.load(bank.saveWithoutMetadata());
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BiBank"));
        player.setPos(bank.getBlockPos().getCenter());
        var menu = new PigmeeBankMenu(1, player.getInventory(), bank);
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
        h.assertTrue(ItemStack.matches(bank.outputStack(), new ItemStack(Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get(), 2)),
                "full inventory cannot debit a reward");
        player.getInventory().setItem(2, ItemStack.EMPTY);
        menu.clicked(0, 2, ClickType.SWAP, player);
        h.assertTrue(ItemStack.matches(player.getInventory().getItem(2), new ItemStack(Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get(), 2)),
                "number key collects exactly both BI units");
        h.assertTrue(ItemStack.matches(bank.extract(64), ordinary.toStack(3)) && bank.extract(64).isEmpty(),
                "the six remaining units use normal bank rules exactly once");
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void storageBusCanDepositOneFullLong(GameTestHelper h) {
        h.setBlock(POS, PigmeeBlocks.PIGMEE_BANK.get());
        h.setBlock(POS.east(2), AEBlocks.CREATIVE_ENERGY_CELL.block());
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BiBus"));
        var cable = h.absolutePos(POS.east());
        PartHelper.setPart(h.getLevel(), cable, null, player, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
        var bus = PartHelper.setPart(h.getLevel(), cable, Direction.WEST, player, AEParts.STORAGE_BUS.asItem());
        h.runAfterDelay(40, () -> {
            PigmeeBankBlockEntity bank = (PigmeeBankBlockEntity) h.getBlockEntity(POS);
            var storage = bus.getGridNode().getGrid().getStorageService().getInventory();
            var ordinary = AEItemKey.of(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get().asItem());
            var source = IActionSource.empty();
            h.assertTrue(storage.insert(ordinary, Long.MAX_VALUE, Actionable.MODULATE, source) == Long.MAX_VALUE,
                    "one ME storage bus transaction accepts a full long");
            h.assertTrue(storage.extract(ordinary, 1, Actionable.SIMULATE, source) == 0
                    && ItemStack.matches(bank.extract(64), new ItemStack(Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get())),
                    "no ME-visible stock and exactly one BI reward");
            h.succeed();
        });
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void bankPureUpgradeSurvivesBreak(GameTestHelper h) {
        h.setBlock(POS, PigmeeBlocks.PIGMEE_BANK.get());
        PigmeeBankBlockEntity bank = (PigmeeBankBlockEntity) h.getBlockEntity(POS);
        h.assertTrue(bank.insertMentalmath(Long.MAX_VALUE, false) == Long.MAX_VALUE, "full long deposit");
        var pos = bank.getBlockPos();
        h.getLevel().destroyBlock(pos, true);
        var drop = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1)).get(0).getItem();
        var tankInput = craftingInput(h, List.of(drop, new ItemStack(Items.CAULDRON)));
        h.assertTrue(h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, tankInput, h.getLevel()).isEmpty(),
                "tank recipe cannot consume a pending upgrade");
        place(h, pos, drop);
        PigmeeBankBlockEntity restored = (PigmeeBankBlockEntity) h.getBlockEntity(POS);
        h.assertTrue(ItemStack.matches(restored.extract(64), new ItemStack(Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get()))
                && !restored.hasContents(), "bank containing only the BI reward pays once after placement");
        h.succeed();
    }

    private static CraftingContainer craftingInput(GameTestHelper h, List<ItemStack> stacks) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BiRecipe"));
        var input = new TransientCraftingContainer(player.inventoryMenu, 2, 1);
        for (int i = 0; i < stacks.size(); i++) input.setItem(i, stacks.get(i));
        return input;
    }

    private static void place(GameTestHelper h, BlockPos pos, ItemStack stack) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BiPlace"));
        h.getLevel().setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
        var hit = new BlockHitResult(pos.below().getCenter(), Direction.UP, pos.below(), false);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=300)
    public static void standaloneExactOrderUsesRealProviderAndRefunds(GameTestHelper h) {
        exactOrder(h, false);
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=300)
    public static void replantingBrokenUnitReturnsOfflineEscrowOnlyOnce(GameTestHelper h) {
        exactOrder(h, true);
    }

    private static DriveBlockEntity buildNetwork(GameTestHelper h, boolean processing) {
        h.setBlock(new BlockPos(0,2,2), AEBlocks.CREATIVE_ENERGY_CELL.block());
        h.setBlock(POS, Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get());
        var providerPos = new BlockPos(2,2,2);
        h.setBlock(providerPos, Ae2Blocks.PIGMEE_PATTERN_PROVIDER.get());
        h.setBlock(new BlockPos(3,2,2), processing ? Blocks.CHEST : Ae2Blocks.PIGMEE_MOLECULAR_ASSEMBLER.get());
        h.setBlock(new BlockPos(2,2,1), AEBlocks.DRIVE.block());
        DriveBlockEntity drive = (DriveBlockEntity) h.getBlockEntity(new BlockPos(2,2,1));
        drive.getInternalInventory().setItemDirect(0, new ItemStack(ModItems.INFINITE_STORAGE_CELL.get()));
        if (processing) return drive;
        PigmeePatternProviderBlockEntity provider = (PigmeePatternProviderBlockEntity) h.getBlockEntity(providerPos);
        var raw = h.getLevel().getRecipeManager().byKey(new ResourceLocation("minecraft", "oak_planks")).orElseThrow();
        var inputs = new ItemStack[9];
        Arrays.fill(inputs, ItemStack.EMPTY);
        inputs[0] = new ItemStack(Items.OAK_LOG);
        provider.getPatternInventory().setItemDirect(0, PatternDetailsHelper.encodeCraftingPattern(
                (CraftingRecipe) raw, inputs, new ItemStack(Items.OAK_PLANKS, 4), false, false));
        return drive;
    }

    static ClosedLoopPatternPayload loop(net.minecraft.world.level.Level level, net.minecraft.world.item.Item item) {
        var seed = AEItemKey.of(Items.DIAMOND);
        var raw = AEItemKey.of(Items.REDSTONE);
        var output = AEItemKey.of(item);
        var member = PatternDetailsHelper.encodeProcessingPattern(
                new GenericStack[] {new GenericStack(seed, 1), new GenericStack(raw, 1)},
                new GenericStack[] {new GenericStack(seed, 1), new GenericStack(output, 1)});
        return new ClosedLoopPatternPayload(List.of(new ClosedLoopMemberPattern(
                SourcePatternSnapshot.fromItemStack(member, level.registryAccess()), 1)),
                List.of(new GenericStack(seed, 1)), List.of(new GenericStack(raw, 1)),
                List.of(new GenericStack(output, 1)), 1, 1, true);
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=200)
    public static void existingTerminalBindingSurvivesMixedGrid(GameTestHelper h) {
        var level = h.getLevel();
        h.setBlock(POS, Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get());
        h.setBlock(POS.west(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "BiMixed"));
        var cable = h.absolutePos(POS.east());
        PartHelper.setPart(level, cable, null, player, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
        var terminal = PartHelper.setPart(level, cable, Direction.SOUTH, player, ModItems.TIANSHU_PATTERN_ENCODING_TERMINAL.get());
        BigPigmeeMentalmathUnitBlockEntity cpu = (BigPigmeeMentalmathUnitBlockEntity) h.getBlockEntity(POS);

        // Keep the multiblock clear of adjacent tests and link its port with an explicit AE connection.
        var pos = h.absolutePos(POS.above(12));
        var side = Direction.NORTH;
        int cooling = 0;
        int n = TianshuMultiblockTemplate.SIZE;
        for (var local : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(n - 1, n - 1, n - 1))) {
            var state = switch (TianshuMultiblockTemplate.roleAt(local)) {
                case CASING -> ModBlocks.TIANSHU_SUPERCOMPUTER_CASING.get().defaultBlockState();
                case GLASS -> ModBlocks.TIANSHU_SUPERCOMPUTER_GLASS.get().defaultBlockState();
                case CONTROLLER -> ModBlocks.TIANSHU_SUPERCOMPUTER_CONTROLLER.get().defaultBlockState()
                        .setValue(TianshuSupercomputerControllerBlock.FACING, side);
                case PORT_CANDIDATE -> local.equals(TianshuMultiblockTemplate.LOWER_PORT)
                        ? ModBlocks.TIANSHU_SUPERCOMPUTER_PORT.get().defaultBlockState()
                        : ModBlocks.PHASE_CHANGE_COOLING_UNIT.get().defaultBlockState();
                case CORE_RESERVED -> local.equals(new BlockPos(3, 3, 3))
                        ? ModBlocks.MULTIDIMENSIONAL_SUPERCOMPUTING_UNIT.get().defaultBlockState()
                        : ModBlocks.TIANSHU_BLANK_UNIT.get().defaultBlockState();
                case COOLING -> switch (cooling++) {
                    case 0 -> ModBlocks.CLOSED_LOOP_PATTERN_STORAGE.get().defaultBlockState();
                    case 1 -> ModBlocks.CLOSED_LOOP_SEED_STORAGE.get().defaultBlockState();
                    default -> ModBlocks.PHASE_CHANGE_COOLING_UNIT.get().defaultBlockState();
                };
                case IGNORED -> Blocks.AIR.defaultBlockState();
            };
            level.setBlockAndUpdate(TianshuMultiblockScanner.worldPos(pos, local, side), state);
        }
        var controller = (TianshuSupercomputerControllerBlockEntity) level.getBlockEntity(pos);
        controller.initializeIdentityFromItem(ItemStack.EMPTY);
        controller.scanNow();
        h.assertTrue(controller.isFormed(), "multidimensional controller forms " + controller.issueText());
        var port = (TianshuSupercomputerPortBlockEntity) level.getBlockEntity(
                TianshuMultiblockScanner.worldPos(pos, TianshuMultiblockTemplate.LOWER_PORT, side));
        h.runAfterDelay(40, () -> {
            var original = terminal.selectTianshuTarget();
            h.assertTrue(original != null && original.matches(cpu), "initial BI binding");
            GridHelper.createConnection(port.getMainNode().getNode(), cpu.getMainNode().getNode());
            h.runAfterDelay(40, () -> {
                h.assertTrue(terminal.getAvailableTianshu().equals(List.of(port, cpu)), "multiblock first, one endpoint each");
                h.assertTrue(terminal.resolveTianshuTarget(original) == cpu && terminal.selectTianshuTarget().matches(port),
                        "open menu retains BI, new menu prefers existing multiblock");
                h.setBlock(POS, Blocks.AIR);
                h.assertTrue(terminal.resolveTianshuTarget(original) == null, "no silent retarget");
                h.succeed();
            });
        });
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void pagedWithdrawalChecksSpaceAndIdentity(GameTestHelper h) {
        h.setBlock(POS, Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get());
        BigPigmeeMentalmathUnitBlockEntity cpu = (BigPigmeeMentalmathUnitBlockEntity) h.getBlockEntity(POS);
        var repo = cpu.getClosedLoopPatternRepository();
        for (int i = 0; i < BigMentalmathMenu.PAGE_SIZE; i++) repo.add(loop(h.getLevel(), Items.PAPER));
        var last = loop(h.getLevel(), Items.GOLD_INGOT);
        repo.add(last);
        cpu.closedLoopPatternsChanged();
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BiWithdraw"));
        var other = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BiOther"));
        player.setPos(cpu.getBlockPos().getCenter());
        other.setPos(cpu.getBlockPos().getCenter());
        var menu = new BigMentalmathMenu(1, player.getInventory(), cpu);
        var stale = new BigMentalmathMenu(2, other.getInventory(), cpu);
        menu.clickMenuButton(player, 1);
        stale.clickMenuButton(other, 1);
        var expected = ((ClosedLoopPatternItem) ModItems.CLOSED_LOOP_PATTERN.get()).createStack(last, h.getLevel().registryAccess());
        h.assertTrue(menu.page() == 1 && ItemStack.matches(menu.getSlot(0).getItem(), expected), "second page");
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        menu.clicked(0, 0, ClickType.PICKUP, player);
        h.assertTrue(repo.size() == 37, "full inventory must not remove a pattern");
        player.getInventory().setItem(0, ItemStack.EMPTY);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        h.assertTrue(repo.size() == 36 && menu.page() == 0 && ItemStack.matches(player.getInventory().getItem(0), expected),
                "exact pattern returned and empty page removed");
        repo.add(loop(h.getLevel(), Items.GOLD_INGOT));
        stale.clicked(0, 0, ClickType.QUICK_MOVE, other);
        h.assertTrue(repo.size() == 37 && other.getInventory().isEmpty(), "stale click must not take a replacement");
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=500)
    public static void maintenanceAutoCraftsAndStopsAtUpperThreshold(GameTestHelper h) {
        buildNetwork(h, false);
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BiMaintain"));
        var cable = h.absolutePos(POS.south());
        player.setPos(cable.getCenter());
        PartHelper.setPart(h.getLevel(), cable, null, player, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
        var terminal = PartHelper.setPart(h.getLevel(), cable, Direction.SOUTH, player, ModItems.TIANSHU_PATTERN_ENCODING_TERMINAL.get());
        h.runAfterDelay(40, () -> {
            BigPigmeeMentalmathUnitBlockEntity cpu = (BigPigmeeMentalmathUnitBlockEntity) h.getBlockEntity(POS);
            var grid = cpu.getGrid();
            var endpoints = TianshuTerminalHost.availableTianshu(grid);
            h.assertTrue(endpoints.equals(List.of(cpu)), "only BI is available to the terminal");
            var maintenance = endpoints.get(0).getInventoryMaintenance();
            var storage = grid.getStorageService().getInventory();
            var source = cpu.getActionSource();
            var log = AEItemKey.of(Items.OAK_LOG);
            var planks = AEItemKey.of(Items.OAK_PLANKS);
            h.assertTrue(storage.insert(log, 10, Actionable.MODULATE, source) == 10, "logs in ME");
            var menu = new TianshuPatternEncodingTermMenu(17, player.getInventory(), terminal);
            player.containerMenu = menu;
            menu.broadcastChanges();
            h.assertTrue(menu.isMaintenanceAvailable(), "maintenance enabled on pattern terminal");
            menu.saveMaintenanceRule(new SaveMaintenanceRulePacket(menu.containerId, menu.getTianshuSelectionRevision(),
                    planks, null, false, 4, 8, 4, true, List.of()));
            var id = maintenance.repository().get(planks).id();
            menu.removed(player);
            int[] rounds = {0};
            h.succeedWhen(() -> {
                long stock = storage.extract(planks, 99, Actionable.SIMULATE, source);
                h.assertTrue(stock == 8 && maintenance.status(id) == InventoryMaintenanceStatus.SATISFIED,
                        "expected two 4-plank jobs, stock=" + stock + " status=" + maintenance.status(id));
                if (rounds[0]++ == 0) {
                    storage.extract(planks, 8, Actionable.MODULATE, source);
                    h.fail("waiting for background poll");
                }
                h.assertTrue(storage.extract(log, 99, Actionable.SIMULATE, source) == 6, "four logs consumed");
            });
        });
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=500)
    public static void terminalLoopUsesPrivateSeedsAndSurvivesDismantle(GameTestHelper h) {
        buildNetwork(h, true);
        h.setBlock(POS.north(), Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get());
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BiLoop"));
        var cable = h.absolutePos(POS.south());
        player.setPos(cable.getCenter());
        PartHelper.setPart(h.getLevel(), cable, null, player, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
        var terminal = PartHelper.setPart(h.getLevel(), cable, Direction.SOUTH, player, ModItems.TIANSHU_PATTERN_ENCODING_TERMINAL.get());
        var seed = AEItemKey.of(Items.DIAMOND);
        var raw = AEItemKey.of(Items.REDSTONE);
        var output = AEItemKey.of(Items.PAPER);
        var payload = loop(h.getLevel(), Items.PAPER);
        var member = payload.memberPatterns().get(0).pattern().toItemStack(h.getLevel().registryAccess());
        PigmeePatternProviderBlockEntity provider = (PigmeePatternProviderBlockEntity) h.getBlockEntity(new BlockPos(2,2,2));
        provider.getPatternInventory().setItemDirect(0, member);
        ChestBlockEntity machine = (ChestBlockEntity) h.getBlockEntity(new BlockPos(3,2,2));
        h.runAfterDelay(40, () -> {
            BigPigmeeMentalmathUnitBlockEntity cpu = (BigPigmeeMentalmathUnitBlockEntity) h.getBlockEntity(POS);
            var grid = cpu.getGrid();
            var endpoints = TianshuTerminalHost.availableTianshu(grid);
            h.assertTrue(endpoints.equals(List.of(cpu)), "the ordinary 256 B unit is not a Tianshu endpoint");
            var endpoint = endpoints.get(0);
            var target = TianshuTerminalTarget.from(endpoint);
            var storage = grid.getStorageService().getInventory();
            var source = cpu.getActionSource();
            h.assertTrue(endpoint == cpu && target.matches(cpu)
                    && endpoint.getClosedLoopPatternRepository().capacity() == 576
                    && endpoint.getFunctionProfile().maintenanceRuleCapacity() == 2048, "BI capabilities");
            var menu = new TianshuPatternEncodingTermMenu(18, player.getInventory(), terminal);
            player.containerMenu = menu;
            var encoded = ((ClosedLoopPatternItem) ModItems.CLOSED_LOOP_PATTERN.get()).createStack(payload, h.getLevel().registryAccess());
            var slot = terminal.getLogic().getEncodedPatternInv();
            slot.setItemDirect(0, encoded.copy());
            menu.broadcastChanges();
            h.assertTrue(menu.isMaintenanceAvailable() && menu.seedRefillAvailable, "BI enables both terminal functions");
            menu.uploadEncodedPattern();
            h.assertTrue(menu.canUndoUpload && slot.isEmpty() && endpoint.getClosedLoopPatternRepository().size() == 1,
                    "terminal uploads the loop");
            menu.undoLastUpload();
            h.assertTrue(ItemStack.matches(slot.getStackInSlot(0), encoded) && endpoint.getClosedLoopPatternRepository().size() == 0,
                    "terminal undoes upload to the same CPU");
            menu.uploadEncodedPattern();
            terminal.setTianshuEncodingMode(TianshuEncodingMode.CLOSED_LOOP);
            menu.broadcastChanges();
            storage.insert(seed, 1, Actionable.MODULATE, source);
            storage.insert(raw, 2, Actionable.MODULATE, source);
            menu.refillClosedLoopSeeds();
            menu.removed(player);
            h.assertTrue(endpoint.reusableSeedSnapshot().get(seed) == 1
                    && storage.extract(seed, 1, Actionable.SIMULATE, source) == 0, "private seed pool filled");
            var maintenance = endpoint.getInventoryMaintenance();
            var id = UUID.randomUUID();
            var rule = new InventoryMaintenanceRule(id, output, 1, 2, 2, true, false, null);
            h.assertTrue(maintenance.putRule(rule) == InventoryMaintenanceRepository.PutResult.ADDED, "rule for loop output");
            int[] completed = {0};
            h.succeedWhen(() -> {
                if (completed[0] < 2) {
                    h.assertTrue(grid.getCraftingService().getCraftingFor(output).stream()
                            .anyMatch(pattern -> pattern.getDefinition().getItem() instanceof ClosedLoopPatternItem),
                            "loop published while provider is present");
                    h.assertTrue(machine.countItem(Items.DIAMOND) == 1 && machine.countItem(Items.REDSTONE) == 1,
                            "waiting for dispatch " + completed[0] + ", status=" + maintenance.status(id));
                    h.assertTrue(cpu.reusableSeedSnapshot().isEmpty(), "seed lent to the executing job");
                    machine.clearContent();
                    // Stand in for the processing machine only. Return through the real provider.
                    provider.getReturnInventory().setStack(0, new GenericStack(seed, 1));
                    provider.getReturnInventory().setStack(1, new GenericStack(output, 1));
                    completed[0]++;
                    h.fail("waiting for the provider return");
                }
                if (completed[0] == 2) {
                    h.assertTrue(storage.extract(output, 99, Actionable.SIMULATE, source) == 2
                            && cpu.reusableSeedSnapshot().get(seed) == 1
                            && maintenance.status(id) == InventoryMaintenanceStatus.SATISFIED,
                            "two cycles should return one shared seed, status=" + maintenance.status(id));
                    provider.getPatternInventory().setItemDirect(0, ItemStack.EMPTY);
                    completed[0]++;
                }
                h.assertTrue(grid.getCraftingService().getCraftingFor(output).isEmpty(), "missing member withdraws loop");
                var pos = cpu.getBlockPos();
                h.getLevel().destroyBlock(pos, true);
                var drop = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1)).get(0).getItem();
                place(h, pos, drop);
                BigPigmeeMentalmathUnitBlockEntity replacement = (BigPigmeeMentalmathUnitBlockEntity) h.getBlockEntity(POS);
                if (!target.matches(replacement) || replacement.reusableSeedSnapshot().get(seed) != 1
                        || replacement.getClosedLoopPatternRepository().size() != 1
                        || replacement.getInventoryMaintenance().repository().getById(id) == null)
                    throw new AssertionError("dismantle lost identity, loop, seed or rule");
            });
        });
    }

    private static void exactOrder(GameTestHelper h, boolean dismantle) {
        var drive = buildNetwork(h, false);
        PigmeePatternProviderBlockEntity provider = (PigmeePatternProviderBlockEntity) h.getBlockEntity(new BlockPos(2,2,2));
        h.runAfterDelay(40, () -> {
            BigPigmeeMentalmathUnitBlockEntity cpu = (BigPigmeeMentalmathUnitBlockEntity) h.getBlockEntity(POS);
            var pool = cpu.getTimeWheelCraftingCpuPool();
            var profile = CpuInternalCoreCalculator.calculate(CpuMainCoreTier.MULTIDIMENSIONAL, 0, 0);
            h.assertTrue(pool.getTotalStorage() == profile.storageBytes() && pool.getCoProcessors() == profile.coProcessors()
                    && pool.getMaxCopiesPerTick() == profile.maxCopiesPerTick() && pool.hasUnboundedBatch(), "multidimensional profile");
            var grid = cpu.getGrid();
            var exact = BigCraftingMenus.service(pool);
            h.assertTrue(grid != null && exact != null && BigCraftingMenus.available(grid) == exact
                    && BigCraftingMenus.planningEnabled(grid) && TianshuExactCraftingBackend.INSTANCE.matchesCpu(pool),
                    "terminal and backend must find the standalone BI unit without a Tianshu port");
            var storage = grid.getStorageService().getInventory();
            var source = IActionSource.ofMachine(provider);
            var log = AEItemKey.of(Items.OAK_LOG);
            var planks = AEItemKey.of(Items.OAK_PLANKS);
            var n = BigInteger.TEN.pow(35);
            var target = n.shiftLeft(2);
            h.assertTrue(BigStorageOps.insert(storage, log, n, Actionable.MODULATE, source).equals(n), "seed exact inventory");
            var future = exact.preview(planks, target, source);
            int[] phase = {0};
            h.succeedWhen(() -> {
                h.assertTrue(future.isDone(), "planning");
                if (phase[0] == 0) {
                    var plan = new BigCraftingPlan(planks, target, future.join(), "");
                    var submitted = grid.getCraftingService().submitJob(plan, null, pool, true, source);
                    h.assertTrue(submitted.successful(), "submit exact order through AE2");
                    h.assertTrue(TianshuTerminalHost.availableTianshu(grid).equals(List.of(cpu)),
                            "terminal target remains available with an active exact order");
                    exact.toggleSuspended();
                    var saved = cpu.saveWithoutMetadata();
                    var detached = new BigPigmeeMentalmathUnitBlockEntity(cpu.getBlockPos(), cpu.getBlockState());
                    detached.loadTag(saved);
                    var restored = BigCraftingMenus.service(detached.getTimeWheelCraftingCpuPool()).job();
                    h.assertTrue(restored.suspended && restored.amount.equals(target) && n.equals(restored.escrow.get(log)),
                            "paused order and exact escrow survive block entity save/load");
                    if (dismantle) {
                        var cell = drive.getInternalInventory().getStackInSlot(0);
                        drive.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
                        var pos = cpu.getBlockPos();
                        h.getLevel().destroyBlock(pos, true);
                        var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1));
                        if (drops.size() != 1) throw new AssertionError("one CPU drop, no loose materials");
                        var drop = drops.get(0).getItem();
                        place(h, pos, drop);
                        BigPigmeeMentalmathUnitBlockEntity replacement = (BigPigmeeMentalmathUnitBlockEntity) h.getBlockEntity(POS);
                        var pending = BigCraftingMenus.service(replacement.getTimeWheelCraftingCpuPool()).job();
                        if (pending == null || !pending.returning || !n.equals(pending.escrow.get(log)))
                            throw new AssertionError("dismantled CPU lost the unreturned escrow");
                        var duplicatePos = new BlockPos(3, 1, 3);
                        place(h, h.absolutePos(duplicatePos), drop);
                        BigPigmeeMentalmathUnitBlockEntity duplicate = (BigPigmeeMentalmathUnitBlockEntity) h.getBlockEntity(duplicatePos);
                        if (BigCraftingMenus.service(duplicate.getTimeWheelCraftingCpuPool()).busy())
                            throw new AssertionError("a copied item claimed the escrow twice");
                        drive.getInternalInventory().setItemDirect(0, cell);
                        phase[0] = 3;
                    } else {
                        exact.toggleSuspended();
                        phase[0] = 1;
                    }
                }
                if (phase[0] == 3) {
                    BigPigmeeMentalmathUnitBlockEntity replacement = (BigPigmeeMentalmathUnitBlockEntity) h.getBlockEntity(POS);
                    h.assertTrue(replacement.isCpuActive()
                            && !BigCraftingMenus.service(replacement.getTimeWheelCraftingCpuPool()).busy()
                            && n.equals(BigStorageOps.snapshot(replacement.getGrid().getStorageService().getInventory(), source).get(log)),
                            "pending return completes after drive reconnects");
                    return;
                }
                if (phase[0] == 1) {
                    h.assertTrue(exact.job().escrow.getOrDefault(planks, BigInteger.ZERO).signum() > 0, "physical planks returned");
                    exact.cancel();
                    phase[0] = 2;
                }
                var amounts = BigStorageOps.snapshot(storage, source);
                var returned = amounts.getOrDefault(planks, BigInteger.ZERO);
                h.assertTrue(!exact.busy() && returned.signum() > 0 && amounts.getOrDefault(log, BigInteger.ZERO)
                        .shiftLeft(2).add(returned).equals(target), "cancel conserves shipped output and unspent escrow");
            });
        });
    }
}

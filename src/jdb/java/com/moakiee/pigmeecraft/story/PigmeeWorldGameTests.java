package com.moakiee.pigmeecraft.story;

import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigmeeWorldGameTests {
    private static final BlockPos POS = new BlockPos(4, 1, 4);

    private static FakePlayer reader(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "StoryTest"));
        p.setPos(h.absolutePos(POS.offset(2, 1, 0)).getCenter());
        return p;
    }

    private static BlockHitResult hit(GameTestHelper h) {
        var pos = h.absolutePos(POS);
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0, .5, 0), Direction.UP, pos, false);
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void exchangeBookOnOrdinaryDollOnly(GameTestHelper h) {
        var p = reader(h);
        var hand = InteractionHand.MAIN_HAND;
        p.setItemInHand(hand, new ItemStack(Items.BOOK, 2));
        h.setBlock(POS, PigmeeFumos.HAKIMI_FUMO.get());
        h.getBlockState(POS).useItemOn(p.getMainHandItem(), h.getLevel(), p, hand, hit(h));
        h.assertTrue(p.getMainHandItem().getCount() == 2, "special dolls must ignore books");
        h.setBlock(POS, PigmeeFumos.PIGMEE_FUMO.get());
        var state = h.getBlockState(POS);
        state.useItemOn(p.getMainHandItem(), h.getLevel(), p, hand, hit(h));
        h.assertTrue(p.getMainHandItem().is(Items.BOOK) && p.getMainHandItem().getCount() == 1
                && p.getInventory().countItem(PigmeeItems.STORY_BOOK.get()) == 1, "one book for one story");
        state.useItemOn(p.getMainHandItem(), h.getLevel(), p, hand, hit(h));
        h.assertTrue(p.getMainHandItem().is(PigmeeItems.STORY_BOOK.get()) && h.getBlockState(POS).equals(state),
                "last book becomes the story and doll remains");
        p.setItemInHand(hand, ItemStack.EMPTY);
        state.useWithoutItem(h.getLevel(), p, hit(h));
        h.assertTrue(((FumoBlockEntity) h.getBlockEntity(POS)).isSpinning(), "empty hand still toggles spin");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void keepsWinnerOnRecovery(GameTestHelper h) {
        var p = reader(h);
        var doll = new ItemStack(PigmeeFumos.WORLD_PIGMEE_ITEM.get());
        var name = Component.translatable("story.pigmeecraft.owner", "Reader");
        doll.set(DataComponents.CUSTOM_NAME, name);
        p.setItemInHand(InteractionHand.MAIN_HAND, doll);
        h.setBlock(POS, Blocks.STONE);
        p.setShiftKeyDown(true);
        var context = new UseOnContext(p, InteractionHand.MAIN_HAND, hit(h));
        h.assertTrue(doll.useOn(context).consumesAction(), "place world doll");
        var placed = POS.above();
        var drops = Block.getDrops(h.getBlockState(placed), h.getLevel(), h.absolutePos(placed), h.getBlockEntity(placed));
        h.assertTrue(drops.size() == 1 && drops.getFirst().is(PigmeeFumos.WORLD_PIGMEE_ITEM.get())
                && name.equals(drops.getFirst().get(DataComponents.CUSTOM_NAME)), "keep winner in loot");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void searchCooldownEndsWithServerNotLogout(GameTestHelper h) {
        var playerId = UUID.randomUUID();
        h.assertTrue(WorldFinder.tryStartSearch(playerId, 10_000), "first search");
        WorldFinder.onLogout(playerId);
        h.assertTrue(!WorldFinder.tryStartSearch(playerId, 10_099), "reconnect must not bypass cooldown");
        h.assertTrue(WorldFinder.tryStartSearch(playerId, 10_100), "cooldown ends after 100 ticks");
        WorldFinder.onLogout(playerId);
        StoryServer.stopped(new ServerStoppedEvent(h.getLevel().getServer()));
        h.assertTrue(WorldFinder.tryStartSearch(playerId, 1), "new server starts with a fresh tick clock");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void avoidUnsafeGroundAndUnknownTargets(GameTestHelper h) {
        var level = h.getLevel();
        var center = new BlockPos(2, 1, 2);
        var pos = h.absolutePos(center);
        var biome = level.getBiome(pos).unwrapKey().orElseThrow().location();
        h.setBlock(center, Blocks.MAGMA_BLOCK);
        h.setBlock(center.east(), Blocks.STONE);
        h.setBlock(center.east().above(), Blocks.SNOW);
        h.setBlock(center.west(), Blocks.STONE);
        h.setBlock(center.west().above(), Blocks.FIRE);
        var found = WorldFinder.landing(level, pos.above(), biome);
        h.assertTrue(found != null && !found.equals(pos.above()) && !found.equals(pos.west().above())
                && !level.getBlockState(found).is(Blocks.FIRE), "avoid magma and fire while allowing snow cover");
        var onSnow = WorldFinder.landing(level, pos.east().above(), biome);
        h.assertTrue(pos.east().above().equals(onSnow), "allow standing on single snow layer, got " + onSnow);
        for (var kind : StoryPackets.Search.values()) {
            h.assertTrue(WorldFinder.locate(level, pos, kind, ResourceLocation.parse("pigmeecraft:missing")) == null,
                    "unknown targets must not substitute other destinations");
        }
        h.succeed();
    }
}

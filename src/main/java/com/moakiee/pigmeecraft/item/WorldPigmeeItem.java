package com.moakiee.pigmeecraft.item;

import com.moakiee.pigmeecraft.story.WorldFinder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public final class WorldPigmeeItem extends FumoBlockItem {
    public WorldPigmeeItem(Block block) {
        super(block, new Properties().setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM, com.moakiee.pigmeecraft.PigmeeCraft.id("world_pigmee_fumo"))).stacksTo(1).rarity(Rarity.EPIC), "tooltip.pigmeecraft.world_pigmee_fumo");
    }

    @Override
    public net.minecraft.world.InteractionResult use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) WorldFinder.open(sp);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || player.isShiftKeyDown()) return InteractionResult.PASS;
        return use(context.getLevel(), player, context.getHand());
    }
}

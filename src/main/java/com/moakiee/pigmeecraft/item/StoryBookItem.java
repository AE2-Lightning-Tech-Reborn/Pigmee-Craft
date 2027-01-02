package com.moakiee.pigmeecraft.item;

import com.moakiee.pigmeecraft.story.StoryServer;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class StoryBookItem extends Item {
    public StoryBookItem(Properties properties) { super(properties); }

    @Override
    public net.minecraft.world.InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) StoryServer.open(serverPlayer);
        return net.minecraft.world.InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
            net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipComponents, tooltipFlag);
        tooltipComponents.accept(Component.translatable("tooltip.pigmeecraft.pigmee_world.1").withStyle(ChatFormatting.GRAY));
        tooltipComponents.accept(Component.translatable("tooltip.pigmeecraft.pigmee_world.2").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}

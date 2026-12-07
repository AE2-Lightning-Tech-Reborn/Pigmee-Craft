package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.item.PigmeeItemData;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Binding is a reference. Authority always comes from the world's owner record. */
public final class PigmeeRemoteControlItem extends Item {
    private static final String ACTOR = "PigmeeActor";
    public PigmeeRemoteControlItem(Properties properties) { super(properties.stacksTo(1)); }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.pigmeecraft.pigmee_remote_control.wip").withStyle(ChatFormatting.RED));
    }

    public static UUID bound(ItemStack stack) {
        var tag = PigmeeItemData.read(stack);
        return tag.hasUUID(ACTOR) ? tag.getUUID(ACTOR) : null;
    }
    public static void bind(ServerPlayer owner, ItemStack stack, PigmeeServerPlayer actor) {
        if (!(stack.getItem() instanceof PigmeeRemoteControlItem) || !PigmeeWorkstationRuntime.enabled() || PigmeePlayers.isFake(owner) || actor.isRemoved()
                || PigmeeWorkstationRuntime.manager(owner.server).active(actor.getUUID()) != actor
                || owner.level() != actor.level() || owner.distanceToSqr(actor) > PigmeeRemoteView.MAX_DISTANCE * PigmeeRemoteView.MAX_DISTANCE
                || !PigmeeWorkstationRuntime.manager(owner.server).ownedBy(actor.getUUID(), owner.getUUID())) {
            throw new IllegalStateException("Only the owner can bind a nearby active Pigmee");
        }
        PigmeeItemData.update(stack, tag -> tag.putUUID(ACTOR, actor.getUUID()));
    }
    @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player.level().isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer owner) || !(target instanceof PigmeeServerPlayer actor)) return InteractionResult.PASS;
        try {
            // Player.interactOn passes a copy in creative mode. Update the actual held item.
            var held = owner.getItemInHand(hand);
            if (held.getItem() != this) return InteractionResult.FAIL;
            bind(owner, held, actor);
            owner.getInventory().setChanged();
            owner.containerMenu.broadcastChanges();
            owner.displayClientMessage(Component.translatable("message.pigmeecraft.pigmee_bound", actor.getUUID().toString()), true);
        }
        catch (IllegalStateException failure) { owner.displayClientMessage(Component.literal(failure.getMessage()), true); }
        return InteractionResult.CONSUME;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!PigmeeWorkstationRuntime.enabled() || !(player instanceof ServerPlayer owner) || PigmeePlayers.isFake(owner)) return InteractionResultHolder.fail(stack);
        var manager = PigmeeWorkstationRuntime.manager(owner.server);
        UUID id = bound(stack);
        if (id == null || !manager.ownedBy(id, owner.getUUID())) {
            owner.displayClientMessage(Component.translatable("message.pigmeecraft.pigmee_unbound"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (manager.death(id) != null) {
            owner.displayClientMessage(manager.death(id).message(), false);
            return InteractionResultHolder.consume(stack);
        }
        try {
            if (owner.isShiftKeyDown()) {
                if (manager.active(id) == null) manager.activate(id); else manager.deactivate(id);
            } else {
                var lease = manager.controls().acquire(owner, id);
                com.moakiee.pigmeecraft.network.PigmeeNetwork.sendToPlayer(owner, PigmeeControlStatePacket.opening(lease));
            }
            owner.displayClientMessage(Component.literal(manager.status(id)), true);
        } catch (IllegalStateException failure) { owner.displayClientMessage(Component.literal(failure.getMessage()), true); }
        return InteractionResultHolder.consume(stack);
    }
}

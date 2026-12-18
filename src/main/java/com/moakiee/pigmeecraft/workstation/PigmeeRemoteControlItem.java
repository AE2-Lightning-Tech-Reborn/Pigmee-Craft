package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** Binding is a reference. Authority always comes from the world's owner record. */
public final class PigmeeRemoteControlItem extends Item {
    private static final String ACTOR = "PigmeeActor";
    public PigmeeRemoteControlItem(Properties properties) { super(properties.stacksTo(1)); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tooltip.pigmeecraft.pigmee_remote_control.wip").withStyle(ChatFormatting.RED));
    }
    public static UUID bound(ItemStack stack) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.read(ACTOR, net.minecraft.core.UUIDUtil.CODEC).isPresent() ? tag.read(ACTOR, net.minecraft.core.UUIDUtil.CODEC).orElseThrow() : null;
    }
    public static void bind(ServerPlayer owner, ItemStack stack, PigmeeServerPlayer actor) {
        if (!(stack.getItem() instanceof PigmeeRemoteControlItem) || !PigmeeWorkstationRuntime.enabled() || owner.isFakePlayer() || actor.isRemoved()
                || PigmeeWorkstationRuntime.manager(owner.level().getServer()).active(actor.getUUID()) != actor
                || owner.level() != actor.level() || !owner.isWithinEntityInteractionRange(actor.getBoundingBox(), 0)
                || !PigmeeWorkstationRuntime.manager(owner.level().getServer()).ownedBy(actor.getUUID(), owner.getUUID())) {
            throw new IllegalStateException("Only the owner can bind a nearby active Pigmee");
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.store(ACTOR, net.minecraft.core.UUIDUtil.CODEC, actor.getUUID()));
    }
    @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player.level().isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer owner) || !(target instanceof PigmeeServerPlayer actor)) return InteractionResult.PASS;
        try {
            // Player.interactOn passes a copy in creative mode. Update the actual held item.
            var held = owner.getItemInHand(hand);
            if (held.getItem() != this) return InteractionResult.FAIL;
            bind(owner, held, actor);
            owner.getInventory().setChanged();
            owner.containerMenu.broadcastChanges();
            owner.sendSystemMessage(Component.translatable("message.pigmeecraft.pigmee_bound", actor.getUUID().toString()), true);
        }
        catch (IllegalStateException failure) { owner.sendSystemMessage(Component.literal(failure.getMessage()), true); }
        return InteractionResult.CONSUME;
    }
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!PigmeeWorkstationRuntime.enabled() || !(player instanceof ServerPlayer owner) || owner.isFakePlayer()) return InteractionResult.FAIL;
        var manager = PigmeeWorkstationRuntime.manager(owner.level().getServer());
        UUID id = bound(stack);
        if (id == null || !manager.ownedBy(id, owner.getUUID())) {
            owner.sendSystemMessage(Component.translatable("message.pigmeecraft.pigmee_unbound"), true);
            return InteractionResult.FAIL;
        }
        if (manager.death(id) != null) {
            owner.sendSystemMessage(manager.death(id).message(), false);
            return InteractionResult.CONSUME;
        }
        try {
            if (owner.isShiftKeyDown()) {
                if (manager.active(id) == null) manager.activate(id); else manager.deactivate(id);
            } else {
                var lease = manager.controls().acquire(owner, id);
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(owner, PigmeeControlStatePacket.opening(lease));
            }
            owner.sendSystemMessage(Component.literal(manager.status(id)), true);
        } catch (IllegalStateException failure) { owner.sendSystemMessage(Component.literal(failure.getMessage()), true); }
        return InteractionResult.CONSUME;
    }
}

package com.moakiee.pigmeecraft.workstation;

import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** Binding is a reference. Authority always comes from the world's owner record. */
public final class PigmeeRemoteControlItem extends Item {
    private static final String ACTOR = "PigmeeActor";
    public PigmeeRemoteControlItem(Properties properties) { super(properties.stacksTo(1)); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        UUID id = bound(stack);
        if (id != null) {
            lines.add(Component.translatable("tooltip.pigmeecraft.pigmee_remote_control.bound", id.toString().substring(0, 8))
                    .withStyle(ChatFormatting.AQUA));
        } else {
            lines.add(Component.translatable("tooltip.pigmeecraft.pigmee_remote_control.unbound")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
    public static UUID bound(ItemStack stack) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.hasUUID(ACTOR) ? tag.getUUID(ACTOR) : null;
    }
    public static void bind(ServerPlayer owner, ItemStack stack, PigmeeServerPlayer actor) {
        if (!(stack.getItem() instanceof PigmeeRemoteControlItem) || !PigmeeWorkstationRuntime.enabled() || owner.isFakePlayer() || actor.isRemoved()
                || PigmeeWorkstationRuntime.manager(owner.server).active(actor.getUUID()) != actor
                || owner.level() != actor.level() || !owner.canInteractWithEntity(actor.getBoundingBox(), 0)
                || !PigmeeWorkstationRuntime.manager(owner.server).ownedBy(actor.getUUID(), owner.getUUID())) {
            throw new PigmeeWorkstationFailure("bind", "Only the owner can bind a nearby active Pigmee");
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putUUID(ACTOR, actor.getUUID()));
    }
    static void bindOwned(ItemStack stack, UUID actorId) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putUUID(ACTOR, actorId));
    }
    static void unbind(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(ACTOR));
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
            owner.displayClientMessage(Component.translatable("message.pigmeecraft.pigmee_bound", actor.getUUID().toString().substring(0, 8)), true);
        }
        catch (IllegalStateException failure) { owner.displayClientMessage(PigmeeWorkstationFailure.message(failure), true); }
        return InteractionResult.CONSUME;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!PigmeeWorkstationRuntime.enabled() || !(player instanceof ServerPlayer owner) || owner.isFakePlayer()) return InteractionResultHolder.fail(stack);
        var manager = PigmeeWorkstationRuntime.manager(owner.server);
        UUID id = bound(stack);
        if (id == null) {
            PigmeeWorkstationOverview.sendTo(owner, true, Component.empty());
            return InteractionResultHolder.consume(stack);
        }
        if (!manager.ownedBy(id, owner.getUUID())) {
            owner.displayClientMessage(Component.translatable("message.pigmeecraft.pigmee_unbound"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (manager.death(id) != null) {
            if (owner.isShiftKeyDown()) {
                try {
                    var recovery = manager.recoverDeathInventory(owner, id);
                    owner.displayClientMessage(Component.translatable("message.pigmeecraft.pigmee_recovered",
                            recovery.received(), recovery.remaining()), true);
                } catch (IllegalStateException failure) {
                    owner.displayClientMessage(PigmeeWorkstationFailure.message(failure), true);
                }
            } else {
                owner.displayClientMessage(manager.death(id).message(), false);
                owner.displayClientMessage(Component.translatable("message.pigmeecraft.pigmee_recovery_hint"), true);
            }
            return InteractionResultHolder.consume(stack);
        }
        try {
            if (owner.isShiftKeyDown()) {
                boolean waking = manager.active(id) == null;
                if (waking) manager.activate(id); else manager.deactivate(id);
                owner.displayClientMessage(Component.translatable(waking
                        ? "message.pigmeecraft.workstation.awake"
                        : "message.pigmeecraft.workstation.parked", id.toString().substring(0, 8)), true);
            } else {
                var lease = manager.controls().acquire(owner, id);
                manager.controls().open(lease);
            }
        } catch (IllegalStateException failure) { owner.displayClientMessage(PigmeeWorkstationFailure.message(failure), true); }
        return InteractionResultHolder.consume(stack);
    }
}

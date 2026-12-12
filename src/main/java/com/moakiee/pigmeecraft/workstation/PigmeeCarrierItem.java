package com.moakiee.pigmeecraft.workstation;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class PigmeeCarrierItem extends Item {
    private static final String ACTOR = "PigmeeActor";
    private static final String TOKEN = "PigmeeCarrier";

    record Claim(UUID actor, UUID token) { }

    public PigmeeCarrierItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    static boolean empty(ItemStack stack) {
        if (!(stack.getItem() instanceof PigmeeCarrierItem) || stack.getCount() != 1) return false;
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return !data.contains(ACTOR) && !data.contains(TOKEN);
    }

    public static boolean hasPackedPigmee(ItemStack stack) {
        return claim(stack) != null;
    }

    static Claim claim(ItemStack stack) {
        if (!(stack.getItem() instanceof PigmeeCarrierItem) || stack.getCount() != 1) return null;
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return data.hasUUID(ACTOR) && data.hasUUID(TOKEN) ? new Claim(data.getUUID(ACTOR), data.getUUID(TOKEN)) : null;
    }

    static void fill(ItemStack stack, UUID actor, UUID token) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
            data.putUUID(ACTOR, actor);
            data.putUUID(TOKEN, token);
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var claim = claim(stack);
        lines.add(claim == null
                ? Component.translatable("tooltip.pigmeecraft.pigmee_carrier.empty")
                : Component.translatable("tooltip.pigmeecraft.pigmee_carrier.filled", claim.actor().toString().substring(0, 8)));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return claim(stack) != null || super.isFoil(stack);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!empty(stack)) return InteractionResult.PASS;
        if (player.level().isClientSide) {
            return com.moakiee.pigmeecraft.client.workstation.PigmeeClientIdentity.variant(target.getUUID()) == null
                    ? InteractionResult.PASS : InteractionResult.SUCCESS;
        }
        if (!PigmeeWorkstationRuntime.enabled() || !(player instanceof ServerPlayer owner)
                || !(target instanceof PigmeeServerPlayer actor)) return InteractionResult.PASS;
        try {
            PigmeeWorkstationRuntime.manager(owner.server).pack(owner, hand, actor);
            owner.displayClientMessage(Component.translatable("message.pigmeecraft.pigmee_carrier.packed"), true);
        } catch (IllegalStateException failure) {
            owner.displayClientMessage(PigmeeWorkstationFailure.message(failure), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var claim = claim(context.getItemInHand());
        if (claim == null) return InteractionResult.PASS;
        if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        if (!PigmeeWorkstationRuntime.enabled() || !(context.getPlayer() instanceof ServerPlayer owner)) return InteractionResult.FAIL;
        var deployment = new Deployment(owner, context.getHand(), context.getItemInHand(), claim,
                owner.serverLevel(), context.getClickedPos(), context.getClickedFace());
        try {
            PigmeeWorkstationRuntime.manager(owner.server).deploy(deployment);
            owner.displayClientMessage(Component.translatable("message.pigmeecraft.pigmee_carrier.deployed"), true);
        } catch (IllegalStateException failure) {
            owner.displayClientMessage(PigmeeWorkstationFailure.message(failure), true);
        }
        return InteractionResult.CONSUME;
    }

    record Deployment(ServerPlayer owner, InteractionHand hand, ItemStack stack, Claim claim, ServerLevel level,
                      BlockPos clicked, Direction face) {
        BlockPos target() { return clicked.relative(face); }
        Vec3 position() { return Vec3.atBottomCenterOf(target()); }

        void verify(PigmeeServerPlayer actor) {
            var pos = target();
            var feet = position();
            if (!validOwner(owner, level) || owner.getItemInHand(hand) != stack || !claim.equals(PigmeeCarrierItem.claim(stack))
                    || !owner.canInteractWithBlock(clicked, 0) || !owner.canInteractWithBlock(pos, 0)
                    || !owner.mayInteract(level, clicked) || !owner.mayInteract(level, pos)
                    || !owner.mayUseItemAt(pos, face, stack)) {
                throw new PigmeeWorkstationFailure("access", "Pigmee deployment permission, distance or carrier changed");
            }
            if (!level.hasChunkAt(clicked) || !level.hasChunkAt(pos)
                    || level.isOutsideBuildHeight(pos) || level.isOutsideBuildHeight(pos.above())
                    || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.noCollision(actor, new AABB(feet.x - .3, feet.y, feet.z - .3,
                                                          feet.x + .3, feet.y + 1.8, feet.z + .3))) {
                throw new PigmeeWorkstationFailure("space", "Pigmee deployment requires loaded, unobstructed space");
            }
        }

        void clear() {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
                data.remove(ACTOR);
                data.remove(TOKEN);
            });
            owner.getInventory().setChanged();
        }
    }

    static boolean validOwner(ServerPlayer owner, ServerLevel level) {
        return !owner.isFakePlayer() && owner.isAlive() && !owner.isRemoved() && !owner.isSpectator()
                && owner.level() == level;
    }
}

package com.moakiee.pigmeecraft.integration.create;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

public final class RunningWheelBlockEntity extends GeneratingKineticBlockEntity {
    private ItemStack pigmee = ItemStack.EMPTY;
    private WheelBoost boost = WheelBoost.NONE;
    private long boostEndsAt;
    private float angle, previousAngle;

    public RunningWheelBlockEntity(BlockPos pos, BlockState state) {
        super(CreateIntegration.RUNNING_WHEEL_ENTITY.get(), pos, state);
    }

    public boolean hasPigmee() { return !pigmee.isEmpty(); }
    public ItemStack pigmeeStack() { return pigmee.copy(); }
    public WheelBoost boost() { return boost; }
    public long remainingBoostTicks() {
        return level == null || boost == WheelBoost.NONE ? 0 : Math.max(0, boostEndsAt - level.getGameTime());
    }

    public boolean interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty() && player.isShiftKeyDown() && hasPigmee()) {
            if (!level.isClientSide) {
                ItemStack returned = removePigmee();
                if (!player.getInventory().add(returned)) player.drop(returned, false);
            }
            return true;
        }
        if (!hasPigmee() && held.is(PigmeeFumos.PIGMEE_FUMO_ITEM.get())) {
            if (!level.isClientSide) {
                pigmee = held.copyWithCount(1);
                held.consume(1, player);
                changedOutput();
            }
            return true;
        }
        WheelBoost meal = held.is(Items.GOLDEN_CARROT) ? WheelBoost.GOLDEN_CARROT
                : held.is(Items.CARROT) ? WheelBoost.CARROT : WheelBoost.NONE;
        if (!hasPigmee() || meal == WheelBoost.NONE) return false;
        if (!level.isClientSide) {
            expireBoost();
            if (!boost.accepts(meal)) {
                player.displayClientMessage(Component.translatable("message.pigmeecraft.running_wheel.stronger_food"), true);
                return true;
            }
            boost = meal;
            boostEndsAt = level.getGameTime() + meal.durationTicks;
            Component foodName = held.getHoverName();
            held.consume(1, player);
            changedOutput();
            player.displayClientMessage(Component.translatable("message.pigmeecraft.running_wheel.fed",
                    foodName, meal.durationTicks / 20), true);
        }
        return true;
    }

    public ItemStack removePigmee() {
        ItemStack result = pigmee;
        pigmee = ItemStack.EMPTY;
        boost = WheelBoost.NONE;
        boostEndsAt = 0;
        if (!result.isEmpty()) changedOutput();
        return result;
    }

    private void changedOutput() {
        setChanged();
        if (level != null && !level.isClientSide) updateGeneratedRotation();
    }

    private void expireBoost() {
        if (boost != WheelBoost.NONE && level.getGameTime() >= boostEndsAt) {
            boost = WheelBoost.NONE;
            boostEndsAt = 0;
            changedOutput();
        }
    }

    @Override
    public void initialize() {
        super.initialize();
        if (!level.isClientSide) {
            expireBoost();
            updateGeneratedRotation();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide) {
            previousAngle = angle;
            angle += convertToAngular(getSpeed());
            if (Math.abs(angle) > 36000) { angle %= 360; previousAngle = angle - convertToAngular(getSpeed()); }
        } else expireBoost();
    }

    public float renderAngle(float partialTick) { return previousAngle + (angle - previousAngle) * partialTick; }

    @Override
    public float getGeneratedSpeed() {
        return hasPigmee() ? AllBlocks.HAND_CRANK.get().getRotationSpeed() * boost.speedMultiplier : 0;
    }

    @Override
    public float calculateAddedStressCapacity() {
        lastCapacityProvided = hasPigmee()
                ? boost.capacityPerRpm((float) BlockStressValues.getCapacity(AllBlocks.HAND_CRANK.get())) : 0;
        return lastCapacityProvided;
    }

    @Override public float calculateStressApplied() { return lastStressApplied = 0; }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Pigmee", pigmee.saveOptional(registries));
        tag.putString("Boost", boost.name());
        tag.putLong("BoostEndsAt", boostEndsAt);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        pigmee = ItemStack.parseOptional(registries, tag.getCompound("Pigmee"));
        boost = hasPigmee() ? WheelBoost.read(tag.getString("Boost")) : WheelBoost.NONE;
        boostEndsAt = boost == WheelBoost.NONE ? 0 : tag.getLong("BoostEndsAt");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        super.addToGoggleTooltip(tooltip, sneaking);
        tooltip.add(Component.translatable(hasPigmee() ? "tooltip.pigmeecraft.running_wheel.occupied"
                : "tooltip.pigmeecraft.running_wheel.insert").withStyle(ChatFormatting.GRAY));
        if (boost != WheelBoost.NONE) tooltip.add(Component.translatable("tooltip.pigmeecraft.running_wheel.remaining",
                (remainingBoostTicks() + 19) / 20).withStyle(ChatFormatting.GOLD));
        return true;
    }
}

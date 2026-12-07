package com.moakiee.pigmeecraft.integration.create;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.moakiee.pigmeecraft.item.PigmeeItemData;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class RunningWheelBlockEntity extends GeneratingKineticBlockEntity {
    private static final String LURE_DATA = "pigmeecraft:running_wheel_lure";
    private ItemStack pigmee = ItemStack.EMPTY;
    private WheelBoost boost = WheelBoost.NONE;
    private long boostEndsAt;
    private long lureWorkEndsAt, lureStrikeEndsAt;
    private float angle, previousAngle;

    public RunningWheelBlockEntity(BlockPos pos, BlockState state) {
        super(CreateIntegration.RUNNING_WHEEL_ENTITY.get(), pos, state);
    }

    public boolean hasPigmee() { return !pigmee.isEmpty(); }
    public ItemStack pigmeeStack() { return pigmee.copy(); }
    public WheelBoost boost() { return boost; }
    public boolean isStriking() { return hasPigmee() && boost == WheelBoost.STRIKE; }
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
                held.shrink(1);
                readLureSchedule();
                advanceBoost();
                changedOutput();
            }
            return true;
        }
        WheelBoost meal = held.is(Items.GOLDEN_CARROT) ? WheelBoost.GOLDEN_CARROT
                : held.is(PigmeeItems.HONEY_GLAZED_CARROT.get()) ? WheelBoost.HONEY_GLAZED_CARROT
                : held.is(Items.CARROT) ? WheelBoost.CARROT : WheelBoost.NONE;
        boolean lure = held.is(Items.CARROT_ON_A_STICK);
        if (!hasPigmee() || (meal == WheelBoost.NONE && !lure)) return false;
        if (!level.isClientSide) {
            if (advanceBoost()) changedOutput();
            if (isStriking() && (meal == WheelBoost.CARROT || meal == WheelBoost.HONEY_GLAZED_CARROT)) {
                clearLureCycle();
                if (meal == WheelBoost.HONEY_GLAZED_CARROT) {
                    boost = meal;
                    boostEndsAt = level.getGameTime() + meal.durationTicks;
                }
                held.shrink(1);
                changedOutput();
                player.displayClientMessage(meal == WheelBoost.HONEY_GLAZED_CARROT
                        ? Component.translatable("message.pigmeecraft.running_wheel.resumed_honey", meal.durationTicks / 20)
                        : Component.translatable("message.pigmeecraft.running_wheel.resumed"), true);
                return true;
            }
            if (boost == WheelBoost.LURED || isStriking()) {
                player.displayClientMessage(Component.translatable(isStriking()
                        ? "message.pigmeecraft.running_wheel.striking" : "message.pigmeecraft.running_wheel.lure_active",
                        (remainingBoostTicks() + 19) / 20), true);
                return true;
            }
            if (lure) {
                lureWorkEndsAt = level.getGameTime() + WheelBoost.LURED.durationTicks;
                lureStrikeEndsAt = lureWorkEndsAt + WheelBoost.STRIKE.durationTicks;
                var cycle = new CompoundTag();
                cycle.putLong("WorkEndsAt", lureWorkEndsAt);
                cycle.putLong("StrikeEndsAt", lureStrikeEndsAt);
                PigmeeItemData.update(pigmee, data -> data.put(LURE_DATA, cycle));
                boost = WheelBoost.LURED;
                boostEndsAt = lureWorkEndsAt;
                // Honor vanilla durability rules, including Unbreaking, and destroy an exhausted rod.
                held.hurtAndBreak(1, player, entity -> entity.broadcastBreakEvent(
                        hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND));
                changedOutput();
                player.displayClientMessage(Component.translatable("message.pigmeecraft.running_wheel.lured"), true);
                return true;
            }
            if (!boost.accepts(meal)) {
                player.displayClientMessage(Component.translatable("message.pigmeecraft.running_wheel.stronger_food"), true);
                return true;
            }
            boost = meal;
            boostEndsAt = level.getGameTime() + meal.durationTicks;
            Component foodName = held.getHoverName();
            held.shrink(1);
            changedOutput();
            player.displayClientMessage(Component.translatable("message.pigmeecraft.running_wheel.fed",
                    foodName, meal.durationTicks / 20), true);
        }
        return true;
    }

    public ItemStack removePigmee() {
        if (level != null && !level.isClientSide) advanceBoost();
        ItemStack result = pigmee;
        pigmee = ItemStack.EMPTY;
        boost = WheelBoost.NONE;
        boostEndsAt = 0;
        lureWorkEndsAt = lureStrikeEndsAt = 0;
        if (!result.isEmpty()) changedOutput();
        return result;
    }

    private void changedOutput() {
        setChanged();
        if (level != null && !level.isClientSide) updateGeneratedRotation();
    }

    /** Deadlines live on the Pigmee so retrieval, demolition and re-insertion cannot reset the cycle. */
    private void readLureSchedule() {
        var cycle = PigmeeItemData.read(pigmee).getCompound(LURE_DATA);
        lureWorkEndsAt = cycle.getLong("WorkEndsAt");
        lureStrikeEndsAt = cycle.getLong("StrikeEndsAt");
        if (lureWorkEndsAt <= 0 || lureStrikeEndsAt <= lureWorkEndsAt) {
            lureWorkEndsAt = lureStrikeEndsAt = 0;
        }
    }

    private boolean advanceBoost() {
        WheelBoost previous = boost;
        long previousEnd = boostEndsAt;
        long now = level.getGameTime();
        if (lureStrikeEndsAt > 0) {
            if (now >= lureStrikeEndsAt) {
                clearLureCycle();
            } else if (now >= lureWorkEndsAt) {
                boost = WheelBoost.STRIKE;
                boostEndsAt = lureStrikeEndsAt;
            } else {
                boost = WheelBoost.LURED;
                boostEndsAt = lureWorkEndsAt;
            }
        } else if (boost != WheelBoost.NONE && now >= boostEndsAt) {
            boost = WheelBoost.NONE;
            boostEndsAt = 0;
        }
        return previous != boost || previousEnd != boostEndsAt;
    }

    private void clearLureCycle() {
        lureWorkEndsAt = lureStrikeEndsAt = 0;
        PigmeeItemData.update(pigmee, data -> data.remove(LURE_DATA));
        boost = WheelBoost.NONE;
        boostEndsAt = 0;
    }

    @Override
    public void initialize() {
        super.initialize();
        if (!level.isClientSide) {
            if (advanceBoost()) setChanged();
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
            if (isStriking() && level.getGameTime() % 20 == 0) {
                for (int i = 0; i < 2; i++) {
                    // Angry-villager particles add another half block of height in their factory.
                    level.addParticle(ParticleTypes.ANGRY_VILLAGER,
                            worldPosition.getX() + .5 + (level.random.nextDouble() - .5) * .55,
                            worldPosition.getY() + .45 + level.random.nextDouble() * .15,
                            worldPosition.getZ() + .5 + (level.random.nextDouble() - .5) * .55,
                            0, 0, 0);
                }
            }
        } else if (advanceBoost()) changedOutput();
    }

    public float renderAngle(float partialTick) { return previousAngle + (angle - previousAngle) * partialTick; }

    @Override
    public float getGeneratedSpeed() {
        return hasPigmee() ? handCrankSpeed() * boost.speedMultiplier : 0;
    }

    private static Block handCrankBlock() {
        return BuiltInRegistries.BLOCK.get(new ResourceLocation("create", "hand_crank"));
    }

    private static float handCrankSpeed() {
        try {
            return ((Number) handCrankBlock().getClass().getMethod("getRotationSpeed")
                    .invoke(handCrankBlock())).floatValue();
        } catch (ReflectiveOperationException failure) {
            return 16.0F;
        }
    }

    @Override
    public float calculateAddedStressCapacity() {
        lastCapacityProvided = hasPigmee()
                ? boost.capacityPerRpm((float) BlockStressValues.getCapacity(handCrankBlock())) : 0;
        return lastCapacityProvided;
    }

    @Override public float calculateStressApplied() { return lastStressApplied = isStriking() ? 32 : 0; }

    @Override
    protected void write(CompoundTag tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.put("Pigmee", pigmee.save(new CompoundTag()));
        tag.putString("Boost", boost.name());
        tag.putLong("BoostEndsAt", boostEndsAt);
    }

    @Override
    protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        pigmee = ItemStack.of(tag.getCompound("Pigmee"));
        boost = hasPigmee() ? WheelBoost.read(tag.getString("Boost")) : WheelBoost.NONE;
        boostEndsAt = boost == WheelBoost.NONE ? 0 : tag.getLong("BoostEndsAt");
        readLureSchedule();
        if (lureStrikeEndsAt == 0 && (boost == WheelBoost.LURED || boost == WheelBoost.STRIKE)) {
            boost = WheelBoost.NONE;
            boostEndsAt = 0;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        super.addToGoggleTooltip(tooltip, sneaking);
        tooltip.add(Component.translatable(isStriking() ? "tooltip.pigmeecraft.running_wheel.strike"
                : hasPigmee() ? "tooltip.pigmeecraft.running_wheel.occupied" : "tooltip.pigmeecraft.running_wheel.insert")
                .withStyle(isStriking() ? ChatFormatting.RED : ChatFormatting.GRAY));
        if (boost != WheelBoost.NONE) tooltip.add(Component.translatable(isStriking()
                ? "tooltip.pigmeecraft.running_wheel.strike_remaining" : "tooltip.pigmeecraft.running_wheel.remaining",
                (remainingBoostTicks() + 19) / 20).withStyle(ChatFormatting.GOLD));
        return true;
    }
}

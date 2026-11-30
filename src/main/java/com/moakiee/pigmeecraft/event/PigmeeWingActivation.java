package com.moakiee.pigmeecraft.event;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.entity.item.ItemTossEvent;

/** The trial belongs to the dropped entity, so picking it up cannot bank fall progress. */
@EventBusSubscriber(modid = PigmeeCraft.MODID)
public final class PigmeeWingActivation {
    private static final String TRIAL = "pigmeecraft_wing_trial";

    private PigmeeWingActivation() {}

    /** Called for explicit relocations, including short teleports within the same dimension. */
    public static void onRelocated(Entity entity) {
        if (entity instanceof ItemEntity && !entity.level().isClientSide()) {
            var data = entity.getPersistentData();
            if (data.contains(TRIAL, Tag.TAG_COMPOUND) && !data.getCompound(TRIAL).getBoolean("Complete")) {
                data.remove(TRIAL);
            }
        }
    }

    public static void beforeItemTick(ItemEntity item) {
        if (item.level().isClientSide()
                || !item.getPersistentData().contains(TRIAL, Tag.TAG_COMPOUND)) return;
        var trial = item.getPersistentData().getCompound(TRIAL);
        if (!trial.getBoolean("Complete") && item.position().distanceToSqr(
                new Vec3(trial.getDouble("X"), trial.getDouble("Y"), trial.getDouble("Z"))) > 0.000001) {
            // Also detect mods that directly reposition the item between physics ticks.
            item.getPersistentData().remove(TRIAL);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onToss(ItemTossEvent event) {
        var item = event.getEntity();
        if (!(event.getPlayer() instanceof ServerPlayer player)
                || !item.getItem().is(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get())
                || item.getItem().getCount() != 1
                || item.getY() < item.level().getMaxBuildHeight() - 1) return;

        var trial = new CompoundTag();
        trial.putUUID("Player", player.getUUID());
        trial.putString("Dimension", item.level().dimension().location().toString());
        rememberPosition(trial, item);
        item.getPersistentData().put(TRIAL, trial);
        item.setThrower(player.getUUID());
    }

    public static void onItemTick(ItemEntity item) {
        if (item.isRemoved()
                || !(item.level() instanceof ServerLevel level)
                || !item.getPersistentData().contains(TRIAL, Tag.TAG_COMPOUND)) return;

        var trial = item.getPersistentData().getCompound(TRIAL);
        if (!trial.hasUUID("Player")) {
            item.getPersistentData().remove(TRIAL);
            return;
        }
        if (trial.getBoolean("Complete")) {
            returnToThrower(item, level, trial.getUUID("Player"));
            return;
        }
        var previous = new Vec3(trial.getDouble("X"), trial.getDouble("Y"), trial.getDouble("Z"));
        if (!item.getItem().is(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get())
                || !level.dimension().location().toString().equals(trial.getString("Dimension"))
                || item.position().distanceToSqr(previous) > 64) {
            item.getPersistentData().remove(TRIAL);
            return;
        }
        // The top of the lowest bedrock block is minY + 1; no bedrock breaking is required.
        if (item.getY() <= level.getMinBuildHeight() + 1.25) {
            var currentStack = item.getItem();
            var replacement = new net.minecraft.world.item.ItemStack(
                    PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get(), currentStack.getCount());
            if (currentStack.hasTag()) replacement.setTag(currentStack.getTag().copy());
            item.setItem(replacement);
            trial.putBoolean("Complete", true);
            item.setNoGravity(true);
            item.setDeltaMovement(Vec3.ZERO);
            item.setInvulnerable(true);
            item.setNeverPickUp();
            item.setUnlimitedLifetime();
            // If the thrower is offline, keep the activated reward safe until it can be returned.
            returnToThrower(item, level, trial.getUUID("Player"));
        } else if (item.onGround()) {
            item.getPersistentData().remove(TRIAL);
        } else {
            rememberPosition(trial, item);
        }
    }

    private static void rememberPosition(CompoundTag trial, ItemEntity item) {
        trial.putDouble("X", item.getX());
        trial.putDouble("Y", item.getY());
        trial.putDouble("Z", item.getZ());
    }

    private static void returnToThrower(ItemEntity item, ServerLevel level, UUID owner) {
        var player = level.getServer().getPlayerList().getPlayer(owner);
        if (player == null && item.getOwner() instanceof ServerPlayer thrower
                && owner.equals(thrower.getUUID()) && !thrower.hasDisconnected()) player = thrower;
        if (player == null || !player.isAlive()) return;

        var result = item.getItem().copy();
        player.getInventory().add(result);
        if (!result.isEmpty()) {
            var drop = new ItemEntity(player.level(), player.getX(), player.getY() + 0.5,
                    player.getZ(), result);
            drop.setNoPickUpDelay();
            drop.setTarget(owner);
            if (!player.level().addFreshEntity(drop)) return;
        }
        item.discard();
        player.getInventory().setChanged();
        var advancement = level.getServer().getAdvancements().getAdvancement(PigmeeCraft.id("main/this_can_fly"));
        if (advancement != null) player.getAdvancements().award(advancement, "activate_wings");
        player.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER,
                player.getX(), player.getY() + 1, player.getZ(), 16, 0.4, 0.5, 0.4, 0.02);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 0.7F, 1.4F);
    }
}

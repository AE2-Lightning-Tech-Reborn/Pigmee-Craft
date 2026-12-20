package com.moakiee.pigmeecraft.event;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** The trial belongs to the dropped entity, so picking it up cannot bank fall progress. */
@EventBusSubscriber(modid = PigmeeCraft.MODID)
public final class PigmeeWingActivation {
    private static final String TRIAL = "pigmeecraft_wing_trial";

    private PigmeeWingActivation() {}

    /** Called for explicit relocations, including short teleports within the same dimension. */
    public static void onRelocated(Entity entity) {
        if (entity instanceof ItemEntity && !entity.level().isClientSide()) {
            var data = entity.getPersistentData();
            if (data.getCompound(TRIAL).isPresent() && !data.getCompoundOrEmpty(TRIAL).getBooleanOr("Complete", false)) {
                data.remove(TRIAL);
            }
        }
    }

    @SubscribeEvent
    public static void beforeItemTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ItemEntity item) || item.level().isClientSide()
                || !item.getPersistentData().getCompound(TRIAL).isPresent()) return;
        var trial = item.getPersistentData().getCompoundOrEmpty(TRIAL);
        if (!trial.getBooleanOr("Complete", false) && item.position().distanceToSqr(
                new Vec3(trial.getDoubleOr("X", 0D), trial.getDoubleOr("Y", 0D), trial.getDoubleOr("Z", 0D))) > 0.000001) {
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
                || item.getY() < item.level().getMaxY() + 1 - 1) return;

        var trial = new CompoundTag();
        trial.store("Player", net.minecraft.core.UUIDUtil.CODEC, player.getUUID());
        trial.putString("Dimension", item.level().dimension().identifier().toString());
        rememberPosition(trial, item);
        item.getPersistentData().put(TRIAL, trial);
        item.setThrower(player);
    }

    @SubscribeEvent
    public static void onItemTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ItemEntity item) || item.isRemoved()
                || !(item.level() instanceof ServerLevel level)
                || !item.getPersistentData().getCompound(TRIAL).isPresent()) return;

        var trial = item.getPersistentData().getCompoundOrEmpty(TRIAL);
        if (!trial.read("Player", net.minecraft.core.UUIDUtil.CODEC).isPresent()) {
            item.getPersistentData().remove(TRIAL);
            return;
        }
        if (trial.getBooleanOr("Complete", false)) {
            returnToThrower(item, level, trial.read("Player", net.minecraft.core.UUIDUtil.CODEC).orElseThrow());
            return;
        }
        var previous = new Vec3(trial.getDoubleOr("X", 0D), trial.getDoubleOr("Y", 0D), trial.getDoubleOr("Z", 0D));
        if (!item.getItem().is(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get())
                || !level.dimension().identifier().toString().equals(trial.getStringOr("Dimension", ""))
                || item.position().distanceToSqr(previous) > 64) {
            item.getPersistentData().remove(TRIAL);
            return;
        }
        // The top of the lowest bedrock block is minY + 1; no bedrock breaking is required.
        if (item.getY() <= level.getMinY() + 1.25) {
            item.setItem(item.getItem().transmuteCopy(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get()));
            trial.putBoolean("Complete", true);
            item.setNoGravity(true);
            item.setDeltaMovement(Vec3.ZERO);
            item.setPermanentlyInvulnerable(true);
            item.setNeverPickUp();
            item.setUnlimitedLifetime();
            // If the thrower is offline, keep the activated reward safe until it can be returned.
            returnToThrower(item, level, trial.read("Player", net.minecraft.core.UUIDUtil.CODEC).orElseThrow());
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
        var advancement = level.getServer().getAdvancements().get(PigmeeCraft.id("main/this_can_fly"));
        if (advancement != null) player.getAdvancements().award(advancement, "activate_wings");
        player.level().sendParticles(ParticleTypes.HAPPY_VILLAGER,
                player.getX(), player.getY() + 1, player.getZ(), 16, 0.4, 0.5, 0.4, 0.02);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 0.7F, 1.4F);
    }
}

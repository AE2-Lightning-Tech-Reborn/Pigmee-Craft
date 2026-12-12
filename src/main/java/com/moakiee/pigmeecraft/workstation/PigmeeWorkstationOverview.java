package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Builds per-owner workstation snapshots and executes overview panel actions authoritatively. */
public final class PigmeeWorkstationOverview {
    private PigmeeWorkstationOverview() {}

    public static void sendTo(ServerPlayer owner, boolean openScreen, Component notice) {
        var manager = PigmeeWorkstationRuntime.packetManager(owner);
        if (manager == null) return;
        deliver(owner, manager, openScreen, notice);
    }

    private static void deliver(ServerPlayer owner, PigmeeActorManager manager, boolean openScreen, Component notice) {
        if (owner.connection == null) return;
        PacketDistributor.sendToPlayer(owner, snapshot(owner, manager, openScreen, notice));
    }

    public static PigmeeOverviewPacket snapshot(
            ServerPlayer owner, PigmeeActorManager manager, boolean openScreen, Component notice) {
        List<PigmeeOverviewPacket.Entry> entries = new ArrayList<>();
        int activeOwned = 0;
        for (var record : manager.store.records.values()) {
            if (!record.owner.equals(owner.getUUID()) || PigmeeActorManager.confirmedControllerRollback(record)) {
                continue;
            }
            if (record.state != PigmeeActorStore.State.DEAD) {
                activeOwned++;
            }
            entries.add(describeEntry(owner, manager, record));
        }
        entries.sort(Comparator
                .comparingInt((PigmeeOverviewPacket.Entry e) -> stateOrder(e.state()))
                .thenComparing(PigmeeOverviewPacket.Entry::name)
                .thenComparing(e -> e.actorId().toString()));
        ItemStack heldRemote = heldRemote(owner);
        UUID bound = heldRemote == null ? null : PigmeeRemoteControlItem.bound(heldRemote);
        return new PigmeeOverviewPacket(
                entries,
                PigmeeCommonConfig.maxOwnedWorkstationActors(),
                activeOwned,
                PigmeeRemoteView.enabled(),
                heldRemote != null,
                bound,
                openScreen,
                notice == null ? Component.empty() : notice);
    }

    static void handleAction(ServerPlayer owner, PigmeeActorManager manager, PigmeeOverviewActionPacket packet) {
        if (owner.isFakePlayer()) return;
        switch (packet.action()) {
            case PigmeeOverviewActionPacket.OPEN -> deliver(owner, manager, true, Component.empty());
            case PigmeeOverviewActionPacket.REFRESH -> deliver(owner, manager, false, Component.empty());
            case PigmeeOverviewActionPacket.UNBIND -> {
                ItemStack remote = heldRemote(owner);
                if (remote == null) {
                    deliver(owner, manager, false, Component.translatable("gui.pigmeecraft.workstation_overview.need_remote"));
                    return;
                }
                PigmeeRemoteControlItem.unbind(remote);
                syncInventory(owner);
                deliver(owner, manager, false, Component.translatable("gui.pigmeecraft.workstation_overview.unbound_ok"));
            }
            case PigmeeOverviewActionPacket.BIND -> {
                UUID id = packet.actorId();
                if (id == null || !manager.ownedBy(id, owner.getUUID())) {
                    deliver(owner, manager, false, Component.translatable("gui.pigmeecraft.workstation_overview.not_owned"));
                    return;
                }
                ItemStack remote = heldRemote(owner);
                if (remote == null) {
                    deliver(owner, manager, false, Component.translatable("gui.pigmeecraft.workstation_overview.need_remote"));
                    return;
                }
                PigmeeRemoteControlItem.bindOwned(remote, id);
                syncInventory(owner);
                deliver(owner, manager, false, Component.translatable("gui.pigmeecraft.workstation_overview.bound_ok", shortId(id)));
            }
            case PigmeeOverviewActionPacket.CONTROL -> {
                UUID id = packet.actorId();
                if (id == null || !manager.ownedBy(id, owner.getUUID())) {
                    deliver(owner, manager, false, Component.translatable("gui.pigmeecraft.workstation_overview.not_owned"));
                    return;
                }
                ItemStack remote = heldRemote(owner);
                if (remote == null) {
                    deliver(owner, manager, false, Component.translatable("gui.pigmeecraft.workstation_overview.need_remote"));
                    return;
                }
                UUID previous = PigmeeRemoteControlItem.bound(remote);
                try {
                    if (!id.equals(previous)) {
                        PigmeeRemoteControlItem.bindOwned(remote, id);
                        syncInventory(owner);
                    }
                    var lease = manager.controls().acquire(owner, id);
                    manager.controls().open(lease);
                } catch (IllegalStateException failure) {
                    if (!id.equals(previous) && id.equals(PigmeeRemoteControlItem.bound(remote))) {
                        if (previous == null) PigmeeRemoteControlItem.unbind(remote);
                        else PigmeeRemoteControlItem.bindOwned(remote, previous);
                        syncInventory(owner);
                    }
                    deliver(owner, manager, false, PigmeeWorkstationFailure.message(failure));
                }
            }
            case PigmeeOverviewActionPacket.PARK, PigmeeOverviewActionPacket.WAKE -> {
                UUID id = packet.actorId();
                if (id == null || !manager.ownedBy(id, owner.getUUID())) {
                    deliver(owner, manager, false, Component.translatable("gui.pigmeecraft.workstation_overview.not_owned"));
                    return;
                }
                try {
                    boolean wake = packet.action() == PigmeeOverviewActionPacket.WAKE;
                    var state = manager.store.records.get(id).state;
                    if (state != PigmeeActorStore.State.ACTIVE && state != PigmeeActorStore.State.DORMANT) {
                        deliver(owner, manager, false, Component.translatable("gui.pigmeecraft.workstation_overview.state_updated"));
                        return;
                    }
                    if (wake && state == PigmeeActorStore.State.DORMANT) manager.activate(id);
                    if (!wake && state == PigmeeActorStore.State.ACTIVE) manager.deactivate(id);
                    deliver(owner, manager, false, Component.translatable(wake
                            ? "gui.pigmeecraft.workstation_overview.awake"
                            : "gui.pigmeecraft.workstation_overview.parked", shortId(id)));
                } catch (IllegalStateException failure) {
                    deliver(owner, manager, false, PigmeeWorkstationFailure.message(failure));
                }
            }
            case PigmeeOverviewActionPacket.STOP_AI -> {
                UUID id = packet.actorId();
                if (id == null || !manager.ownedBy(id, owner.getUUID())) {
                    deliver(owner, manager, false, Component.translatable("gui.pigmeecraft.workstation_overview.not_owned"));
                    return;
                }
                boolean stopped = manager.commands().revoke(id);
                deliver(owner, manager, false, Component.translatable(stopped
                        ? "gui.pigmeecraft.workstation_overview.ai_stopped"
                        : "gui.pigmeecraft.workstation_overview.ai_idle"));
            }
            case PigmeeOverviewActionPacket.RECOVER -> {
                UUID id = packet.actorId();
                if (id == null || !manager.ownedBy(id, owner.getUUID())) {
                    deliver(owner, manager, false, Component.translatable("gui.pigmeecraft.workstation_overview.not_owned"));
                    return;
                }
                try {
                    var recovery = manager.recoverDeathInventory(owner, id);
                    deliver(owner, manager, false, Component.translatable("message.pigmeecraft.pigmee_recovered",
                            recovery.received(), recovery.remaining()));
                } catch (IllegalStateException failure) {
                    deliver(owner, manager, false, PigmeeWorkstationFailure.message(failure));
                }
            }
            default -> { }
        }
    }

    private static PigmeeOverviewPacket.Entry describeEntry(
            ServerPlayer owner, PigmeeActorManager manager, PigmeeActorStore.Record record) {
        UUID id = record.id;
        var actor = manager.active(id);
        var data = record.playerData;
        Component name = actor == null
                ? Component.literal("[Pigmee_" + id.toString().substring(0, 6) + "]")
                : (actor.getCustomName() == null ? actor.getDisplayName() : actor.getCustomName());
        if (actor == null && data.contains("CustomName", Tag.TAG_STRING)) {
            var saved = Component.Serializer.fromJson(data.getString("CustomName"), manager.server().registryAccess());
            if (saved != null) name = saved;
        }
        String dimension;
        int bx = 0, by = 0, bz = 0;
        float health, maxHealth = 20.0F;
        if (record.state == PigmeeActorStore.State.DEAD && record.death != null) {
            dimension = record.death.dimension().toString();
            BlockPos bp = BlockPos.containing(record.death.exactPosition());
            bx = bp.getX(); by = bp.getY(); bz = bp.getZ();
            health = 0.0F;
        } else if (actor != null) {
            dimension = actor.level().dimension().location().toString();
            BlockPos bp = actor.blockPosition();
            bx = bp.getX(); by = bp.getY(); bz = bp.getZ();
            health = actor.getHealth();
            maxHealth = Math.max(1.0F, actor.getMaxHealth());
        } else {
            dimension = data.getString("Dimension");
            var pos = data.getList("Pos", Tag.TAG_DOUBLE);
            if (pos.size() == 3) {
                BlockPos bp = BlockPos.containing(pos.getDouble(0), pos.getDouble(1), pos.getDouble(2));
                bx = bp.getX(); by = bp.getY(); bz = bp.getZ();
            }
            health = Math.max(0.0F, data.getFloat("Health"));
        }
        int controlMode = PigmeeOverviewPacket.CONTROL_NONE;
        if (manager.controls().controlsActor(id)) {
            controlMode = PigmeeOverviewPacket.CONTROL_MANUAL;
        } else if (manager.commands().controlsActor(id)) {
            controlMode = PigmeeOverviewPacket.CONTROL_AI;
        }
        boolean recoverable = PigmeeDeathRecovery.hasRemaining(owner, record);
        String detail = "";
        if (record.death != null && record.death.reason() != null) {
            detail = record.death.reason().getString();
        }
        return new PigmeeOverviewPacket.Entry(
                id,
                record.variant.ordinal(),
                record.state.name(),
                truncate(name.getString(), 64),
                truncate(dimension, 128),
                bx, by, bz,
                health, maxHealth,
                controlMode,
                recoverable,
                truncate(detail, 128));
    }

    private static ItemStack heldRemote(ServerPlayer owner) {
        ItemStack main = owner.getItemInHand(InteractionHand.MAIN_HAND);
        if (main.getItem() instanceof PigmeeRemoteControlItem) return main;
        ItemStack off = owner.getItemInHand(InteractionHand.OFF_HAND);
        if (off.getItem() instanceof PigmeeRemoteControlItem) return off;
        return null;
    }

    private static void syncInventory(ServerPlayer owner) {
        owner.getInventory().setChanged();
        owner.containerMenu.broadcastChanges();
    }

    private static int stateOrder(String state) {
        return switch (state) {
            case "ACTIVE" -> 0;
            case "DORMANT" -> 1;
            case "CARRIED" -> 2;
            case "QUARANTINED" -> 3;
            case "DEAD" -> 4;
            default -> 5;
        };
    }

    private static String shortId(UUID id) {
        return id.toString().substring(0, 8);
    }

    private static String truncate(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }
}

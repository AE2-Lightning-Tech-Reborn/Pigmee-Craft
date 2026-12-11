package com.moakiee.pigmeecraft.workstation;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

/** Pays retained items from an immutable death snapshot using receipts in the recipient's playerdata. */
public final class PigmeeDeathRecovery {
    private static final String RECEIPTS = "PigmeeDeathClaims";
    private static final String PLAYER_DATA = "ForgeData";
    private static final String CAPS_KEY = "ForgeCaps";
    private static final String REVISION = "Revision";

    record Result(long received, long remaining) { }

    private PigmeeDeathRecovery() { }

    static boolean hasRemaining(ServerPlayer owner, PigmeeActorStore.Record record) {
        if (record == null || record.state != PigmeeActorStore.State.DEAD || record.death == null) return false;
        var stacks = retainedStacks(record.playerData);
        if (stacks.isEmpty()) return false;
        var persisted = owner.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        var claimed = persisted.getCompound(RECEIPTS).getCompound(record.death.eventId().toString());
        for (var entry : stacks.entrySet()) {
            int paid = claimed.getInt(entry.getKey());
            if (paid >= 0 && entry.getValue().getCount() > paid) return true;
        }
        return false;
    }

    static Result claim(ServerPlayer owner, PigmeeActorStore.Record record, Runnable verifyOwner) {
        var stacks = retainedStacks(record.playerData);
        var snapshot = owner.saveWithoutId(new CompoundTag());
        var next = new Inventory(owner);
        next.load(snapshot.getList("Inventory", Tag.TAG_COMPOUND));
        var data = snapshot.getCompound(PLAYER_DATA);
        var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        var claims = compound(persisted, RECEIPTS);
        var event = record.death.eventId().toString();
        var claimed = compound(claims, event);
        long received = 0;
        long remaining = 0;
        for (var entry : stacks.entrySet()) {
            var source = entry.getValue();
            var paid = claimed.getInt(entry.getKey());
            if (paid < 0 || paid > source.getCount()
                    || (claimed.contains(entry.getKey()) && !claimed.contains(entry.getKey(), Tag.TAG_INT))) {
                throw new IllegalStateException("Malformed Pigmee recovery receipt");
            }
            int available = source.getCount() - paid;
            if (available == 0) continue;
            int left = insert(next, source, available);
            if (available != left) claimed.putInt(entry.getKey(), paid + available - left);
            received += available - left;
            remaining += left;
        }
        if (received == 0) return new Result(0, remaining);

        // The inventory and its debit share a single atomic playerdata replacement.
        // World autosaves may commit independently while the death snapshot remains immutable.
        claims.put(event, claimed);
        claims.putLong(REVISION, Math.incrementExact(claims.getLong(REVISION)));
        persisted.put(RECEIPTS, claims);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
        snapshot.put(PLAYER_DATA, data);
        snapshot.put("Inventory", next.save(new ListTag()));
        verifyOwner.run();
        var dir = owner.server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        try {
            Files.createDirectories(dir);
            // Vanilla can recover a corrupt primary from .dat_old. Install the matching backup
            // first, while the old primary and live inventory still agree.
            atomicWriteNbt(dir.resolve(owner.getStringUUID() + ".dat_old"), snapshot);
            atomicWriteNbt(dir.resolve(owner.getStringUUID() + ".dat"), snapshot);
        } catch (IOException failure) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not commit Pigmee death claim for {}", owner.getUUID(), failure);
            throw new IllegalStateException("The player inventory could not be saved. Retry Pigmee recovery after the save is available.", failure);
        }
        for (int slot = 0; slot < next.items.size(); slot++) {
            var stack = next.items.get(slot);
            if (!ItemStack.matches(stack, owner.getInventory().getItem(slot))) owner.getInventory().setItem(slot, stack);
        }
        owner.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        owner.getInventory().setChanged();
        owner.containerMenu.broadcastChanges();
        return new Result(received, remaining);
    }

    private static void atomicWriteNbt(Path target, CompoundTag tag) throws IOException {
        Path temp = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
        try {
            NbtIo.writeCompressed(tag, temp.toFile());
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** The integrated host normally prefers level.dat, which can predate a completed claim. */
    public static CompoundTag selectHostSnapshot(ServerPlayer owner, CompoundTag embedded) {
        if (embedded == null || !owner.server.isSingleplayerOwner(owner.getGameProfile())) return embedded;
        var dir = owner.server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        for (String suffix : new String[] {".dat", ".dat_old"}) {
            var path = dir.resolve(owner.getStringUUID() + suffix);
            if (!Files.isRegularFile(path)) continue;
            try (var input = Files.newInputStream(path)) {
                var playerData = NbtIo.readCompressed(input);
                // Delegate any selected playerdata to the normal loader and data fixer.
                if (revision(playerData) > revision(embedded)) return null;
                break;
            } catch (IOException | RuntimeException unreadable) {
                // Follow the native primary-then-backup ordering.
            }
        }
        // Entity.load retains the persistent-data compound. Keep the embedded save independent of the live host.
        return embedded.copy();
    }

    private static long revision(CompoundTag snapshot) {
        return snapshot.getCompound(PLAYER_DATA).getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(RECEIPTS).getLong(REVISION);
    }

    private static CompoundTag compound(CompoundTag parent, String key) {
        if (parent.contains(key) && !parent.contains(key, Tag.TAG_COMPOUND)) {
            throw new IllegalStateException("Malformed Pigmee recovery receipt");
        }
        return parent.getCompound(key);
    }

    private static int insert(Inventory inventory, ItemStack source, int remaining) {
        int maxStack = Math.min(inventory.getMaxStackSize(), source.getMaxStackSize());
        for (var target : inventory.items) {
            if (remaining == 0) break;
            if (target.isEmpty() || !ItemStack.isSameItemSameTags(source, target)) continue;
            int count = Math.min(remaining, Math.max(0, maxStack - target.getCount()));
            target.grow(count);
            remaining -= count;
        }
        for (int slot = 0; slot < inventory.items.size() && remaining > 0; slot++) {
            if (!inventory.items.get(slot).isEmpty()) continue;
            int count = Math.min(remaining, maxStack);
            inventory.setItem(slot, source.copyWithCount(count));
            remaining -= count;
        }
        return remaining;
    }

    private static Map<String, ItemStack> retainedStacks(CompoundTag player) {
        Map<String, ItemStack> stacks = new LinkedHashMap<>();
        for (String inventory : new String[] {"Inventory", "EnderItems"}) {
            for (Tag value : player.getList(inventory, Tag.TAG_COMPOUND)) {
                var item = (CompoundTag) value;
                add(stacks, inventory + "/" + (item.getByte("Slot") & 255), item);
            }
        }
        var curios = player.getCompound(CAPS_KEY).getCompound("curios:inventory");
        for (Tag value : curios.getList("Curios", Tag.TAG_COMPOUND)) {
            var slot = (CompoundTag) value;
            var handler = slot.getCompound("StacksHandler");
            for (String kind : new String[] {"Stacks", "Cosmetics"}) {
                for (Tag row : handler.getCompound(kind).getList("Items", Tag.TAG_COMPOUND)) {
                    var item = (CompoundTag) row;
                    add(stacks, "Curios/" + kind + "/" + slot.getString("Identifier") + "/" + item.getInt("Slot"), item);
                }
            }
        }
        return stacks;
    }

    private static void add(Map<String, ItemStack> stacks, String key, CompoundTag item) {
        var stack = ItemStack.of(item);
        if (!stack.isEmpty() && stacks.putIfAbsent(key, stack) != null) {
            throw new IllegalStateException("Duplicate Pigmee recovery slot");
        }
    }
}

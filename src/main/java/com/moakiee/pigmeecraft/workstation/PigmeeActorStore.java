package com.moakiee.pigmeecraft.workstation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** One authoritative save file; bodies are never restored from vanilla playerdata. */
final class PigmeeActorStore extends SavedData {
    static final String KEY = "pigmeecraft_pigmee_p0";
    static final net.minecraft.world.level.saveddata.SavedDataType<PigmeeActorStore> TYPE = new net.minecraft.world.level.saveddata.SavedDataType<>(net.minecraft.resources.Identifier.withDefaultNamespace(KEY), level -> com.moakiee.pigmeecraft.util.PigmeeValueIo.loadLegacySavedData(level, KEY, PigmeeActorStore::new, PigmeeActorStore::load), level -> CompoundTag.CODEC.xmap(tag -> load(tag, level.registryAccess()), store -> store.save(new CompoundTag(), level.registryAccess())));
    enum State { ACTIVE, DORMANT, DEAD, QUARANTINED }

    static final class Record {
        final UUID id;
        final UUID owner;
        final PigmeeVariant variant;
        CompoundTag origin;
        PigmeeDeathRecord death;
        String ownerName = "";
        State state;
        CompoundTag playerData;
        String diagnostic = "";

        Record(UUID id, UUID owner, PigmeeVariant variant, State state, CompoundTag playerData) {
            this.id = id;
            this.owner = owner;
            this.variant = variant;
            this.state = state;
            this.playerData = playerData;
        }
    }

    final Map<UUID, Record> records = new LinkedHashMap<>();
    final Map<UUID, PigmeeServerPlayer> live = new LinkedHashMap<>();
    private CompoundTag unreadable;
    boolean cleanShutdown;

    boolean writable() { return unreadable == null; }

    private static PigmeeActorStore load(CompoundTag tag, HolderLookup.Provider registries) {
        PigmeeActorStore store = new PigmeeActorStore();
        try {
            if (tag.getIntOr("Schema", 0) < 1 || tag.getIntOr("Schema", 0) > 3) throw new IllegalArgumentException("unsupported schema");
            if (!tag.getByte("CleanShutdown").isPresent()) throw new IllegalArgumentException("missing shutdown state");
            ListTag actorRows = requireList(tag, "Actors", Tag.TAG_COMPOUND);
            if (actorRows.size() > 8) throw new IllegalArgumentException("unsupported actor count");
            for (Tag entry : actorRows) {
                CompoundTag row = (CompoundTag) entry;
                UUID id = row.read("Id", net.minecraft.core.UUIDUtil.CODEC).orElseThrow();
                UUID owner = row.read("Owner", net.minecraft.core.UUIDUtil.CODEC).orElseThrow();
                if (id.equals(owner)) throw new IllegalArgumentException("owner identity reused");
                Record record = new Record(id, owner, tag.getIntOr("Schema", 0) == 1 ? PigmeeVariant.NORMAL : PigmeeVariant.valueOf(row.getStringOr("Variant", "")),
                        State.valueOf(row.getStringOr("State", "")), row.getCompoundOrEmpty("Player").copy());
                validatePlayerData(record.playerData, registries);
                if (!record.playerData.read("UUID", net.minecraft.core.UUIDUtil.CODEC).isPresent() || !id.equals(record.playerData.read("UUID", net.minecraft.core.UUIDUtil.CODEC).orElseThrow())) {
                    throw new IllegalArgumentException("player identity mismatch");
                }
                record.diagnostic = row.getStringOr("Diagnostic", "");
                record.ownerName = row.getStringOr("OwnerName", "");
                if (row.contains("Death")) {
                    if (!row.getCompound("Death").isPresent()) throw new IllegalArgumentException("Malformed death record");
                    record.death = PigmeeDeathRecord.load(row.getCompoundOrEmpty("Death"), registries);
                    if (record.state != State.DEAD || !record.death.actorId().equals(id)
                            || !record.death.ownerId().equals(owner) || record.death.variant() != record.variant) {
                        throw new IllegalArgumentException("Death record identity/state mismatch");
                    }
                }
                if (row.getCompound("Origin").isPresent()) record.origin = row.getCompoundOrEmpty("Origin").copy();
                if (record.state == State.ACTIVE && !tag.getBooleanOr("CleanShutdown", false)) {
                    record.state = State.QUARANTINED;
                    record.diagnostic = "Unclean shutdown: inspect world and inventory before administrator recovery";
                }
                if (store.records.putIfAbsent(id, record) != null) throw new IllegalArgumentException("duplicate identity");
            }
        } catch (RuntimeException malformed) {
            // Preserve the entire original payload; never silently replace a corrupt store.
            store.records.clear();
            store.unreadable = tag.copy();
        }
        return store;
    }

    private static ListTag requireList(CompoundTag tag, String key, int elementType) {
        if (!(tag.get(key) instanceof ListTag list) || !list.isEmpty() && list.stream().anyMatch(value -> value.getId() != elementType)) {
            throw new IllegalArgumentException("malformed list " + key);
        }
        return list;
    }

    private static void validatePlayerData(CompoundTag player, HolderLookup.Provider registries) {
        if (!player.getString("Dimension").isPresent()
                || net.minecraft.resources.Identifier.tryParse(player.getStringOr("Dimension", "")) == null) {
            throw new IllegalArgumentException("missing or invalid dimension");
        }
        ListTag pos = requireList(player, "Pos", Tag.TAG_DOUBLE);
        ListTag motion = requireList(player, "Motion", Tag.TAG_DOUBLE);
        ListTag rotation = requireList(player, "Rotation", Tag.TAG_FLOAT);
        if (pos.size() != 3 || motion.size() != 3 || rotation.size() != 2) throw new IllegalArgumentException("malformed pose");
        for (int i = 0; i < 3; i++) if (!Double.isFinite(pos.getDoubleOr(i, 0D)) || !Double.isFinite(motion.getDoubleOr(i, 0D))) throw new IllegalArgumentException("non-finite pose");
        for (int i = 0; i < 2; i++) if (!Float.isFinite(rotation.getFloatOr(i, 0F))) throw new IllegalArgumentException("non-finite rotation");
        for (String inventory : new String[] {"Inventory", "EnderItems"}) {
            java.util.Set<Integer> slots = new java.util.HashSet<>();
            for (Tag item : requireList(player, inventory, Tag.TAG_COMPOUND)) {
                CompoundTag stack = (CompoundTag) item;
                int slot = stack.getByteOr("Slot", (byte) 0) & 255;
                boolean validSlot = inventory.equals("EnderItems") ? slot < 27
                        : slot < 36 || slot >= 100 && slot <= 103 || slot == 150;
                if (!stack.getByte("Slot").isPresent() || !validSlot || !slots.add(slot)) {
                    throw new IllegalArgumentException("invalid or duplicate inventory slot");
                }
                if (net.minecraft.world.item.ItemStack.CODEC.parse(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), item).result().isEmpty()) {
                    throw new IllegalArgumentException("unreadable stack in " + inventory);
                }
            }
        }
    }

    void snapshot(Record record, PigmeeServerPlayer player) {
        record.playerData = com.moakiee.pigmeecraft.util.PigmeeValueIo.saveEntity(player);
        setDirty();
    }

    @Override
    public boolean isDirty() {
        return super.isDirty() || !live.isEmpty();
    }

    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (unreadable != null) return unreadable.copy();
        // Serialize on world save, not every tick. Snapshots cannot be spent as inventories.
        live.forEach((id, player) -> snapshot(records.get(id), player));
        tag.putInt("Schema", 3);
        tag.putBoolean("CleanShutdown", cleanShutdown);
        ListTag actors = new ListTag();
        for (Record record : records.values()) {
            CompoundTag row = new CompoundTag();
            row.store("Id", net.minecraft.core.UUIDUtil.CODEC, record.id);
            row.store("Owner", net.minecraft.core.UUIDUtil.CODEC, record.owner);
            row.putString("OwnerName", record.ownerName);
            if (record.death != null) row.put("Death", record.death.save(registries));
            row.putString("Variant", record.variant.name());
            if (record.origin != null) row.put("Origin", record.origin.copy());
            row.putString("State", record.state.name());
            row.putString("Diagnostic", record.diagnostic);
            row.put("Player", record.playerData.copy());
            actors.add(row);
        }
        tag.put("Actors", actors);
        return tag;
    }
}

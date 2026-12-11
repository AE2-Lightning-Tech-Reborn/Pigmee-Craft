package com.moakiee.pigmeecraft.workstation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** One authoritative save file; bodies are never restored from vanilla playerdata. */
final class PigmeeActorStore extends SavedData {
    static final String KEY = "pigmeecraft_pigmee_p0";
    static final int MAX_RECORDS = 4096;
    static final int SCHEMA = 5;
    static final Factory<PigmeeActorStore> FACTORY = new Factory<>(PigmeeActorStore::new, PigmeeActorStore::load);
    enum State { ACTIVE, DORMANT, CARRIED, DEAD, QUARANTINED }

    static final class Record {
        final UUID id;
        final UUID owner;
        final PigmeeVariant variant;
        CompoundTag origin;
        UUID carrierToken;
        PigmeeDeathRecord death;
        String ownerName = "";
        State state;
        CompoundTag playerData;
        String diagnostic = "";
        long idleSince;
        boolean deathSaved;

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
            int schema = tag.getInt("Schema");
            if (schema < 1 || schema > SCHEMA) throw new IllegalArgumentException("unsupported schema");
            if (!tag.contains("CleanShutdown", Tag.TAG_BYTE)) throw new IllegalArgumentException("missing shutdown state");
            ListTag actorRows = requireList(tag, "Actors", Tag.TAG_COMPOUND);
            if (actorRows.size() > (schema < 4 ? 8 : MAX_RECORDS)) throw new IllegalArgumentException("unsupported actor count");
            for (Tag entry : actorRows) {
                CompoundTag row = (CompoundTag) entry;
                UUID id = row.getUUID("Id");
                UUID owner = row.getUUID("Owner");
                if (id.equals(owner)) throw new IllegalArgumentException("owner identity reused");
                Record record = new Record(id, owner, schema == 1 ? PigmeeVariant.NORMAL : PigmeeVariant.valueOf(row.getString("Variant")),
                        State.valueOf(row.getString("State")), row.getCompound("Player").copy());
                validatePlayerData(record.playerData, registries);
                if (!record.playerData.hasUUID("UUID") || !id.equals(record.playerData.getUUID("UUID"))) {
                    throw new IllegalArgumentException("player identity mismatch");
                }
                record.diagnostic = row.getString("Diagnostic");
                record.ownerName = row.getString("OwnerName");
                if (row.contains("Carrier")) {
                    if (schema < 5 || !row.hasUUID("Carrier")
                            || record.state != State.CARRIED && record.state != State.QUARANTINED) {
                        throw new IllegalArgumentException("invalid carrier state");
                    }
                    record.carrierToken = row.getUUID("Carrier");
                } else if (record.state == State.CARRIED) {
                    throw new IllegalArgumentException("missing carrier token");
                }
                if (row.contains("Death")) {
                    if (!row.contains("Death", Tag.TAG_COMPOUND)) throw new IllegalArgumentException("Malformed death record");
                    record.death = PigmeeDeathRecord.load(row.getCompound("Death"), registries);
                    if (record.state != State.DEAD || !record.death.actorId().equals(id)
                            || !record.death.ownerId().equals(owner) || record.death.variant() != record.variant) {
                        throw new IllegalArgumentException("Death record identity/state mismatch");
                    }
                    record.deathSaved = true;
                }
                if (row.contains("Origin")) {
                    if (!row.contains("Origin", Tag.TAG_COMPOUND)) throw new IllegalArgumentException("malformed activation origin");
                    var origin = row.getCompound("Origin");
                    if (!origin.contains("Dimension", Tag.TAG_STRING)
                            || net.minecraft.resources.ResourceLocation.tryParse(origin.getString("Dimension")) == null
                            || !origin.contains("Pos", Tag.TAG_LONG) || !origin.contains("Block", Tag.TAG_STRING)
                            || !record.variant.blockId().toString().equals(origin.getString("Block"))
                            || !origin.contains("BlockEntity", Tag.TAG_COMPOUND)) throw new IllegalArgumentException("incomplete activation origin");
                    String sourceKey = com.moakiee.pigmeecraft.blockentity.FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID;
                    if (origin.getCompound("BlockEntity").contains(sourceKey) && !origin.getCompound("BlockEntity").hasUUID(sourceKey)) throw new IllegalArgumentException("malformed activation source identity");
                    if ((origin.contains("Controller") || origin.contains("ControllerCommitted") || origin.contains("ControllerCost")
                            || origin.contains("ControllerRolledBack")) && (!origin.contains("Controller", Tag.TAG_COMPOUND)
                            || !origin.contains("ControllerCommitted", Tag.TAG_BYTE)
                            || !origin.contains("ControllerCost", Tag.TAG_INT)
                            || origin.getInt("ControllerCost") < 0 || origin.getInt("ControllerCost") > 1
                            || origin.contains("ControllerRolledBack") && (!origin.contains("ControllerRolledBack", Tag.TAG_BYTE)
                                || origin.getBoolean("ControllerRolledBack") && (origin.getBoolean("ControllerCommitted")
                                    || record.state != State.QUARANTINED)))) {
                        throw new IllegalArgumentException("malformed controller conversion receipt");
                    }
                    record.origin = origin.copy();
                }
                if (record.state == State.ACTIVE && !tag.getBoolean("CleanShutdown")) {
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
        if (!(tag.get(key) instanceof ListTag list) || !list.isEmpty() && list.getElementType() != elementType) {
            throw new IllegalArgumentException("malformed list " + key);
        }
        return list;
    }

    private static void validatePlayerData(CompoundTag player, HolderLookup.Provider registries) {
        if (!player.contains("Dimension", Tag.TAG_STRING)
                || net.minecraft.resources.ResourceLocation.tryParse(player.getString("Dimension")) == null) {
            throw new IllegalArgumentException("missing or invalid dimension");
        }
        ListTag pos = requireList(player, "Pos", Tag.TAG_DOUBLE);
        ListTag motion = requireList(player, "Motion", Tag.TAG_DOUBLE);
        ListTag rotation = requireList(player, "Rotation", Tag.TAG_FLOAT);
        if (pos.size() != 3 || motion.size() != 3 || rotation.size() != 2) throw new IllegalArgumentException("malformed pose");
        for (int i = 0; i < 3; i++) if (!Double.isFinite(pos.getDouble(i)) || !Double.isFinite(motion.getDouble(i))) throw new IllegalArgumentException("non-finite pose");
        if (Math.abs(pos.getDouble(0)) > 30_000_000 || Math.abs(pos.getDouble(2)) > 30_000_000
                || Math.abs(pos.getDouble(1)) > 20_000_000) throw new IllegalArgumentException("position outside native world bounds");
        for (int i = 0; i < 2; i++) if (!Float.isFinite(rotation.getFloat(i))) throw new IllegalArgumentException("non-finite rotation");
        for (String inventory : new String[] {"Inventory", "EnderItems"}) {
            java.util.Set<Integer> slots = new java.util.HashSet<>();
            for (Tag item : requireList(player, inventory, Tag.TAG_COMPOUND)) {
                CompoundTag stack = (CompoundTag) item;
                int slot = stack.getByte("Slot") & 255;
                boolean validSlot = inventory.equals("EnderItems") ? slot < 27
                        : slot < 36 || slot >= 100 && slot <= 103 || slot == 150;
                if (!stack.contains("Slot", Tag.TAG_BYTE) || !validSlot || !slots.add(slot)) {
                    throw new IllegalArgumentException("invalid or duplicate inventory slot");
                }
                if (net.minecraft.world.item.ItemStack.parse(registries, item).isEmpty()) {
                    throw new IllegalArgumentException("unreadable stack in " + inventory);
                }
            }
        }
    }

    CompoundTag activationData(Record record) {
        var playerData = record.playerData.copy();
        var attachments = playerData.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        for (String key : List.copyOf(attachments.getAllKeys())) {
            if (!availableAttachment(key)) attachments.remove(key);
        }
        return playerData;
    }

    private static boolean availableAttachment(String key) {
        var id = ResourceLocation.tryParse(key);
        return id != null && NeoForgeRegistries.ATTACHMENT_TYPES.containsKey(id);
    }

    void snapshot(Record record, PigmeeServerPlayer player) {
        var next = player.saveWithoutId(new CompoundTag());
        var savedAttachments = record.playerData.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        var liveAttachments = next.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        for (String key : savedAttachments.getAllKeys()) {
            if (!availableAttachment(key)) liveAttachments.put(key, savedAttachments.get(key).copy());
        }
        if (!liveAttachments.isEmpty()) next.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, liveAttachments);
        record.playerData = next;
        setDirty();
    }

    @Override
    public boolean isDirty() {
        return super.isDirty() || !live.isEmpty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (unreadable != null) return unreadable.copy();
        // Serialize on world save, not every tick. Snapshots cannot be spent as inventories.
        live.forEach((id, player) -> snapshot(records.get(id), player));
        tag.putInt("Schema", SCHEMA);
        tag.putBoolean("CleanShutdown", cleanShutdown);
        ListTag actors = new ListTag();
        for (Record record : records.values()) {
            CompoundTag row = new CompoundTag();
            row.putUUID("Id", record.id);
            row.putUUID("Owner", record.owner);
            row.putString("OwnerName", record.ownerName);
            if (record.death != null) row.put("Death", record.death.save(registries));
            row.putString("Variant", record.variant.name());
            if (record.origin != null) row.put("Origin", record.origin.copy());
            if (record.carrierToken != null) row.putUUID("Carrier", record.carrierToken);
            row.putString("State", record.state.name());
            row.putString("Diagnostic", record.diagnostic);
            row.put("Player", record.playerData.copy());
            actors.add(row);
        }
        tag.put("Actors", actors);
        return tag;
    }
}

package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Bounded diagnostic history. Saved states never become executable jobs after loading. */
final class PigmeeTaskStore extends SavedData {
    static final String KEY = "pigmeecraft_workstation_tasks";
    static final int CAPACITY = 1024, PER_ACTOR = 8, MAX_JSON = 8192;
    static final Factory<PigmeeTaskStore> FACTORY = new Factory<>(PigmeeTaskStore::new, PigmeeTaskStore::load);
    private record Entry(UUID actor, JsonObject snapshot, boolean restored) {}
    private final LinkedHashMap<UUID, Entry> tasks = new LinkedHashMap<>();
    private CompoundTag unreadable;
    void record(UUID actor, JsonObject snapshot) {
        if (unreadable != null || !snapshot.has("task_id")) return;
        UUID task = UUID.fromString(PigmeeCommandDispatcher.text(snapshot, "task_id")); var data = snapshot.deepCopy(); var previous = tasks.get(task);
        if (previous != null && !previous.actor.equals(actor)) throw new IllegalArgumentException("task identity conflict");
        if (previous != null) for (String field : new String[]{"origin_server_id", "controller_id", "control_source"}) if (previous.snapshot.has(field)) data.add(field, previous.snapshot.get(field));
        if (previous != null) for (String field : new String[]{"crafting_id", "submitted"}) if (!data.has(field) && previous.snapshot.has(field)) data.add(field, previous.snapshot.get(field));
        if (data.toString().length() > MAX_JSON) {
            var brief = new JsonObject();
            for (String field : new String[]{"task_id", "status", "kind", "elapsed_ticks", "budget_ticks", "completed_steps", "submitted", "crafting_id", "origin_server_id", "controller_id", "control_source"}) if (data.has(field)) brief.add(field, data.get(field));
            if (data.has("details") && data.get("details").isJsonObject()) { var details = new JsonObject(); data.getAsJsonObject("details").entrySet().forEach(entry -> { if (entry.getValue().isJsonPrimitive() && entry.getValue().toString().length() <= 256) details.add(entry.getKey(), entry.getValue()); }); brief.add("details", details); }
            brief.addProperty("diagnostic_truncated", true); data = brief;
        }
        if (previous != null && previous.snapshot.equals(data)) return;
        if (previous == null) {
            if (tasks.values().stream().filter(entry -> entry.actor.equals(actor)).count() >= PER_ACTOR) tasks.remove(oldest(actor));
            if (tasks.size() >= CAPACITY) tasks.remove(tasks.keySet().iterator().next());
        }
        tasks.put(task, new Entry(actor, data, false)); setDirty();
    }
    private UUID oldest(UUID actor) { return tasks.entrySet().stream().filter(entry -> entry.getValue().actor.equals(actor)).findFirst().orElseThrow().getKey(); }
    JsonObject query(UUID actor, UUID task) {
        var entry = tasks.get(task); if (entry == null || !entry.actor.equals(actor)) return null;
        var result = entry.snapshot.deepCopy(); result.addProperty("restored_diagnostic", entry.restored); return result;
    }
    UUID actorFor(UUID task) { var entry = tasks.get(task); return entry == null ? null : entry.actor; }
    void forget(UUID actor, UUID task) { var entry = tasks.get(task); if (entry != null && entry.actor.equals(actor)) { tasks.remove(task); setDirty(); } }
    static PigmeeTaskStore load(CompoundTag tag, HolderLookup.Provider registries) {
        var store = new PigmeeTaskStore();
        try {
            if (tag.getInt("Schema") != 1 || !tag.contains("Tasks", Tag.TAG_LIST)) throw new IllegalArgumentException("task schema");
            var rows = (ListTag) tag.get("Tasks"); if (!rows.isEmpty() && rows.getElementType() != Tag.TAG_COMPOUND || rows.size() > CAPACITY) throw new IllegalArgumentException("task capacity");
            var counts = new java.util.HashMap<UUID, Integer>();
            for (var value : rows) {
                var row = (CompoundTag) value; var actor = row.getUUID("Actor"); String json = row.getString("Snapshot"); if (json.length() > MAX_JSON) throw new IllegalArgumentException("task size");
                if (counts.merge(actor, 1, Integer::sum) > PER_ACTOR) throw new IllegalArgumentException("actor task capacity");
                var data = PigmeeHttpEndpoint.parse(json); var id = UUID.fromString(PigmeeCommandDispatcher.text(data, "task_id")); String status = PigmeeCommandDispatcher.text(data, "status");
                if (Set.of("RUNNING", "ACCEPTED", "PLANNING", "PLANNED").contains(status)) { data.addProperty("saved_status", status); data.addProperty("status", "INTERRUPTED"); }
                if (store.tasks.putIfAbsent(id, new Entry(actor, data, true)) != null) throw new IllegalArgumentException("duplicate task");
            }
        } catch (RuntimeException invalid) { store.tasks.clear(); store.unreadable = tag.copy(); }
        return store;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (unreadable != null) return unreadable.copy(); tag.putInt("Schema", 1); var rows = new ListTag();
        for (var entry : tasks.values()) { var row = new CompoundTag(); row.putUUID("Actor", entry.actor); row.putString("Snapshot", entry.snapshot.toString()); rows.add(row); }
        tag.put("Tasks", rows); return tag;
    }
}

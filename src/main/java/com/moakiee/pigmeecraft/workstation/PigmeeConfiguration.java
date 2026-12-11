package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiFunction;
import net.minecraftforge.fml.ModList;

/** Versioned, bounded configuration steps executed through each mod's native adapter. */
final class PigmeeConfiguration {
    private PigmeeConfiguration() {}
    static String modVersion(String id) { return ModList.get().getModContainerById(id).orElseThrow().getModInfo().getVersion().toString(); }
    static JsonObject describe(JsonObject snapshot, String adapter, String mod, String family) {
        if (!status(snapshot).equals("COMPLETED")) return snapshot;
        snapshot.addProperty("package_version", 1); snapshot.addProperty("adapter_id", adapter);
        snapshot.addProperty("mod_id", mod); snapshot.addProperty("mod_version", modVersion(mod)); snapshot.addProperty("machine_family", family);
        snapshot.addProperty("max_steps", 8); snapshot.addProperty("direction_rule", adapter.equals("mekanism.sides") ? "machine_relative; world_side is derived from facing" : "native_menu_target");
        var resources = new JsonArray(); resources.add("native_inventory_for_upgrades_and_cards"); snapshot.add("resource_requirements", resources);
        var template = new JsonObject(); for (String field : new String[]{"package_version", "adapter_id", "mod_id", "mod_version", "machine_family"}) template.add(field, snapshot.get(field).deepCopy());
        template.add("steps", new JsonArray()); snapshot.add("template", template); return snapshot;
    }
    static JsonObject execute(PigmeeServerPlayer actor, String operation, JsonObject request, BiFunction<String, JsonObject, JsonObject> ae2) {
        if (!request.has("adapter_id") && !request.has("pack")) return ae2.apply(operation, request);
        String adapter = request.has("pack") ? text(object(request, "pack"), "adapter_id") : text(request, "adapter_id");
        if (adapter.equals("ae2.memory_card")) {
            if (!com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()) return result("AE2_UNAVAILABLE");
            return PigmeeAe2Operations.memoryCard(actor, operation, request);
        }
        BiFunction<String, JsonObject, JsonObject> nativeCall;
        String describeOperation, applyOperation;
        if (adapter.equals("ae2.settings")) { nativeCall = ae2; describeOperation = "configuration.describe"; applyOperation = "configuration.apply"; }
        else if (adapter.equals("mekanism.sides")) {
            if (!ModList.get().isLoaded("mekanism")) return result("MEKANISM_UNAVAILABLE");
            nativeCall = (op, parameters) -> PigmeeMekanismOperations.execute(actor, op, parameters);
            describeOperation = "machine.describe"; applyOperation = "machine.configure";
        } else return result("UNSUPPORTED_OPERATION");
        var before = nativeCall.apply(describeOperation, request);
        if (!status(before).equals("COMPLETED") || operation.equals("configuration.describe")) return before;
        var pack = object(request, "pack"); fields(pack, "package_version", "adapter_id", "mod_id", "mod_version", "machine_family", "steps");
        if (PigmeeCommandDispatcher.integer(pack, "package_version", 1, Integer.MAX_VALUE) != 1) return result("UNSUPPORTED_VERSION");
        for (String field : new String[]{"adapter_id", "mod_id", "mod_version", "machine_family"}) if (!text(pack, field).equals(text(before, field))) return result(field.equals("mod_version") ? "VERSION_MISMATCH" : "UNSUPPORTED_TARGET");
        if (!pack.has("steps") || !pack.get("steps").isJsonArray()) throw new IllegalArgumentException("steps");
        var steps = pack.getAsJsonArray("steps"); if (steps.isEmpty() || steps.size() > 8) throw new IllegalArgumentException("step budget");
        var commands = new java.util.ArrayList<JsonObject>(); var identities = new HashSet<String>();
        for (var element : steps) {
            if (!element.isJsonObject()) throw new IllegalArgumentException("step"); var step = element.getAsJsonObject();
            boolean sides = adapter.equals("mekanism.sides");
            if (sides) fields(step, "resource", "side", "value", "expected_value"); else fields(step, "setting", "value", "expected_value");
            String key = sides ? text(step, "resource") + ":" + text(step, "side") : text(step, "setting");
            if (!identities.add(key)) throw new IllegalArgumentException("duplicate setting");
            var setting = find(before, step, sides); if (setting == null) return result("UNSUPPORTED_OPERATION");
            String desired = text(step, "value");
            if (setting.getAsJsonArray("allowed").asList().stream().noneMatch(value -> value.getAsString().equals(desired))) return result("INVALID_REQUEST");
            if (sides && !setting.get("enabled").getAsBoolean()) return result("UNSUPPORTED_OPERATION");
            if (!text(step, "expected_value").equals(text(setting, "value"))) return result("STALE_STATE");
            var command = request.deepCopy(); command.remove("pack"); command.remove("adapter_id"); step.entrySet().forEach(entry -> command.add(entry.getKey(), entry.getValue().deepCopy()));
            if (sides) command.add("expected_facing", before.get("facing")); commands.add(command);
        }
        var results = new JsonArray(); var response = result("COMPLETED"); int completed = 0;
        for (var command : commands) {
            JsonObject outcome;
            try { outcome = nativeCall.apply(applyOperation, command); }
            catch (RuntimeException failure) { com.mojang.logging.LogUtils.getLogger().error("Pigmee configuration step failed", failure); outcome = result("OPERATION_FAILED"); }
            var entry = command.deepCopy();
            for (String field : new String[]{"session_id", "generation", "request_id", "server_id", "protocol_version", "actor_id", "operation"}) entry.remove(field);
            var stepResult = result(status(outcome));
            if (outcome.has("settings")) { var readback = find(outcome, command, adapter.equals("mekanism.sides")); if (readback != null) stepResult.add("setting_after", readback.deepCopy()); }
            if (outcome.has("value")) stepResult.add("value", outcome.get("value"));
            entry.add("result", stepResult); results.add(entry);
            if (!status(outcome).equals("COMPLETED")) { response.addProperty("status", status(outcome)); break; }
            completed++;
            if (!actor.nativeActionCurrent()) { response.addProperty("status", "STALE_SESSION"); break; }
        }
        JsonObject after;
        try { after = actor.nativeActionCurrent() ? nativeCall.apply(describeOperation, request) : result("STALE_SESSION"); }
        catch (RuntimeException failure) { com.mojang.logging.LogUtils.getLogger().error("Pigmee configuration readback failed", failure); after = result("OPERATION_FAILED"); }
        if (status(response).equals("COMPLETED")) {
            if (!status(after).equals("COMPLETED")) response.addProperty("status", status(after));
            else for (var command : commands) { var setting = find(after, command, adapter.equals("mekanism.sides")); if (setting == null || !text(setting, "value").equals(text(command, "value"))) { response.addProperty("status", "TARGET_CHANGED"); break; } }
        }
        response.addProperty("completed_steps", completed); response.addProperty("requested_steps", steps.size()); response.add("steps", results); response.add("target_after", after);
        return response;
    }
    private static JsonObject find(JsonObject snapshot, JsonObject step, boolean sides) {
        for (var element : snapshot.getAsJsonArray("settings")) {
            var setting = element.getAsJsonObject();
            if (sides ? text(setting, "resource").equals(text(step, "resource")) && text(setting, "side").equals(text(step, "side")) : text(setting, "name").equals(text(step, "setting"))) return setting;
        }
        return null;
    }
    private static void fields(JsonObject object, String... allowed) { var names = Set.of(allowed); for (String key : object.keySet()) if (!names.contains(key)) throw new IllegalArgumentException("unsupported field: " + key); }
    private static JsonObject object(JsonObject request, String key) { if (!request.has(key) || !request.get(key).isJsonObject()) throw new IllegalArgumentException(key); return request.getAsJsonObject(key); }
    private static String text(JsonObject object, String key) { return PigmeeCommandDispatcher.text(object, key); }
    private static String status(JsonObject object) { return text(object, "status"); }
    private static JsonObject result(String status) { return PigmeeCommandDispatcher.result(status); }
}

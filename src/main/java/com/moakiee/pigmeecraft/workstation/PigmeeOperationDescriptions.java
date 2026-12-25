package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** Machine-readable contracts shared by discovery and target observations. */
final class PigmeeOperationDescriptions {
    private PigmeeOperationDescriptions() {}
    static JsonArray worldOperations() {
        var result = new JsonArray();
        for (String name : new String[]{"pigmee.inspect", "pigmee.interact", "pigmee.place", "pigmee.break", "pigmee.use_item", "pigmee.stop"}) result.add(describe(name));
        return result;
    }
    static JsonArray entityOperations() {
        var result = new JsonArray(); for (String name : new String[]{"pigmee.inspect", "pigmee.interact_entity", "pigmee.use_item"}) result.add(describe(name)); return result;
    }
    static JsonArray partOperations() {
        var result = new JsonArray(); for (String name : new String[]{"pigmee.inspect", "pigmee.interact", "pigmee.place"}) result.add(describe(name)); return result;
    }
    static JsonArray describeAll(JsonArray names, int offset) {
        var result = new JsonArray(); for (int i = offset; i < Math.min(offset + 16, names.size()); i++) result.add(describe(names.get(i).getAsString())); return result;
    }
    static JsonObject describe(String operation) {
        var result = new JsonObject(); result.addProperty("operation", operation);
        result.addProperty("permission", "actor_owner"); result.addProperty("execution", "server_thread");
        var parameters = new JsonObject(); field(parameters, "actor_id", "string", "uuid");
        field(parameters, "protocol_version", "integer", "1");
        field(parameters, "server_id", "string", "current_server_window_uuid");
        field(parameters, "request_id", "string", "unique_within_owner_window; 1..256 characters");
        field(parameters, "session_id", "string", "current_control_uuid"); field(parameters, "generation", "string", "current_control_uuid");
        if (operation.equals("pigmee.list")) {
            parameters.remove("actor_id");
            field(parameters, "offset", "integer", "0..4096");
            field(parameters, "limit", "integer", "1..16");
            field(parameters, "summary", "boolean", "true|false");
            field(parameters, "state", "string", "ACTIVE|DORMANT|CARRIED|DEAD|QUARANTINED");
        } else if (operation.equals("pigmee.heartbeat")) {
            field(parameters, "sequence", "integer", "1..2147483647; strictly increasing per session instead of request_id");
        } else if (operation.startsWith("pigmee.ui_")) {
            result.addProperty("execution", "client_thread"); result.addProperty("permission", "current_manual_proxy_menu");
            parameters.remove("server_id"); parameters.remove("generation"); result.addProperty("control_kind", "manual");
            field(parameters, "client_id", "string", "current_client_connection_uuid; ui_action"); field(parameters, "menu_id", "string", "current_manual_menu_uuid"); field(parameters, "revision", "integer", "current_native_menu_revision"); field(parameters, "layout_revision", "integer", "current_client_layout_revision");
            field(parameters, "kind", "string", "click|drag|input|button|key"); field(parameters, "slot", "integer", "visible_native_slot"); field(parameters, "x", "integer", "visible_gui_x"); field(parameters, "y", "integer", "visible_gui_y");
            field(parameters, "button", "integer|string", "native_button|previous_page|next_page"); field(parameters, "slots", "array", "1..16 unique visible native slots; drag"); field(parameters, "text", "string", "0..128 characters; search input"); field(parameters, "key", "string", "escape|page_up|page_down");
            field(parameters, "click_type", "string", "PICKUP|QUICK_MOVE|SWAP|CLONE|THROW"); field(parameters, "screenshot", "boolean", "optional ui_inspect; PNG <=64KiB, longest side <=320");
        } else if (operation.equals("pigmee.inspect")) {
            field(parameters, "dimension", "string", "resource_location"); field(parameters, "kind", "string", "block|entity|ae2_part");
            field(parameters, "x", "integer", "-30000000..30000000"); field(parameters, "y", "integer", "world_build_height"); field(parameters, "z", "integer", "-30000000..30000000");
            field(parameters, "entity_id", "string", "uuid"); field(parameters, "face", "string", "down|up|north|south|west|east|center");
        } else if (operation.equals("pigmee.observe")) {
            field(parameters, "radius", "integer", "1..8; default 3"); field(parameters, "offset", "integer", "block_page_offset"); field(parameters, "entity_offset", "integer", "0..4096");
        } else if (operation.equals("pigmee.select_slot")) field(parameters, "slot", "integer", "0..8");
        else if (operation.equals("pigmee.input") || operation.equals("pigmee.interact")) {
            field(parameters, "yaw", "number", "-360..360"); field(parameters, "pitch", "number", "-90..90");
            field(parameters, operation.equals("pigmee.input") ? "flags" : "action", "integer", operation.equals("pigmee.input") ? "0..127; forward=1 back=2 left=4 right=8 jump=16 sneak=32 sprint=64" : "1|2|3|4|5|6|9|10|11");
            field(parameters, "sneaking", "boolean", "true|false");
            if (operation.equals("pigmee.interact")) {
                field(parameters, "kind", "string", "block|ae2_part|entity; optional explicit target instead of action/yaw/pitch"); field(parameters, "dimension", "string", "resource_location"); coordinates(parameters);
                field(parameters, "face", "string", "down|up|north|south|west|east"); field(parameters, "entity_id", "string", "uuid"); field(parameters, "hand", "string", "main|off");
                field(parameters, "part_face", "string", "down|up|north|south|west|east|center; kind ae2_part");
                field(parameters, "hit_x", "number", "0..1"); field(parameters, "hit_y", "number", "0..1"); field(parameters, "hit_z", "number", "0..1");
            }
        } else if (operation.equals("pigmee.place") || operation.equals("pigmee.break") || operation.equals("pigmee.interact_entity") || operation.equals("pigmee.use_item")) {
            field(parameters, "dimension", "string", "resource_location"); field(parameters, "hand", "string", "main|off");
            field(parameters, "entity_id", "string", "uuid; entity targets"); field(parameters, "x", "integer", "world_x"); field(parameters, "y", "integer", "world_y"); field(parameters, "z", "integer", "world_z");
            field(parameters, "face", "string", "down|up|north|south|west|east"); field(parameters, "sneaking", "boolean", "true|false"); field(parameters, "mode", "string", "start|release");
            field(parameters, "hit_x", "number", "0..1; normalized target bounds"); field(parameters, "hit_y", "number", "0..1; normalized target bounds"); field(parameters, "hit_z", "number", "0..1; normalized target bounds");
            field(parameters, "budget_ticks", "integer", "1..1200"); field(parameters, "expected_state", "string", "observed_block_state; optional");
            field(parameters, "kind", "string", "block|ae2_part; place only"); field(parameters, "part_face", "string", "down|up|north|south|west|east|center; kind ae2_part");
            if (operation.equals("pigmee.interact_entity")) field(parameters, "mode", "string", "use|attack");
        } else if (operation.equals("pigmee.transfer_control")) field(parameters, "previous_controller_id", "string", "current_controller_uuid; include its session_id and generation");
        else if (operation.equals("pigmee.wait")) field(parameters, "ticks", "integer", "1..1200");
        else if (operation.equals("pigmee.transfer")) {
            field(parameters, "menu_id", "string", "current_menu_uuid"); field(parameters, "window", "integer", "0..100"); field(parameters, "revision", "integer", "0..2147483647");
            field(parameters, "source_slot", "integer", "native_menu_slot"); field(parameters, "destination_slot", "integer", "native_menu_slot"); field(parameters, "amount", "integer", "1..64");
        } else if (operation.equals("pigmee.receipt")) field(parameters, "original_request_id", "string", "original_request_id");
        else if (operation.equals("pigmee.move_to")) {
            field(parameters, "dimension", "string", "resource_location"); coordinates(parameters);
        } else if (operation.equals("pigmee.menu")) field(parameters, "offset", "integer", "0..menu_slot_count");
        else if (operation.equals("pigmee.menu_click")) {
            field(parameters, "menu_id", "string", "current_menu_uuid"); field(parameters, "window", "integer", "0..100");
            field(parameters, "revision", "integer", "0..2147483647"); field(parameters, "slot", "integer", "0..menu_slot_count-1"); field(parameters, "button", "integer", "0..1");
        } else if (operation.equals("recipes.query") || operation.equals("ae2.inventory") || operation.equals("ae2.pattern_providers")) {
            field(parameters, "filter", "string", "1..256 characters; optional"); field(parameters, "offset", "integer", "nonnegative_page_offset");
        } else if (operation.equals("recipes.inspect") || operation.equals("ae2.craft_manual")) { field(parameters, "recipe_id", "string", "runtime_resource_location"); if (operation.equals("ae2.craft_manual")) field(parameters, "expected_recipe_hash", "string", "observed_lowercase_sha256; optional"); }
        else if (operation.equals("machine.describe") || operation.equals("machine.configure")) {
            field(parameters, "dimension", "string", "resource_location"); coordinates(parameters);
            if (operation.endsWith("configure")) {
                field(parameters, "expected_facing", "string", "observed_world_facing"); field(parameters, "resource", "string", "observed_transmission_enum");
                field(parameters, "side", "string", "observed_relative_side_enum"); field(parameters, "value", "string", "observed_allowed_value"); field(parameters, "expected_value", "string", "observed_current_value");
            }
        } else if (operation.equals("configuration.describe") || operation.equals("configuration.apply") || operation.equals("pigmee.configure")) {
            field(parameters, "adapter_id", "string", "ae2.settings|ae2.memory_card|mekanism.sides; optional for legacy AE2 menu settings");
            field(parameters, "pack", "object", "package_version:1, adapter_id, mod_id, mod_version, machine_family, steps:1..8; settings fields only");
            field(parameters, "dimension", "string", "resource_location; world target"); coordinates(parameters);
            field(parameters, "mode", "string", "capture|apply; native memory card"); field(parameters, "package_version", "integer", "1; native card");
            field(parameters, "mod_version", "string", "observed_mod_version; native card"); field(parameters, "machine_family", "string", "observed_machine_family; native card");
            field(parameters, "kind", "string", "block|ae2_part"); field(parameters, "part_face", "string", "down|up|north|south|west|east|center");
            field(parameters, "face", "string", "actual_hit_side"); field(parameters, "hand", "string", "main|off"); field(parameters, "expected_state", "string", "observed_block_state");
            field(parameters, "setting", "string", "observed_setting_name"); field(parameters, "value", "string", "observed_allowed_enum"); field(parameters, "expected_value", "string", "observed_current_value");
        } else if (operation.equals("ae2.transfer")) {
            field(parameters, "direction", "string", "deposit|withdraw"); field(parameters, "slot", "integer", "0..35"); field(parameters, "amount", "integer", "1..64"); field(parameters, "key_id", "string", "observed_key_uuid; withdraw only");
        } else if (operation.equals("ae2.plan_craft")) {
            field(parameters, "key_id", "string", "observed_key_uuid"); field(parameters, "amount", "integer", "1..4096");
        } else if (operation.equals("ae2.encode_pattern")) {
            field(parameters, "expected_recipe_hash", "string", "observed_lowercase_sha256; optional with recipe_id");
            field(parameters, "mode", "string", "CRAFTING|PROCESSING"); field(parameters, "inputs", "array", "{slot:0..35,amount:1..64}"); field(parameters, "outputs", "array", "{slot:0..35,amount:1..64}"); field(parameters, "recipe_id", "string", "runtime_cooking_recipe; optional");
        } else if (operation.equals("ae2.install_pattern") || operation.equals("ae2.remove_pattern")) {
            field(parameters, "provider_id", "string", "observed_provider_uuid; access terminal only"); field(parameters, "provider_slot", "integer", "native_provider_slot");
        } else if (operation.endsWith("task_status") || operation.endsWith("cancel") || operation.equals("ae2.craft") || operation.equals("ae2.forget_task")) field(parameters, "task_id", "string", "observed_task_uuid");
        result.add("parameters", parameters);
        var resources = new JsonArray();
        if (operation.equals("pigmee.interact") || operation.equals("pigmee.place") || operation.equals("pigmee.break") || operation.equals("pigmee.use_item") || operation.equals("pigmee.transfer") || operation.equals("pigmee.interact_entity")
                || operation.equals("configuration.apply") || operation.equals("pigmee.configure")
                || operation.equals("ae2.transfer") || operation.equals("ae2.craft") || operation.equals("ae2.craft_manual") || operation.equals("ae2.encode_pattern") || operation.equals("ae2.install_pattern")) resources.add("native_inventory_tools_and_ability_costs");
        result.add("resource_requirements", resources);
        var verification = new JsonArray(); verification.add("status");
        if (operation.equals("pigmee.status")) for (String field : new String[]{"actor_id", "variant", "game_mode", "state", "control", "control_source", "abilities", "loading", "death"}) verification.add(field);
        if (operation.equals("pigmee.list")) verification.add("actors");
        if (operation.startsWith("pigmee.ui_")) for (String field : new String[]{"client_id", "session_id", "menu_id", "revision", "layout_revision", "slots", "carried", "completed_clicks"}) verification.add(field);
        if (operation.equals("pigmee.interact") || operation.equals("pigmee.toggle_flight")) verification.add("native_result");
        if (operation.equals("pigmee.inspect")) { verification.add("target"); verification.add("nbt_truncated"); }
        if (operation.equals("pigmee.observe")) for (String field : new String[]{"inventory", "blocks", "entities", "environment"}) verification.add(field);
        if (operation.equals("recipes.inspect")) for (String field : new String[]{"recipe_hash", "serializer_id", "recipe_codec", "codec_truncated", "ingredients", "machine_conditions"}) verification.add(field);
        if (operation.equals("configuration.describe")) for (String field : new String[]{"adapter_id", "mod_version", "machine_family", "settings", "template"}) verification.add(field);
        if (operation.equals("configuration.apply") || operation.equals("pigmee.configure")) for (String field : new String[]{"completed_steps", "steps", "target_after", "unapplied_fields"}) verification.add(field);
        if (operation.endsWith("task_status") || operation.equals("pigmee.move_to") || operation.equals("pigmee.break") || operation.equals("pigmee.use_item") || operation.equals("pigmee.transfer") || operation.equals("pigmee.wait") || operation.equals("ae2.plan_craft")) verification.add("task_id");
        result.add("verification_fields", verification);
        var queries = new JsonArray();
        if (operation.startsWith("ae2.")) queries.add("ae2.inventory");
        else if (operation.equals("configuration.apply") || operation.equals("pigmee.configure")) queries.add("configuration.describe");
        else if (operation.equals("machine.configure")) queries.add("machine.describe");
        else if (operation.equals("pigmee.interact")) { queries.add("pigmee.observe"); queries.add("pigmee.inspect"); }
        else if (operation.equals("pigmee.break") || operation.equals("pigmee.use_item") || operation.equals("pigmee.transfer") || operation.equals("pigmee.wait")) queries.add("pigmee.task_status");
        result.add("postcondition_queries", queries);
        result.addProperty("requires_control", !(operation.equals("pigmee.inspect") || operation.equals("pigmee.observe") || operation.equals("pigmee.status") || operation.equals("pigmee.list")
                || operation.equals("pigmee.acquire") || operation.equals("pigmee.receipt") || operation.equals("pigmee.new_window") || operation.equals("ae2.task_status") || operation.equals("ae2.forget_task")
                || operation.equals("pigmee.task_status") || operation.equals("pigmee.hazards") || operation.startsWith("recipes.")));
        return result;
    }
    private static void field(JsonObject fields, String name, String type, String values) {
        var field = new JsonObject(); field.addProperty("type", type); field.addProperty("allowed", values); fields.add(name, field);
    }
    private static void coordinates(JsonObject parameters) {
        field(parameters, "x", "integer", "-30000000..30000000"); field(parameters, "y", "integer", "-20000000..20000000"); field(parameters, "z", "integer", "-30000000..30000000");
    }
}

package com.moakiee.pigmeecraft.workstation;

import appeng.api.config.Actionable;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.StorageHelper;
import appeng.helpers.patternprovider.PatternContainer;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;
import appeng.menu.me.common.MEStorageMenu;
import appeng.menu.me.items.CraftingTermMenu;
import appeng.menu.me.items.PatternEncodingTermMenu;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.moakiee.thunderbolt.api.crafting.cpu.ExtendedCraftingCpuCluster;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Future;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.ClickType;
import net.neoforged.fml.ModList;

/** Loaded only with AE2. Uses the actor's open native menu and its action source. */
final class PigmeeAe2Operations {
    static JsonObject memoryCard(PigmeeServerPlayer actor, String operation, JsonObject request) {
        var level = actor.serverLevel();
        if (!level.dimension().location().toString().equals(text(request, "dimension"))) return result("WRONG_DIMENSION");
        var pos = new net.minecraft.core.BlockPos(integer(request, "x", -30_000_000, 30_000_000), integer(request, "y", -20_000_000, 20_000_000), integer(request, "z", -30_000_000, 30_000_000));
        if (!actor.canInteractWithBlock(pos, 0) || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return result("OUT_OF_REACH");
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return result("UNLOADED_TARGET");
        if (!level.mayInteract(actor, pos)) return result("NO_CONTROL");
        var target = cardTarget(actor, pos, request); if (target == null) return result("UNSUPPORTED_TARGET");
        String family = target instanceof appeng.parts.AEBasePart part ? net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey((net.minecraft.world.item.Item) part.getPartItem()).toString()
                : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
        var before = exportCard(target, actor); var response = result("COMPLETED");
        response.addProperty("package_version", 1); response.addProperty("adapter_id", "ae2.memory_card"); response.addProperty("mod_version", PigmeeConfiguration.modVersion("ae2")); response.addProperty("machine_family", family);
        response.addProperty("expected_state", level.getBlockState(pos).toString()); response.add("target_settings", cardSummary(before));
        var hand = request.has("hand") && text(request, "hand").equals("off") ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND;
        var card = actor.getItemInHand(hand);
        response.addProperty("card_available", card.getItem() instanceof appeng.items.tools.MemoryCardItem);
        response.add("card_settings", cardSummary(card.getComponents()));
        if (operation.equals("configuration.describe")) return response;
        if (!(card.getItem() instanceof appeng.items.tools.MemoryCardItem)) return result("INSUFFICIENT_ITEMS");
        if (integer(request, "package_version", 1, Integer.MAX_VALUE) != 1) return result("UNSUPPORTED_VERSION");
        if (!text(request, "mod_version").equals(PigmeeConfiguration.modVersion("ae2"))) return result("VERSION_MISMATCH");
        if (!text(request, "machine_family").equals(family)) return result("UNSUPPORTED_TARGET");
        String mode = text(request, "mode"); if (!mode.equals("capture") && !mode.equals("apply")) return result("INVALID_REQUEST");
        var desired = mode.equals("capture") ? before : card.getComponents();
        if (!hasCardSettings(desired)) return result("UNSUPPORTED_OPERATION");
        var nativeRequest = request.deepCopy(); nativeRequest.addProperty("sneaking", mode.equals("capture")); nativeRequest.remove("mode");
        if (!nativeRequest.has("kind")) nativeRequest.addProperty("kind", "block");
        var outcome = PigmeeTargetActions.execute(actor, "pigmee.interact", nativeRequest);
        response.addProperty("status", outcome.state()); response.addProperty("native_result", outcome.nativeResult()); response.add("details", outcome.details());
        if (!actor.nativeActionCurrent() || cardTarget(actor, pos, request) != target) { response.addProperty("status", "TARGET_CHANGED"); return response; }
        if (mode.equals("capture")) desired = exportCard(target, actor);
        var actual = mode.equals("capture") ? actor.getItemInHand(hand).getComponents() : exportCard(target, actor);
        var missing = new JsonArray();
        boolean upgradesMatch = true;
        for (var holder : net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE.getTagOrEmpty(appeng.datagen.providers.tags.ConventionTags.EXPORTED_SETTINGS)) {
            var type = holder.value();
            if (type == appeng.api.ids.AEComponents.EXPORTED_SETTINGS_SOURCE || desired.get(type) == null) continue;
            if (!cardComponentMatches(type, desired, actual, actor)) {
                missing.add(net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type).toString());
                if (type == appeng.api.ids.AEComponents.EXPORTED_UPGRADES) upgradesMatch = false;
            }
        }
        if (outcome.state().equals("COMPLETED") && !missing.isEmpty()) response.addProperty("status", upgradesMatch ? "TARGET_CHANGED" : "INSUFFICIENT_ITEMS");
        response.add("unapplied_fields", missing); response.add("target_after", cardSummary(exportCard(target, actor))); response.add("card_after", cardSummary(actor.getItemInHand(hand).getComponents())); return response;
    }
    private static Object cardTarget(PigmeeServerPlayer actor, net.minecraft.core.BlockPos pos, JsonObject request) {
        var entity = actor.level().getBlockEntity(pos);
        if (request.has("kind") && text(request, "kind").equals("ae2_part")) {
            if (!(entity instanceof appeng.api.parts.IPartHost host)) return null;
            String face = text(request, "part_face"); var direction = face.equals("center") ? null : net.minecraft.core.Direction.byName(face);
            if (direction == null && !face.equals("center")) throw new IllegalArgumentException("part_face");
            return host.getPart(direction) instanceof appeng.parts.AEBasePart part ? part : null;
        }
        return entity instanceof appeng.blockentity.AEBaseBlockEntity block ? block : null;
    }
    private static net.minecraft.core.component.DataComponentMap exportCard(Object target, PigmeeServerPlayer actor) {
        return target instanceof appeng.parts.AEBasePart part ? part.exportSettings(appeng.util.SettingsFrom.MEMORY_CARD)
                : ((appeng.blockentity.AEBaseBlockEntity) target).exportSettings(appeng.util.SettingsFrom.MEMORY_CARD, actor);
    }
    private static JsonObject cardSummary(net.minecraft.core.component.DataComponentMap data) {
        var result = new JsonObject(); var settings = new JsonObject(); var values = data.get(appeng.api.ids.AEComponents.EXPORTED_SETTINGS);
        if (values != null) values.forEach(settings::addProperty); result.add("settings", settings);
        var priority = data.get(appeng.api.ids.AEComponents.EXPORTED_PRIORITY); if (priority != null) result.addProperty("priority", priority);
        var upgrades = new JsonArray(); var exported = data.get(appeng.api.ids.AEComponents.EXPORTED_UPGRADES);
        if (exported != null) for (var stack : exported.upgrades()) upgrades.add(PigmeeCommandDispatcher.item(stack)); result.add("upgrades", upgrades);
        var fields = new JsonArray(); for (var holder : net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE.getTagOrEmpty(appeng.datagen.providers.tags.ConventionTags.EXPORTED_SETTINGS)) if (data.get(holder.value()) != null) fields.add(holder.getRegisteredName()); result.add("native_fields", fields); return result;
    }
    private static boolean hasCardSettings(net.minecraft.core.component.DataComponentMap data) {
        for (var holder : net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE.getTagOrEmpty(appeng.datagen.providers.tags.ConventionTags.EXPORTED_SETTINGS)) if (holder.value() != appeng.api.ids.AEComponents.EXPORTED_SETTINGS_SOURCE && data.get(holder.value()) != null) return true;
        return false;
    }
    private static <T> boolean cardComponentMatches(net.minecraft.core.component.DataComponentType<T> type, net.minecraft.core.component.DataComponentMap desired, net.minecraft.core.component.DataComponentMap actual, PigmeeServerPlayer actor) {
        T expected = desired.get(type), value = actual.get(type); if (value == null) return false;
        if (type.codec() == null) return java.util.Objects.equals(expected, value);
        var ops = actor.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        var first = type.codec().encodeStart(ops, expected).result(); var second = type.codec().encodeStart(ops, value).result();
        return first.isPresent() && first.equals(second);
    }
    static boolean isPartItem(ItemStack stack) { return stack.getItem() instanceof appeng.api.parts.IPartItem<?>; }
    static String validatePartHit(PigmeeServerPlayer actor, net.minecraft.core.BlockPos pos, String face, net.minecraft.world.phys.Vec3 hit) {
        if (!(actor.level().getBlockEntity(pos) instanceof appeng.api.parts.IPartHost host)) return "UNSUPPORTED_TARGET";
        var side = face.equals("center") ? null : net.minecraft.core.Direction.byName(face);
        if (side == null && !face.equals("center")) return "INVALID_REQUEST";
        var part = host.getPart(side); if (part == null) return "TARGET_CHANGED";
        var selected = host.selectPartWorld(hit);
        return selected.part == part && selected.facade == null ? "COMPLETED" : "TARGET_OCCLUDED";
    }
    static JsonObject inspectPart(PigmeeServerPlayer actor, net.minecraft.core.BlockPos pos, JsonObject request) {
        if (!(actor.level().getBlockEntity(pos) instanceof appeng.api.parts.IPartHost host)) return result("UNSUPPORTED_TARGET");
        String face = text(request, "face");
        net.minecraft.core.Direction side = face.equals("center") ? null : net.minecraft.core.Direction.byName(face);
        if (side == null && !face.equals("center")) return result("INVALID_REQUEST");
        var part = host.getPart(side); if (part == null) return result("TARGET_CHANGED");
        var response = result("COMPLETED"); var target = new JsonObject();
        target.addProperty("kind", "ae2_part"); target.addProperty("dimension", actor.level().dimension().location().toString());
        target.addProperty("x", pos.getX()); target.addProperty("y", pos.getY()); target.addProperty("z", pos.getZ()); target.addProperty("face", face);
        target.addProperty("part", appeng.api.parts.IPartItem.getId(part.getPartItem()).toString());
        var node = part.getGridNode();
        if (node != null) {
            target.addProperty("active", node.isActive()); target.addProperty("powered", node.isPowered());
            target.addProperty("channels_available", node.meetsChannelRequirements()); target.addProperty("used_channels", node.getUsedChannels());
            var connections = new JsonArray(); for (var direction : node.getConnectedSides()) connections.add(direction.getSerializedName()); target.add("connections", connections);
        }
        var data = new net.minecraft.nbt.CompoundTag(); part.writeToNBT(data, actor.registryAccess()); PigmeeWorldObservation.addNbt(response, data);
        target.add("supported_operations", PigmeeOperationDescriptions.partOperations()); response.add("target", target); return response;
    }
    static String slotSemantic(PigmeeServerPlayer actor, net.minecraft.world.inventory.Slot slot) {
        if (!(actor.containerMenu instanceof AEBaseMenu menu)) return "";
        var semantic = menu.getSlotSemantic(slot);
        return semantic == null ? "" : semantic.id();
    }
    private record Key(UUID actor, AEKey key) {}
    private final Map<UUID, Key> keys = new HashMap<>();
    private final Map<UUID, Plan> plans = new HashMap<>();
    private record Provider(UUID actor, PatternContainer host) {}
    private final Map<UUID, Provider> providers = new HashMap<>();
    private static final class Plan {
        final UUID actor;
        final String session;
        final MEStorageMenu menu;
        final Future<ICraftingPlan> future;
        final appeng.api.networking.IGrid grid;
        ICraftingLink link;
        ICraftingCPU cpu;
        long outputBefore;
        boolean outputVerified;
        boolean canceled;
        boolean submitted;
        boolean recipeChanged;
        String submissionFailure;
        Plan(PigmeeServerPlayer actor, String session, MEStorageMenu menu, Future<ICraftingPlan> future) {
            this.actor = actor.getUUID(); this.session = session; this.menu = menu; this.future = future;
            this.grid = menu.getGridNode().getGrid();
        }

        void cancelCalculation() {
            canceled = true;
            future.cancel(true);
        }
    }
    private static JsonObject result(String status) { return PigmeeCommandDispatcher.result(status); }
    private static String text(JsonObject request, String key) { return PigmeeCommandDispatcher.text(request, key); }
    private static int integer(JsonObject request, String key, int min, int max) { return PigmeeCommandDispatcher.integer(request, key, min, max); }
    static boolean menuInReach(PigmeeServerPlayer actor) {
        if (!(actor.containerMenu instanceof AEBaseMenu menu) || menu.getBlockEntity() == null) return true;
        var entity = menu.getBlockEntity(); var pos = entity.getBlockPos(); var level = actor.serverLevel();
        return entity.getLevel() == level && level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null
                && level.getBlockEntity(pos) == entity && actor.canInteractWithBlock(pos, 0) && level.mayInteract(actor, pos);
    }
    JsonObject execute(PigmeeServerPlayer actor, String operation, JsonObject request) {
        if (operation.equals("ae2.cancel")) {
            var plan = plans.get(UUID.fromString(text(request, "task_id")));
            if (plan == null || !plan.actor.equals(actor.getUUID())) return result("STALE_STATE");
            if (!plan.submitted) {
                plan.cancelCalculation();
                return result("CANCELED");
            }
            var status = taskStatus(plan);
            if (plan.link == null || !status.get("status").getAsString().equals("RUNNING")) return status;
            plan.link.cancel();
            return taskStatus(plan);
        }
        if (!(actor.containerMenu instanceof AEBaseMenu menu)) return result("NATIVE_MENU_REQUIRED");
        if (!menu.stillValid(actor) || !menu.isValidMenu()) { actor.closeContainer(); return result("TARGET_CHANGED"); }
        menu.broadcastChanges();
        if (!actor.nativeActionCurrent()) return result("STALE_SESSION");
        if (!menu.isValidMenu()) return result("TARGET_CHANGED");
        var entity = menu.getBlockEntity();
        if (entity != null) {
            var pos = entity.getBlockPos(); var level = actor.serverLevel();
            if (entity.getLevel() != level || level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return result("UNLOADED_TARGET");
            if (!actor.canInteractWithBlock(pos, 0) || !level.mayInteract(actor, pos) || !level.getWorldBorder().isWithinBounds(pos)) return result("OUT_OF_REACH");
            var side = menu.getTarget() instanceof appeng.parts.AEBasePart part ? part.getSide() : net.minecraft.core.Direction.UP;
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), side, pos, false);
            var event = net.neoforged.neoforge.common.CommonHooks.onRightClickBlock(actor, net.minecraft.world.InteractionHand.MAIN_HAND, pos, hit);
            if (event.isCanceled() || event.getUseBlock() == net.neoforged.neoforge.common.util.TriState.FALSE) return result("BLOCKED");
            if (!actor.nativeActionCurrent() || !menu.isValidMenu() || level.getBlockEntity(pos) != entity) return result("TARGET_CHANGED");
        }
        if (operation.equals("configuration.describe") || operation.equals("configuration.apply")) return configure(actor, menu, operation, request);
        if (operation.equals("ae2.encode_pattern")) return encode(actor, menu, request);
        if (operation.equals("ae2.craft_manual")) {
            if (!(menu instanceof CraftingTermMenu crafting)) return result("NATIVE_MENU_REQUIRED");
            var recipe = crafting.getCurrentRecipe();
            if (recipe == null || !recipe.id().toString().equals(text(request, "recipe_id"))) return result("TARGET_CHANGED");
            if (!PigmeeRecipeQueries.current(actor, recipe, request)) return result("TARGET_CHANGED");
            var slots = menu.getSlots(SlotSemantics.CRAFTING_RESULT);
            if (slots.size() != 1 || slots.getFirst().getItem().isEmpty()) return result("INSUFFICIENT_ITEMS");
            var output = slots.getFirst().getItem().copy(); int before = count(actor, output);
            if (!(slots.getFirst() instanceof appeng.menu.slot.CraftingTermSlot resultSlot)) return result("UNSUPPORTED_OPERATION");
            resultSlot.doClick(appeng.helpers.InventoryAction.CRAFT_SHIFT, actor); menu.broadcastChanges();
            int delta = count(actor, output) - before; var response = result(delta > 0 ? "COMPLETED" : "BLOCKED"); response.addProperty("output_added", delta); response.add("output", PigmeeCommandDispatcher.item(output)); return response;
        }
        if (operation.equals("ae2.pattern_providers") || operation.equals("ae2.install_pattern") || operation.equals("ae2.remove_pattern")) return patterns(actor, menu, operation, request);
        if (!(menu instanceof MEStorageMenu storageMenu) || !storageMenu.getLinkStatus().connected()
                || storageMenu.getGridNode() != null && !storageMenu.getGridNode().isActive()) return result("NETWORK_UNAVAILABLE");
        var grid = storageMenu.getGridNode() == null ? null : storageMenu.getGridNode().getGrid();
        if (operation.equals("ae2.inventory")) {
            var response = result("COMPLETED"); var entries = new JsonArray();
            int offset = request.has("offset") ? integer(request, "offset", 0, 1_000_000) : 0, index = 0;
            String filter = request.has("filter") ? text(request, "filter") : "";
            var available = storageMenu.getHost().getInventory().getAvailableStacks();
            if (grid != null) for (var craftable : grid.getCraftingService().getCraftables(AEItemKey.filter())) if (available.get(craftable) == 0) available.set(craftable, 0);
            for (var entry : available) {
                if (!(entry.getKey() instanceof AEItemKey item) || !storageMenu.isKeyVisible(item) || !item.getId().toString().contains(filter)) continue;
                if (index++ < offset) continue;
                if (entries.size() == 32) { response.addProperty("next_offset", index - 1); break; }
                var keyId = keys.entrySet().stream().filter(existing -> existing.getValue().actor.equals(actor.getUUID()) && existing.getValue().key.equals(item)).map(Map.Entry::getKey).findFirst().orElseGet(UUID::randomUUID);
                if (keys.size() >= 1024 && !keys.containsKey(keyId)) return result("QUEUE_FULL");
                keys.put(keyId, new Key(actor.getUUID(), item));
                var serialized = PigmeeCommandDispatcher.item(item.toStack()); serialized.addProperty("amount", entry.getLongValue()); serialized.addProperty("key_id", keyId.toString()); entries.add(serialized);
            }
            response.add("items", entries); return response;
        }
        if (operation.equals("ae2.transfer")) {
            int slot = integer(request, "slot", 0, 35), amount = integer(request, "amount", 1, 64);
            String direction = text(request, "direction"); var target = actor.getInventory().getItem(slot);
            var energy = storageMenu instanceof CraftingTermMenu crafting ? crafting.getEnergySource() : grid == null ? null : grid.getEnergyService();
            if (energy == null) return result("NETWORK_UNAVAILABLE");
            var storage = storageMenu.getHost().getInventory(); var source = menu.getActionSource();
            long transferred;
            if (direction.equals("deposit")) {
                if (target.isEmpty()) return result("INSUFFICIENT_ITEMS"); var key = AEItemKey.of(target);
                var escrow = actor.getInventory().removeItem(slot, Math.min(amount, target.getCount()));
                transferred = StorageHelper.poweredInsert(energy, storage, key, escrow.getCount(), source, Actionable.MODULATE);
                escrow.shrink(Math.toIntExact(transferred)); returnToActor(actor, escrow);
            } else if (direction.equals("withdraw")) {
                var selection = keys.get(UUID.fromString(text(request, "key_id")));
                if (selection == null || !selection.actor.equals(actor.getUUID()) || !(selection.key instanceof AEItemKey key) || !storageMenu.isKeyVisible(key)) return result("STALE_STATE");
                if (!target.isEmpty() && !key.matches(target)) return result("TARGET_CHANGED");
                int space = Math.min(key.getMaxStackSize(), actor.getInventory().getMaxStackSize()) - target.getCount();
                if (space <= 0) return result("INVENTORY_FULL");
                transferred = StorageHelper.poweredExtraction(energy, storage, key, Math.min(amount, space), source, Actionable.MODULATE);
                var actual = actor.getInventory().getItem(slot); var extracted = key.toStack(Math.toIntExact(transferred));
                if (actual.isEmpty()) actor.getInventory().setItem(slot, extracted);
                else if (key.matches(actual) && actual.getCount() + transferred <= actual.getMaxStackSize()) actual.grow(Math.toIntExact(transferred));
                else returnToActor(actor, extracted);
            } else return result("INVALID_REQUEST");
            actor.getInventory().setChanged(); menu.broadcastChanges(); var response = result(transferred > 0 ? "COMPLETED" : "INSUFFICIENT_ITEMS"); response.addProperty("transferred", transferred); return response;
        }
        if (operation.equals("ae2.plan_craft")) {
            if (grid == null) return result("NETWORK_UNAVAILABLE");
            if (plans.size() >= 32) return result("QUEUE_FULL");
            var selection = keys.get(UUID.fromString(text(request, "key_id")));
            if (selection == null || !selection.actor.equals(actor.getUUID()) || !storageMenu.isKeyVisible(selection.key)) return result("STALE_STATE");
            var future = grid.getCraftingService().beginCraftingCalculation(actor.level(), () -> menu.getActionSource(), selection.key, integer(request, "amount", 1, 4096), CalculationStrategy.REPORT_MISSING_ITEMS);
            UUID task = UUID.randomUUID(); plans.put(task, new Plan(actor, text(request, "session_id"), storageMenu, future));
            var response = result("ACCEPTED"); response.addProperty("task_id", task.toString()); return response;
        }
        if (operation.equals("ae2.craft")) {
            if (grid == null) return result("NETWORK_UNAVAILABLE");
            var plan = plans.get(UUID.fromString(text(request, "task_id")));
            if (plan == null || !plan.actor.equals(actor.getUUID()) || !plan.session.equals(text(request, "session_id"))
                    || plan.menu != menu || plan.grid != grid) return result("STALE_STATE");
            if (plan.recipeChanged) return result("TARGET_CHANGED");
            if (plan.canceled || plan.future.isCancelled()) return result("CANCELED");
            if (!plan.future.isDone()) return result("RUNNING");
            ICraftingPlan calculation;
            try { calculation = plan.future.get(); }
            catch (Exception failed) { return result("CALCULATION_FAILED"); }
            if (plan.submitted) return result("ALREADY_SUBMITTED");
            if (calculation.simulation()) return result("INSUFFICIENT_ITEMS");
            var source = menu.getActionSource();
            var service = grid.getCraftingService();
            var selected = service.getCpus().stream()
                    .filter(cpu -> !cpu.isBusy() && cpu.getAvailableStorage() >= calculation.bytes())
                    .filter(cpu -> canSelect(cpu, calculation, source)).findFirst();
            if (selected.isEmpty()) return result("NO_SUITABLE_CPU");
            var cpu = selected.get();
            var previousLinks = activeLinks(cpu);
            plan.submitted = true;
            plan.cpu = cpu;
            plan.outputBefore = grid.getStorageService().getInventory().getAvailableStacks().get(calculation.finalOutput().what());
            var submitted = service.submitJob(calculation, null, cpu, false, source);
            plan.link = submitted.link();
            if (submitted.successful() && plan.link == null) {
                // Standalone AE2 jobs can omit the link from the result. Snapshot only the selected CPU.
                var newLinks = activeLinks(cpu).stream()
                        .filter(link -> !hasLink(previousLinks, link)).toList();
                if (newLinks.size() == 1) plan.link = newLinks.getFirst();
            }
            var response = result(submitted.successful() ? "ACCEPTED" : "SUBMISSION_FAILED");
            if (!submitted.successful()) { plan.submissionFailure = String.valueOf(submitted.errorCode()); response.addProperty("reason", plan.submissionFailure); }
            if (plan.link != null) response.addProperty("crafting_id", plan.link.getCraftingID().toString()); return response;
        }
        return result("UNSUPPORTED_OPERATION");
    }
    JsonObject task(UUID actor, JsonObject request, boolean forget) {
        var id = UUID.fromString(text(request, "task_id")); var plan = plans.get(id);
        if (plan == null || !plan.actor.equals(actor)) return result("STALE_STATE");
        var response = taskStatus(plan);
        response.addProperty("task_id", id.toString()); response.addProperty("kind", "AE2_CRAFT"); response.addProperty("submitted", plan.submitted);
        if (plan.link != null) response.addProperty("crafting_id", plan.link.getCraftingID().toString());
        if (forget) {
            String status = response.get("status").getAsString();
            if (status.equals("RUNNING") || status.equals("PLANNED")) return result("BUSY");
            plans.remove(id); return result("COMPLETED");
        }
        return response;
    }
    private JsonObject taskStatus(Plan plan) {
        if (plan.recipeChanged) return result("TARGET_CHANGED");
        if (plan.canceled || plan.future.isCancelled()) return result("CANCELED");
        if (!plan.future.isDone()) return result("RUNNING");
        ICraftingPlan calculation;
        try { calculation = plan.future.get(); } catch (Exception failed) { return result("CALCULATION_FAILED"); }
        if (plan.submissionFailure != null) { var response = result("SUBMISSION_FAILED"); response.addProperty("reason", plan.submissionFailure); return response; }
        String status = plan.submitted ? "TRACKING_UNAVAILABLE" : "PLANNED";
        if (plan.link != null) {
            if (plan.link.isCanceled()) {
                status = "CANCELED";
            } else {
                boolean finished = plan.link.isDone() || !hasLink(activeLinks(plan.cpu), plan.link);
                var grid = plan.cpu instanceof CraftingCPUCluster cpu ? cpu.getGrid() : plan.grid;
                if (finished && !plan.outputVerified && grid != null) {
                    long available = grid.getStorageService().getInventory().getAvailableStacks().get(calculation.finalOutput().what());
                    plan.outputVerified = available - plan.outputBefore >= calculation.finalOutput().amount();
                }
                status = plan.link.isDone() || plan.outputVerified ? "COMPLETED" : "RUNNING";
            }
        }
        var response = result(status);
        response.addProperty("output_verified_in_network", plan.outputVerified);
        response.addProperty("simulation", calculation.simulation());
        response.addProperty("bytes", calculation.bytes());
        response.addProperty("missing_key_count", calculation.missingItems().size());
        var missing = new JsonArray(); for (var entry : calculation.missingItems()) { if (missing.size() == 16) break; var value = new JsonObject(); value.addProperty("key", entry.getKey().toString()); value.addProperty("amount", entry.getLongValue()); missing.add(value); }
        response.add("missing_items", missing); return response;
    }

    private static boolean canSelect(ICraftingCPU cpu, ICraftingPlan plan, IActionSource source) {
        if (cpu instanceof CraftingCPUCluster nativeCpu) return nativeCpu.canBeAutoSelectedFor(source);
        return !ModList.get().isLoaded("thunderbolt") || ThunderboltCpu.canSelect(cpu, plan, source);
    }

    private static List<ICraftingLink> activeLinks(ICraftingCPU cpu) {
        if (cpu instanceof CraftingCPUCluster nativeCpu) {
            var link = nativeCpu.craftingLogic.getLastLink();
            return link == null ? List.of() : List.of(link);
        }
        return ModList.get().isLoaded("thunderbolt") ? ThunderboltCpu.activeLinks(cpu) : List.of();
    }

    private static boolean hasLink(List<ICraftingLink> links, ICraftingLink target) {
        return links.stream().anyMatch(link -> link.getCraftingID().equals(target.getCraftingID()));
    }

    private static final class ThunderboltCpu {
        static boolean canSelect(ICraftingCPU cpu, ICraftingPlan plan, IActionSource source) {
            return !(cpu instanceof ExtendedCraftingCpuCluster extended)
                    || (extended.isActive() && extended.canHandle(plan) && extended.canBeAutoSelectedFor(source));
        }

        static List<ICraftingLink> activeLinks(ICraftingCPU cpu) {
            var links = new ArrayList<ICraftingLink>();
            if (cpu instanceof ExtendedCraftingCpuCluster extended) extended.restoreCraftingLinks(links::add);
            return links;
        }
    }
    private static int count(PigmeeServerPlayer actor, ItemStack stack) { int count = 0; for (int i = 0; i < 36; i++) { var current = actor.getInventory().getItem(i); if (ItemStack.isSameItemSameComponents(current, stack)) count += current.getCount(); } return count; }
    private static void returnToActor(PigmeeServerPlayer actor, ItemStack stack) { if (stack.isEmpty()) return; actor.getInventory().add(stack); if (!stack.isEmpty()) actor.drop(stack, false, false); }
    private JsonObject encode(PigmeeServerPlayer actor, AEBaseMenu base, JsonObject request) {
        if (!(base instanceof PatternEncodingTermMenu menu)) return result("NATIVE_MENU_REQUIRED");
        var mode = appeng.parts.encoding.EncodingMode.valueOf(text(request, "mode"));
        if (mode != appeng.parts.encoding.EncodingMode.CRAFTING && mode != appeng.parts.encoding.EncodingMode.PROCESSING) return result("UNSUPPORTED_OPERATION");
        var inputs = request.getAsJsonArray("inputs"); var outputs = request.getAsJsonArray("outputs");
        if (inputs == null || (outputs == null && !request.has("recipe_id")) || inputs.size() > 9 || (outputs != null && outputs.size() > 3)) return result("INVALID_REQUEST");
        var inputStacks = inputs.asList().stream().map(element -> reference(actor, element.getAsJsonObject())).toList();
        java.util.List<ItemStack> outputStacks;
        if (request.has("recipe_id")) {
            var recipe = actor.server.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.parse(text(request, "recipe_id")));
            if (recipe.isPresent() && !PigmeeRecipeQueries.current(actor, recipe.get(), request)) return result("TARGET_CHANGED");
            if (mode != appeng.parts.encoding.EncodingMode.PROCESSING || recipe.isEmpty() || !(recipe.get().value() instanceof net.minecraft.world.item.crafting.AbstractCookingRecipe cooking)) return result("UNSUPPORTED_RECIPE");
            if (inputStacks.size() != 1 || !cooking.getIngredients().getFirst().test(inputStacks.getFirst()) || outputs != null && !outputs.isEmpty()) return result("INVALID_REQUEST");
            var output = cooking.getResultItem(actor.registryAccess()); int amount = Math.multiplyExact(output.getCount(), inputStacks.getFirst().getCount());
            if (output.isEmpty() || amount > 64) return result("INVALID_REQUEST");
            outputStacks = java.util.List.of(output.copyWithCount(amount));
        } else { if (request.has("expected_recipe_hash")) return result("INVALID_REQUEST"); outputStacks = outputs.asList().stream().map(element -> reference(actor, element.getAsJsonObject())).toList(); }
        var blank = menu.getSlots(SlotSemantics.BLANK_PATTERN); var encoded = menu.getSlots(SlotSemantics.ENCODED_PATTERN);
        if (blank.size() != 1 || encoded.size() != 1 || blank.getFirst().getItem().isEmpty()) return result("INSUFFICIENT_ITEMS");
        if (!encoded.getFirst().getItem().isEmpty()) return result("TARGET_CHANGED");
        if (!(menu.getHost() instanceof appeng.helpers.IPatternTerminalMenuHost host)) return result("UNSUPPORTED_OPERATION");
        host.getLogic().setMode(mode); menu.broadcastChanges(); menu.clear();
        var inputSlots = mode == appeng.parts.encoding.EncodingMode.CRAFTING ? menu.getCraftingGridSlots() : menu.getProcessingInputSlots();
        for (int i = 0; i < inputStacks.size(); i++) menu.setFilter(inputSlots[i].index, inputStacks.get(i));
        if (mode == appeng.parts.encoding.EncodingMode.PROCESSING) for (int i = 0; i < outputStacks.size(); i++) menu.setFilter(menu.getProcessingOutputSlots()[i].index, outputStacks.get(i));
        if (!actor.nativeActionCurrent()) return result("STALE_SESSION");
        menu.encode(); menu.broadcastChanges();
        var stack = encoded.getFirst().getItem();
        var response = result(appeng.api.crafting.PatternDetailsHelper.decodePattern(stack, actor.level()) != null ? "COMPLETED" : "INVALID_PATTERN");
        response.add("pattern", PigmeeCommandDispatcher.item(stack)); return response;
    }
    private static ItemStack reference(PigmeeServerPlayer actor, JsonObject reference) {
        var stack = actor.getInventory().getItem(integer(reference, "slot", 0, 35));
        if (stack.isEmpty()) throw new IllegalArgumentException("Empty pattern reference");
        return stack.copyWithCount(integer(reference, "amount", 1, 64));
    }
    private JsonObject patterns(PigmeeServerPlayer actor, AEBaseMenu menu, String operation, JsonObject request) {
        if (menu.getTarget() instanceof appeng.api.storage.IPatternAccessTermMenuHost terminal) return accessPatterns(actor, terminal, operation, request);
        if (!(menu.getTarget() instanceof PatternContainer provider)) return result("NATIVE_PROVIDER_MENU_REQUIRED");
        InternalInventory inventory = provider.getTerminalPatternInventory();
        if (operation.equals("ae2.pattern_providers")) {
            var response = result("COMPLETED"); var slots = new JsonArray();
            int offset = request.has("offset") ? integer(request, "offset", 0, inventory.size()) : 0;
            for (int i = offset; i < Math.min(offset + 32, inventory.size()); i++) { var slot = PigmeeCommandDispatcher.item(inventory.getStackInSlot(i)); slot.addProperty("slot", i); slots.add(slot); }
            if (offset + 32 < inventory.size()) response.addProperty("next_offset", offset + 32); response.add("patterns", slots); return response;
        }
        int slot = integer(request, "provider_slot", 0, inventory.size() - 1);
        // Use the actual menu slot so machine filters, callbacks and native item restrictions apply.
        var nativeSlot = menu.slots.stream().filter(candidate -> candidate instanceof appeng.menu.slot.AppEngSlot aeSlot
                && aeSlot.getInventory() == inventory && candidate.getContainerSlot() == slot).findFirst();
        if (nativeSlot.isEmpty()) return result("UNSUPPORTED_OPERATION");
        var before = inventory.getStackInSlot(slot).copy(); var carried = menu.getCarried().copy();
        if (operation.equals("ae2.install_pattern")) {
            if (!before.isEmpty() || carried.isEmpty() || appeng.api.crafting.PatternDetailsHelper.decodePattern(carried, actor.level()) == null) return result("INVALID_PATTERN");
            menu.clicked(nativeSlot.get().index, 1, ClickType.PICKUP, actor);
            var after = inventory.getStackInSlot(slot); return result(!after.isEmpty() && ItemStack.isSameItemSameComponents(after, carried) ? "COMPLETED" : "BLOCKED");
        }
        if (before.isEmpty() || !carried.isEmpty()) return result("TARGET_CHANGED");
        menu.clicked(nativeSlot.get().index, 0, ClickType.PICKUP, actor);
        return result(inventory.getStackInSlot(slot).isEmpty() && ItemStack.matches(menu.getCarried(), before) ? "COMPLETED" : "BLOCKED");
    }
    private JsonObject accessPatterns(PigmeeServerPlayer actor, appeng.api.storage.IPatternAccessTermMenuHost terminal, String operation, JsonObject request) {
        var node = terminal.getGridNode();
        if (node == null || !node.isActive() || !terminal.getLinkStatus().connected()) return result("NETWORK_UNAVAILABLE");
        var grid = node.getGrid();
        if (operation.equals("ae2.pattern_providers")) {
            var response = result("COMPLETED"); var entries = new JsonArray();
            int offset = request.has("offset") ? integer(request, "offset", 0, 4096) : 0, index = 0;
            var seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<PatternContainer, Boolean>());
            for (var candidate : grid.getNodes()) if (candidate.getOwner() instanceof PatternContainer host && host.isVisibleInTerminal() && seen.add(host)) {
                if (index++ < offset) continue;
                if (entries.size() == 16) { response.addProperty("next_offset", index - 1); break; }
                var id = providers.entrySet().stream().filter(entry -> entry.getValue().actor.equals(actor.getUUID()) && entry.getValue().host == host).map(Map.Entry::getKey).findFirst().orElseGet(UUID::randomUUID);
                if (providers.size() >= 256 && !providers.containsKey(id)) return result("QUEUE_FULL");
                providers.put(id, new Provider(actor.getUUID(), host));
                var entry = new JsonObject(); entry.addProperty("provider_id", id.toString()); entry.addProperty("slots", host.getTerminalPatternInventory().size());
                var patterns = new JsonArray(); for (var stack : host.getTerminalPatternInventory()) { if (patterns.size() == 9) break; patterns.add(PigmeeCommandDispatcher.item(stack)); }
                entry.add("patterns", patterns); entries.add(entry);
            }
            response.add("providers", entries); return response;
        }
        var selected = providers.get(UUID.fromString(text(request, "provider_id")));
        if (selected == null || !selected.actor.equals(actor.getUUID()) || selected.host.getGrid() != grid || !selected.host.isVisibleInTerminal()) return result("STALE_STATE");
        boolean present = false; for (var candidate : grid.getNodes()) if (candidate.getOwner() == selected.host) { present = true; break; }
        if (!present) return result("TARGET_CHANGED");
        var inventory = selected.host.getTerminalPatternInventory(); int slot = integer(request, "provider_slot", 0, inventory.size() - 1);
        var menu = actor.containerMenu;
        if (operation.equals("ae2.install_pattern")) {
            var carried = menu.getCarried();
            if (carried.isEmpty() || !inventory.getStackInSlot(slot).isEmpty() || appeng.api.crafting.PatternDetailsHelper.decodePattern(carried, actor.level()) == null) return result("INVALID_PATTERN");
            var escrow = carried.copyWithCount(1); carried.shrink(1);
            var remainder = inventory.insertItem(slot, escrow, false);
            if (!remainder.isEmpty()) { if (menu.getCarried().isEmpty()) menu.setCarried(remainder); else if (ItemStack.isSameItemSameComponents(menu.getCarried(), remainder)) menu.getCarried().grow(remainder.getCount()); else returnToActor(actor, remainder); }
            return result(remainder.isEmpty() ? "COMPLETED" : "BLOCKED");
        }
        if (!menu.getCarried().isEmpty()) return result("TARGET_CHANGED");
        var removed = inventory.extractItem(slot, 1, false);
        if (removed.isEmpty()) return result("BLOCKED");
        if (menu.getCarried().isEmpty()) menu.setCarried(removed); else returnToActor(actor, removed);
        return result("COMPLETED");
    }
    private JsonObject configure(PigmeeServerPlayer actor, AEBaseMenu menu, String operation, JsonObject request) {
        if (!(menu.getTarget() instanceof appeng.api.util.IConfigurableObject configurable)) return result("UNSUPPORTED_OPERATION");
        var config = configurable.getConfigManager();
        if (operation.equals("configuration.describe")) {
            var response = result("COMPLETED"); var settings = new JsonArray();
            for (var setting : config.getSettings()) { var entry = new JsonObject(); entry.addProperty("name", setting.getName()); entry.addProperty("value", config.exportSettings().get(setting.getName())); var allowed = new JsonArray(); for (var value : setting.getValues()) allowed.add(value.name()); entry.add("allowed", allowed); settings.add(entry); }
            response.add("settings", settings);
            String family = menu.getTarget() instanceof appeng.parts.AEBasePart part ? net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey((net.minecraft.world.item.Item) part.getPartItem()).toString()
                    : menu.getBlockEntity() != null ? net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(menu.getBlockEntity().getBlockState().getBlock()).toString() : menu.getTarget().getClass().getName();
            return PigmeeConfiguration.describe(response, "ae2.settings", "ae2", family);
        }
        var setting = config.getSettings().stream().filter(candidate -> candidate.getName().equals(text(request, "setting"))).findFirst();
        if (setting.isEmpty()) return result("UNSUPPORTED_OPERATION");
        String value = text(request, "value"), expected = text(request, "expected_value");
        if (!expected.equals(config.exportSettings().get(setting.get().getName()))) return result("STALE_STATE");
        if (setting.get().getValues().stream().noneMatch(candidate -> candidate.name().equals(value))) return result("INVALID_REQUEST");
        setting.get().setFromString(config, value); menu.broadcastChanges();
        var response = result(value.equals(config.exportSettings().get(setting.get().getName())) && actor.nativeActionCurrent() ? "COMPLETED" : "TARGET_CHANGED");
        response.addProperty("setting", setting.get().getName()); response.addProperty("value", config.exportSettings().get(setting.get().getName())); return response;
    }
    void revoke(UUID actor) {
        keys.values().removeIf(key -> key.actor.equals(actor)); providers.values().removeIf(provider -> provider.actor.equals(actor));
        for (var plan : plans.values()) if (plan.actor.equals(actor) && !plan.submitted) plan.cancelCalculation();
    }
    void recipesReloaded(java.util.function.BiConsumer<UUID, JsonObject> record) {
        for (var entry : plans.entrySet()) if (!entry.getValue().submitted && java.util.Set.of("RUNNING", "PLANNED").contains(taskStatus(entry.getValue()).get("status").getAsString())) {
            var plan = entry.getValue(); plan.recipeChanged = true; plan.future.cancel(true);
            var snapshot = result("TARGET_CHANGED"); snapshot.addProperty("task_id", entry.getKey().toString()); snapshot.addProperty("submitted", false); record.accept(plan.actor, snapshot);
        }
    }
    void diagnostics(UUID actor, java.util.function.BiConsumer<UUID, JsonObject> record) {
        for (var entry : plans.entrySet()) {
            if (!entry.getValue().actor.equals(actor)) continue;
            JsonObject snapshot;
            try { snapshot = taskStatus(entry.getValue()); }
            catch (RuntimeException unavailable) { snapshot = result("INTERRUPTED"); snapshot.addProperty("reason", "NATIVE_STATE_UNAVAILABLE"); }
            snapshot.addProperty("task_id", entry.getKey().toString()); snapshot.addProperty("kind", "AE2_CRAFT"); snapshot.addProperty("submitted", entry.getValue().submitted);
            if (entry.getValue().link != null) snapshot.addProperty("crafting_id", entry.getValue().link.getCraftingID().toString()); record.accept(entry.getValue().actor, snapshot);
        }
    }
}

package com.moakiee.pigmeecraft.blockentity;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.me.service.CraftingService;
import com.moakiee.ae2lt.item.ClosedLoopPatternItem;
import com.moakiee.ae2lt.logic.tianshu.TianshuFunctionProfile;
import com.moakiee.ae2lt.logic.tianshu.loop.ClosedLoopPatternDecoder;
import com.moakiee.ae2lt.logic.tianshu.loop.ClosedLoopPatternPayload;
import com.moakiee.ae2lt.logic.tianshu.loop.ClosedLoopPatternRepository;
import com.moakiee.ae2lt.logic.tianshu.maintenance.TianshuInventoryMaintenanceService;
import com.moakiee.ae2lt.registry.ModItems;
import com.moakiee.thunderbolt.core.crafting.support.CraftingPatternDelegates;
import com.moakiee.thunderbolt.core.crafting.support.CraftingProviderChangeTracker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Private storage and terminal functions of one BI CPU. Seeds are never mounted as ME inventory. */
final class BigMentalmathFunctions {
    // Two 3x3 cooling faces, one port and one seed store, leaving 16 pattern stores.
    static final TianshuFunctionProfile PROFILE = new TianshuFunctionProfile(16, 1);
    final ClosedLoopPatternRepository patterns = new ClosedLoopPatternRepository(PROFILE::closedLoopPatternCapacity);
    final TianshuInventoryMaintenanceService maintenance;
    UUID id = UUID.randomUUID();

    private final BigPigmeeMentalmathUnitBlockEntity host;
    private final Map<AEKey, Long> seeds = new LinkedHashMap<>();
    private final Map<ClosedLoopPatternPayload, ClosedLoopPatternDecoder.DecodedPayload> decoded = new IdentityHashMap<>();
    private final CraftingProviderChangeTracker changes = new CraftingProviderChangeTracker();
    private record Candidate(List<IPatternDetails> members, IPatternDetails pattern) {}
    private List<Candidate> candidates = List.of();
    private List<IPatternDetails> published = List.of();
    private boolean dirty = true;

    BigMentalmathFunctions(BigPigmeeMentalmathUnitBlockEntity host) {
        this.host = host;
        maintenance = new TianshuInventoryMaintenanceService(host);
    }

    boolean hasContents() {
        return !seeds.isEmpty() || patterns.size() > 0 || maintenance.repository().size() > 0
                || maintenance.reservedStock().size() > 0 || !maintenance.getRequestedJobs().isEmpty();
    }

    void tick() {
        if (!host.isCpuActive()) {
            changes.reset();
            return;
        }
        // A refill or a job can move many seed variants. Publish a single complete snapshot
        // before maintenance plans its next job, never halfway through a transfer.
        if (dirty || !candidates.isEmpty() && changes.shouldRecheck(host.getGrid().getCraftingService())
                && !published.equals(withAvailableMembers())) {
            ICraftingProvider.requestUpdate(host.getMainNode());
        }
        maintenance.tick();
    }

    void patternsChanged() {
        decoded.clear();
        changed();
        if (host.isCpuActive()) ICraftingProvider.requestUpdate(host.getMainNode());
    }

    private void changed() {
        dirty = true;
        host.markCpuDirty();
    }

    List<IPatternDetails> availablePatterns() {
        if (host.getLevel() == null || host.getGrid() == null) return List.of();
        if (dirty) {
            candidates = buildCandidates();
            dirty = false;
        }
        published = withAvailableMembers();
        return published;
    }

    private List<IPatternDetails> withAvailableMembers() {
        var grid = host.getGrid();
        if (grid == null || !(grid.getCraftingService() instanceof CraftingService crafting)) return List.of();
        var result = new ArrayList<IPatternDetails>();
        for (var candidate : candidates) {
            if (candidate.members().stream().allMatch(member ->
                    crafting.getProviders(CraftingPatternDelegates.forProviderLookup(member)).iterator().hasNext())) {
                result.add(candidate.pattern());
            }
        }
        return List.copyOf(result);
    }

    private List<Candidate> buildCandidates() {
        var level = host.getLevel();
        var result = new ArrayList<Candidate>();
        var snapshot = Map.copyOf(seeds);
        var item = (ClosedLoopPatternItem) ModItems.CLOSED_LOOP_PATTERN.get();
        for (var pattern : patterns.activePatterns()) {
            if (!pattern.enabled()) continue;
            try {
                var details = decoded.computeIfAbsent(pattern, p -> ClosedLoopPatternDecoder.decodePayload(p, level));
                if (!details.valid()) continue;
                var definition = AEItemKey.of(item.createStack(pattern, level.registryAccess()));
                if (definition != null) {
                    result.add(new Candidate(details.members(), details.createDetails(definition, level, id, ignored -> snapshot)));
                }
            } catch (RuntimeException ignored) {
                // A stale member from another mod must not disable the other stored loops.
            }
        }
        return List.copyOf(result);
    }

    long move(AEKey key, long amount, Actionable mode, boolean insert) {
        if (key == null || amount <= 0) return 0;
        long stored = seeds.getOrDefault(key, 0L);
        long moved = Math.min(amount, insert ? Long.MAX_VALUE - stored : stored);
        if (moved > 0 && mode == Actionable.MODULATE) {
            long remaining = insert ? stored + moved : stored - moved;
            if (remaining == 0) seeds.remove(key);
            else seeds.put(key, remaining);
            changed();
        }
        return moved;
    }

    KeyCounter extractVariants(AEKey planned, long amount, Predicate<AEKey> accepts, Actionable mode) {
        var result = new KeyCounter();
        if (planned == null || amount <= 0 || accepts == null) return result;
        var keys = new ArrayList<>(seeds.keySet());
        keys.sort(Comparator.comparing((AEKey key) -> key.getId().toString()).thenComparing(Object::toString));
        if (keys.remove(planned)) keys.addFirst(planned);
        for (var key : keys) {
            if (!accepts.test(key)) continue;
            long taken = move(key, amount, mode, false);
            if (taken > 0) result.add(key, taken);
            amount -= taken;
            if (amount == 0) break;
        }
        return result;
    }

    KeyCounter seedSnapshot() {
        var result = new KeyCounter();
        seeds.forEach(result::set);
        return result;
    }

    void write(CompoundTag tag, HolderLookup.Provider registries) {
        tag.store("TianshuId", net.minecraft.core.UUIDUtil.CODEC, id);
        var data = new CompoundTag();
        patterns.writeTo(data, registries);
        tag.put("ClosedLoopPatterns", data);
        var inventory = new ListTag();
        var ops = registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        seeds.forEach((key, amount) -> GenericStack.CODEC
                .encodeStart(ops, new GenericStack(key, amount)).result().ifPresent(inventory::add));
        tag.put("Seeds", inventory);
        var rules = new CompoundTag();
        maintenance.writeTo(rules, registries);
        tag.put("InventoryMaintenance", rules);
    }

    void read(CompoundTag tag, HolderLookup.Provider registries) {
        tag.read("TianshuId", net.minecraft.core.UUIDUtil.CODEC).ifPresent(value -> id = value);
        patterns.readFrom(tag.getCompoundOrEmpty("ClosedLoopPatterns"), registries);
        seeds.clear();
        var ops = registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        for (var entry : tag.getListOrEmpty("Seeds")) {
            var stack = GenericStack.CODEC.parse(ops, entry).result().orElse(null);
            if (stack != null && stack.amount() > 0) seeds.put(stack.what(), stack.amount());
        }
        maintenance.readFrom(tag.getCompoundOrEmpty("InventoryMaintenance"), registries);
        decoded.clear();
        candidates = List.of();
        published = List.of();
        changes.reset();
        dirty = true;
    }
}

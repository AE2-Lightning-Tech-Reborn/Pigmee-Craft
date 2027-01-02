package com.moakiee.pigmeecraft.menu;

import com.moakiee.pigmeecraft.block.PigmeeDimensionBlock;
import com.moakiee.pigmeecraft.blockentity.PigmeeDimensionBlockEntity;
import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionData;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionMaterials;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionTravel;
import com.moakiee.pigmeecraft.dimension.PigmeeChunkGenerator;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionKind;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionPattern;
import com.moakiee.pigmeecraft.network.PigmeeDimensionActionPacket;
import com.moakiee.pigmeecraft.registry.PigmeeMenuTypes;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** No inventory slots: material selectors are samples, not copied or consumed items. */
public final class PigmeeDimensionMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final Level level;
    private final PigmeeDimensionBlockEntity host;
    private final CompoundTag snapshot;

    public PigmeeDimensionMenu(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        this(id, inventory, data.readBlockPos(), data.readNbt());
    }

    private PigmeeDimensionMenu(int id, Inventory inventory, BlockPos pos, CompoundTag snapshot) {
        super(PigmeeMenuTypes.PIGMEE_DIMENSION.get(), id);
        this.pos = pos.immutable();
        this.level = inventory.player.level();
        this.host = level.getBlockEntity(pos) instanceof PigmeeDimensionBlockEntity be ? be : null;
        this.snapshot = snapshot == null ? new CompoundTag() : snapshot;
    }

    public int selected() { return snapshot.getIntOr("Selected", 0); }
    public int owned() { return snapshot.getIntOr("Owned", 0); }
    public int limit() { return snapshot.getIntOr("Limit", 0); }
    public boolean mayBind() { return snapshot.getBooleanOr("MayBind", false); }
    public int bound() { return snapshot.getIntOr("Bound", 0); }
    public UUID viewer() { return snapshot.read("Viewer", net.minecraft.core.UUIDUtil.CODEC).orElseThrow(); }

    public List<PigmeeDimensionData.Entry> entries() {
        return snapshot.getListOrEmpty("Entries").stream()
                .map(tag -> PigmeeDimensionData.Entry.load((CompoundTag) tag)).toList();
    }

    public static void open(ServerPlayer player, BlockPos pos) {
        open(player, pos, 0);
    }

    private static void open(ServerPlayer player, BlockPos pos, int selected) {
        var state = player.level().getBlockState(pos);
        if (!(state.getBlock() instanceof PigmeeDimensionBlock)
                || !(player.level().getBlockEntity(pos) instanceof PigmeeDimensionBlockEntity be)) return;
        var data = PigmeeDimensionData.get(player.level().getServer());
        var snapshot = new CompoundTag();
        snapshot.putInt("Selected", selected > 0 ? selected : be.dimensionId());
        snapshot.putInt("Owned", (int) data.countOwned(player.getUUID()));
        snapshot.putInt("Limit", PigmeeCommonConfig.maxOwnedPigmeeDimensionsPerPlayer());
        snapshot.putInt("Bound", be.dimensionId());
        snapshot.putBoolean("MayBind", player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER) || be.placer() == null || player.getUUID().equals(be.placer()));
        snapshot.store("Viewer", net.minecraft.core.UUIDUtil.CODEC, player.getUUID());
        var list = new ListTag();
        for (var entry : data.entries()) {
            if (entry.access().getPlayerAccess(player).canUse()) list.add(entry.saveForMenu());
        }
        snapshot.put("Entries", list);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, owner) -> new PigmeeDimensionMenu(id, inventory, pos, snapshot), state.getBlock().getName()),
                buf -> { buf.writeBlockPos(pos); buf.writeNbt(snapshot); });
    }

    public void handle(ServerPlayer player, PigmeeDimensionActionPacket packet) {
        if (player.containerMenu != this || packet.containerId() != containerId || !stillValid(player)) return;
        var data = PigmeeDimensionData.get(player.level().getServer());
        var entry = data.find(packet.dimensionId());
        var materials = PigmeeDimensionMaterials.all();
        if (packet.frame() < 0 || packet.frame() >= materials.size()
                || packet.center() < 0 || packet.center() >= materials.size()
                || packet.fill() < 0 || packet.fill() >= materials.size()) return;
        boolean custom = packet.kind() == PigmeeDimensionKind.CUSTOM;
        PigmeeChunkGenerator.Palette palette;
        try {
            var cells = custom ? PigmeeDimensionPattern.decode(packet.pattern()) : List.<net.minecraft.world.level.block.state.BlockState>of();
            if (!custom && packet.pattern().length != 0) return;
            palette = new PigmeeChunkGenerator.Palette(materials.get(packet.frame()).defaultBlockState(),
                    materials.get(packet.center()).defaultBlockState(), materials.get(packet.fill()).defaultBlockState(), cells);
        } catch (IllegalArgumentException ignored) { return; }
        // Only creation can choose a template. Existing dimensions keep their generation rules.
        if (packet.action() != PigmeeDimensionActionPacket.CREATE
                && (entry == null || entry.kind() != packet.kind())) return;
        boolean mayBind = player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER) || player.getUUID().equals(host.placer())
                || host.placer() == null;
        boolean changed = false;
        switch (packet.action()) {
            case PigmeeDimensionActionPacket.CREATE -> {
                if (mayBind) {
                    var created = data.create(player, packet.name(), packet.kind(), palette, packet.shared());
                    if (created != null) { host.bind(created.id()); changed = true; }
                }
            }
            case PigmeeDimensionActionPacket.BIND -> {
                if (mayBind && entry.access().getPlayerAccess(player).canUse()) {
                    host.bind(entry.id()); changed = true;
                }
            }
            case PigmeeDimensionActionPacket.ENTER -> {
                PigmeeDimensionTravel.enter(player, entry.id());
                return;
            }
            case PigmeeDimensionActionPacket.CONFIGURE -> {
                changed = data.configure(player, entry.id(), packet.name(), palette, packet.shared());
            }
            case PigmeeDimensionActionPacket.MEMBER -> {
                try {
                    changed = data.changeMember(player, entry.id(), UUID.fromString(packet.target()), packet.role());
                } catch (IllegalArgumentException ignored) {
                    var target = player.level().getServer().getPlayerList().getPlayerByName(packet.target());
                    if (target != null) changed = data.changeMember(player, entry.id(), target.getUUID(), packet.role());
                }
            }
            default -> { return; }
        }
        PigmeeDimensionTravel.message(player, changed ? "saved" : "rejected");
        open(player, pos, packet.action() == PigmeeDimensionActionPacket.CREATE ? host.dimensionId() : packet.dimensionId());
    }

    @Override
    public boolean stillValid(Player player) {
        return host != null && player.level() == level && level.getBlockEntity(pos) == host
                && player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) <= 64;
    }

    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}

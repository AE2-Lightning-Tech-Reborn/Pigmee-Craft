package com.moakiee.pigmeecraft.dimension;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nonnull;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.player.Player;

/** Standalone per-dimension ACL (OWNER/ADMIN/USER/BLOCKED, PUBLIC/PRIVATE) without AE2/LT dependencies. */
public final class PigmeeDimensionAccess {
    public static final int MAX_NAME_LENGTH = 24;

    public static final byte MEMBERSHIP_SET_USER = 0;
    public static final byte MEMBERSHIP_SET_ADMIN = 1;
    public static final byte MEMBERSHIP_CANCEL = 2;
    public static final byte MEMBERSHIP_TRANSFER_OWNERSHIP = 3;

    public static final int RESPONSE_SUCCESS = 0;
    public static final int RESPONSE_NO_PERMISSION = 1;
    public static final int RESPONSE_INVALID_USER = 2;

    public enum AccessLevel {
        OWNER, ADMIN, USER, BLOCKED;

        public static final AccessLevel[] VALUES = values();

        @Nonnull
        public static AccessLevel fromId(byte id) {
            return id < 0 || id >= VALUES.length ? BLOCKED : VALUES[id];
        }

        public byte getId() { return (byte) ordinal(); }
        public boolean canUse() { return this != BLOCKED; }
        public boolean isManager() { return this == OWNER || this == ADMIN; }
        public boolean isOwner() { return this == OWNER; }

        public int rank() {
            return switch (this) {
                case OWNER -> 3;
                case ADMIN -> 2;
                case USER -> 1;
                case BLOCKED -> 0;
            };
        }

        public boolean canActOnLevel(@Nonnull AccessLevel level) {
            if (!isManager()) return false;
            int ar = rank();
            int lr = level.rank();
            if (lr > ar) return false;
            return lr != ar || this == OWNER;
        }

        @Nonnull
        public static AccessLevel higher(@Nonnull AccessLevel a, @Nonnull AccessLevel b) {
            return a.rank() >= b.rank() ? a : b;
        }
    }

    public enum SecurityLevel {
        PUBLIC, ENCRYPTED, PRIVATE;

        public static final SecurityLevel[] VALUES = values();

        @Nonnull
        public static SecurityLevel fromId(byte id) {
            return id < 0 || id >= VALUES.length ? PUBLIC : VALUES[id];
        }

        public byte getId() { return (byte) ordinal(); }
    }

    public record MemberView(UUID uuid, String name, AccessLevel level) {}

    public java.util.List<MemberView> members() {
        return members.values().stream()
                .map(member -> new MemberView(member.uuid, member.name, member.level))
                .sorted(java.util.Comparator.comparing(MemberView::level).thenComparing(MemberView::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static final class Member {
        private final UUID uuid;
        private final String name;
        private AccessLevel level;

        private Member(UUID uuid, String name, AccessLevel level) {
            this.uuid = uuid;
            this.name = name;
            this.level = level;
        }

        private static Member create(Player player, AccessLevel level) {
            return new Member(player.getUUID(), player.getGameProfile().name(), level);
        }

        private static Member read(CompoundTag tag) {
            return new Member(tag.read("uuid", net.minecraft.core.UUIDUtil.CODEC).orElseThrow(), tag.getStringOr("name", ""), AccessLevel.fromId(tag.getByteOr("level", (byte) 0)));
        }

        private void write(CompoundTag tag) {
            tag.store("uuid", net.minecraft.core.UUIDUtil.CODEC, uuid);
            tag.putString("name", name);
            tag.putByte("level", level.getId());
        }
    }

    private int id;
    private String name;
    private UUID ownerUUID;
    private SecurityLevel security;
    private final Map<UUID, Member> members = new HashMap<>();

    public PigmeeDimensionAccess() {
        this(-1, "", new UUID(0, 0), SecurityLevel.PUBLIC);
    }

    public PigmeeDimensionAccess(int id, String name, @Nonnull UUID ownerUUID, @Nonnull SecurityLevel security) {
        this.id = id;
        this.name = name;
        this.ownerUUID = ownerUUID;
        this.security = security;
    }

    public PigmeeDimensionAccess(int id, String name, @Nonnull Player owner, @Nonnull SecurityLevel security) {
        this(id, name, owner.getUUID(), security);
        members.put(ownerUUID, Member.create(owner, AccessLevel.OWNER));
    }

    public int getId() { return id; }
    @Nonnull public String getName() { return name; }
    @Nonnull public UUID getOwnerUUID() { return ownerUUID; }
    @Nonnull public SecurityLevel getSecurity() { return security; }

    public boolean setName(@Nonnull String name) {
        if (!name.equals(this.name) && !name.isBlank() && name.length() <= MAX_NAME_LENGTH) {
            this.name = name;
            return true;
        }
        return false;
    }

    public boolean setSecurity(@Nonnull SecurityLevel security) {
        if (this.security != security) {
            this.security = security;
            return true;
        }
        return false;
    }

    @Nonnull
    public AccessLevel getPlayerAccess(@Nonnull Player player) {
        return getPlayerAccess(player.getUUID());
    }

    @Nonnull
    public AccessLevel getPlayerAccess(@Nonnull UUID uuid) {
        Member member = members.get(uuid);
        if (member != null) return member.level;
        return security == SecurityLevel.PUBLIC ? AccessLevel.USER : AccessLevel.BLOCKED;
    }

    public boolean enrollAsUser(@Nonnull Player player) {
        UUID uuid = player.getUUID();
        if (members.containsKey(uuid)) return false;
        members.put(uuid, Member.create(player, AccessLevel.USER));
        return true;
    }

    public int changeMembership(@Nonnull Player actor, @Nonnull UUID targetUUID, byte type) {
        AccessLevel actorAccess = getPlayerAccess(actor);
        Member current = members.get(targetUUID);
        AccessLevel targetLevel = current == null ? AccessLevel.BLOCKED : current.level;
        boolean targetIsOwner = targetLevel == AccessLevel.OWNER;
        boolean self = actor.getUUID().equals(targetUUID);

        switch (type) {
            case MEMBERSHIP_SET_USER -> {
                AccessLevel effective = AccessLevel.higher(targetLevel, AccessLevel.USER);
                if (!actorAccess.canActOnLevel(effective)) return RESPONSE_NO_PERMISSION;
                if (targetIsOwner && self) return RESPONSE_INVALID_USER;
                if (current == null) {
                    var server = actor.level().getServer();
                    if (server == null) return RESPONSE_INVALID_USER;
                    Player target = server.getPlayerList().getPlayer(targetUUID);
                    if (target == null) return RESPONSE_INVALID_USER;
                    members.put(targetUUID, Member.create(target, AccessLevel.USER));
                    return RESPONSE_SUCCESS;
                }
                if (current.level == AccessLevel.USER) return RESPONSE_INVALID_USER;
                current.level = AccessLevel.USER;
                return RESPONSE_SUCCESS;
            }
            case MEMBERSHIP_SET_ADMIN -> {
                AccessLevel effective = AccessLevel.higher(targetLevel, AccessLevel.ADMIN);
                if (!actorAccess.canActOnLevel(effective)) return RESPONSE_NO_PERMISSION;
                if (targetIsOwner && self) return RESPONSE_INVALID_USER;
                if (current == null) {
                    var server = actor.level().getServer();
                    if (server == null) return RESPONSE_INVALID_USER;
                    Player target = server.getPlayerList().getPlayer(targetUUID);
                    if (target == null) return RESPONSE_INVALID_USER;
                    members.put(targetUUID, Member.create(target, AccessLevel.ADMIN));
                    return RESPONSE_SUCCESS;
                }
                if (current.level == AccessLevel.ADMIN) return RESPONSE_INVALID_USER;
                current.level = AccessLevel.ADMIN;
                return RESPONSE_SUCCESS;
            }
            case MEMBERSHIP_CANCEL -> {
                if (current == null) return RESPONSE_INVALID_USER;
                if (self) {
                    if (targetIsOwner) return RESPONSE_INVALID_USER;
                } else if (!actorAccess.canActOnLevel(targetLevel)) {
                    return RESPONSE_NO_PERMISSION;
                }
                members.remove(targetUUID);
                return RESPONSE_SUCCESS;
            }
            case MEMBERSHIP_TRANSFER_OWNERSHIP -> {
                if (!actorAccess.canActOnLevel(AccessLevel.OWNER)) return RESPONSE_NO_PERMISSION;
                if (targetIsOwner) return RESPONSE_INVALID_USER;
                if (current != null) {
                    current.level = AccessLevel.OWNER;
                } else {
                    var server = actor.level().getServer();
                    if (server == null) return RESPONSE_INVALID_USER;
                    Player target = server.getPlayerList().getPlayer(targetUUID);
                    if (target == null) return RESPONSE_INVALID_USER;
                    members.put(targetUUID, Member.create(target, AccessLevel.OWNER));
                }
                return RESPONSE_SUCCESS;
            }
            default -> {
                return RESPONSE_INVALID_USER;
            }
        }
    }

    public void writeToTag(@Nonnull CompoundTag tag) {
        tag.putInt("id", id);
        tag.putString("name", name);
        tag.store("owner", net.minecraft.core.UUIDUtil.CODEC, ownerUUID);
        tag.putByte("security", security.getId());
        if (!members.isEmpty()) {
            ListTag list = new ListTag();
            for (Member m : members.values()) {
                CompoundTag sub = new CompoundTag();
                m.write(sub);
                list.add(sub);
            }
            tag.put("members", list);
        }
    }

    public void readFromTag(@Nonnull CompoundTag tag) {
        id = tag.getIntOr("id", 0);
        name = tag.getStringOr("name", "");
        ownerUUID = tag.read("owner", net.minecraft.core.UUIDUtil.CODEC).orElseThrow();
        security = SecurityLevel.fromId(tag.getByteOr("security", (byte) 0));
        members.clear();
        ListTag list = tag.getListOrEmpty("members");
        for (int i = 0; i < list.size(); i++) {
            Member m = Member.read(list.getCompoundOrEmpty(i));
            members.put(m.uuid, m);
        }
    }
}

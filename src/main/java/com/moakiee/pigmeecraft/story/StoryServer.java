package com.moakiee.pigmeecraft.story;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.event.PigmeeFumoGiftHandler;
import com.moakiee.pigmeecraft.firework.PigmeeFireworks;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = PigmeeCraft.MODID)
public final class StoryServer {
    private static final String KEY = "pigmeecraft:story";
    private static final Map<UUID, Integer> LAST_MOVE = new HashMap<>();
    private static final Map<UUID, Integer> PENDING_OFFLINE = new HashMap<>();
    private StoryServer() {}

    private static CompoundTag read(ServerPlayer p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
    }

    private static void save(ServerPlayer p, Story story) {
        var root = p.getPersistentData();
        var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        story.savedAt = System.currentTimeMillis();
        persisted.put(KEY, story.save());
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static boolean reading(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !(p instanceof FakePlayer)
                && p.isHolding(PigmeeItems.STORY_BOOK.get());
    }

    private static int firstNewBadge(int before, int after) {
        int diff = after & ~before;
        return diff == 0 ? -1 : Integer.numberOfTrailingZeros(diff);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !read(p).isEmpty()) {
            Story s = Story.load(read(p));
            int credited = s.catchUp(System.currentTimeMillis());
            if (credited >= 30) {
                PENDING_OFFLINE.merge(p.getUUID(), credited, Integer::sum);
            }
            save(p, s);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            LAST_MOVE.remove(p.getUUID());
            PENDING_OFFLINE.remove(p.getUUID());
            WorldFinder.onLogout(p.getUUID());
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        WorldFinder.onServerStopped();
    }

    @SubscribeEvent
    public static void tick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        var data = read(p);
        if (data.isEmpty()) return;
        Story s = Story.load(data);
        int beforeBadges = s.badges;
        s.advance(1);
        save(p, s);
        if (reading(p)) {
            int newBadge = firstNewBadge(beforeBadges, s.badges);
            String notice = newBadge == 0 ? "friend" : "";
            sync(p, s, StoryPackets.View.UPDATE, notice, newBadge == 0 ? -1 : newBadge, 0);
        }
    }

    public static void open(ServerPlayer p) {
        if (!reading(p)) return;
        boolean started = !read(p).isEmpty();
        Story s = Story.load(read(p));
        save(p, s);
        Integer offline = PENDING_OFFLINE.remove(p.getUUID());
        sync(p, s, StoryPackets.View.BOOK, "", -1, started && offline != null ? offline : 0);
    }

    private static void sync(ServerPlayer p, Story s, StoryPackets.View view, String notice,
            int badge, int offlineSeconds) {
        var tag = s.save();
        tag.putBoolean("Gift", PigmeeFumoGiftHandler.receivedGift(p));
        tag.putString("Notice", notice);
        if (badge >= 0) tag.putInt("NewBadge", badge);
        if (offlineSeconds > 0) tag.putInt("Offline", offlineSeconds);
        StoryPackets.send(p, view, tag);
    }

    static void move(ServerPlayer p, StoryPackets.Move move) {
        int now = p.server.getTickCount();
        if (!reading(p) || read(p).isEmpty() || LAST_MOVE.getOrDefault(p.getUUID(), -1) == now) return;
        LAST_MOVE.put(p.getUUID(), now);
        Story s = Story.load(read(p));
        String notice = "";
        int newBadge = -1;
        if (move.action() == Story.Action.SEND) {
            if (!s.waiting() || s.sent) return;
            if (!deliver(p, s)) notice = "space";
            else notice = "finish";
        } else {
            int beforeBadges = s.badges;
            int tech = s.tech;
            s.act(move.action(), move.index(), move.value());
            int unlocked = firstNewBadge(beforeBadges, s.badges);
            if (unlocked == 0) notice = "friend";
            else if (tech == 0 && s.tech == 1) notice = "math";
            else if (unlocked > 0) newBadge = unlocked;
        }
        save(p, s);
        sync(p, s, StoryPackets.View.UPDATE, notice, newBadge, 0);
    }

    // Reserve all three slots first. Nothing is dropped or partially paid if the inventory is full.
    private static boolean deliver(ServerPlayer p, Story s) {
        var inventory = p.getInventory();
        int[] slots = new int[3];
        int found = 0;
        for (int i = 0; i < inventory.items.size() && found < slots.length; i++) {
            if (inventory.items.get(i).isEmpty()) slots[found++] = i;
        }
        if (found != slots.length) return false;
        var doll = new ItemStack(PigmeeFumos.WORLD_PIGMEE_ITEM.get());
        doll.setHoverName(Component.translatable("story.pigmeecraft.owner", p.getGameProfile().getName()));
        var rockets = new ItemStack(Items.FIREWORK_ROCKET, 3);
        var fireworks = rockets.getOrCreateTagElement("Fireworks");
        fireworks.putByte("Flight", (byte) 1);
        var explosions = new net.minecraft.nbt.ListTag();
        explosions.add(PigmeeFireworks.displayStar().getTagElement("Explosion").copy());
        fireworks.put("Explosions", explosions);
        s.finish();
        save(p, s);
        inventory.setItem(slots[0], doll);
        inventory.setItem(slots[1], new ItemStack(PigmeeItems.HONEY_GLAZED_CARROT.get(), 3));
        inventory.setItem(slots[2], rockets);
        inventory.setChanged();
        var advancement = p.server.getAdvancements().getAdvancement(PigmeeCraft.id("main/it_was_you"));
        if (advancement != null) p.getAdvancements().award(advancement, "send");
        return true;
    }
}

package com.moakiee.pigmeecraft.story;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.event.PigmeeFumoGiftHandler;
import com.moakiee.pigmeecraft.firework.PigmeeFireworks;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = PigmeeCraft.MODID)
public final class StoryServer {
    private static final String KEY = "pigmeecraft:story";
    private static final Map<ServerPlayer, Integer> LAST_MOVE = new WeakHashMap<>();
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

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !read(p).isEmpty()) {
            Story s = Story.load(read(p));
            s.catchUp(System.currentTimeMillis());
            save(p, s);
        }
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        var data = read(p);
        if (data.isEmpty()) return;
        Story s = Story.load(data);
        s.advance(1);
        save(p, s);
        if (reading(p)) sync(p, s, StoryPackets.View.UPDATE, "");
    }

    public static void open(ServerPlayer p) {
        if (!reading(p)) return;
        Story s = Story.load(read(p));
        save(p, s);
        sync(p, s, StoryPackets.View.BOOK, "");
    }

    private static void sync(ServerPlayer p, Story s, StoryPackets.View view, String notice) {
        var tag = s.save();
        tag.putBoolean("Gift", PigmeeFumoGiftHandler.receivedGift(p));
        tag.putString("Notice", notice);
        StoryPackets.send(p, view, tag);
    }

    static void move(ServerPlayer p, StoryPackets.Move move) {
        if (!reading(p) || read(p).isEmpty() || LAST_MOVE.getOrDefault(p, -1) == p.tickCount) return;
        LAST_MOVE.put(p, p.tickCount);
        Story s = Story.load(read(p));
        String notice = "";
        if (move.action() == Story.Action.SEND) {
            if (!s.waiting() || s.sent) return;
            if (!deliver(p, s)) notice = "space";
            else notice = "finish";
        } else {
            boolean met = s.badge(0);
            int tech = s.tech;
            s.act(move.action(), move.index(), move.value());
            if (!met && s.badge(0)) notice = "friend";
            else if (tech == 0 && s.tech == 1) notice = "math";
        }
        save(p, s);
        sync(p, s, StoryPackets.View.UPDATE, notice);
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
        doll.set(DataComponents.CUSTOM_NAME, Component.translatable("story.pigmeecraft.owner", p.getGameProfile().getName()));
        var rockets = new ItemStack(Items.FIREWORK_ROCKET, 3);
        rockets.set(DataComponents.FIREWORKS, new Fireworks(1,
                List.of(PigmeeFireworks.displayStar().get(DataComponents.FIREWORK_EXPLOSION))));
        s.finish();
        save(p, s);
        inventory.setItem(slots[0], doll);
        inventory.setItem(slots[1], new ItemStack(PigmeeItems.HONEY_GLAZED_CARROT.get(), 3));
        inventory.setItem(slots[2], rockets);
        inventory.setChanged();
        var advancement = p.server.getAdvancements().get(PigmeeCraft.id("main/it_was_you"));
        if (advancement != null) p.getAdvancements().award(advancement, "send");
        return true;
    }
}

package com.moakiee.pigmeecraft.debug;

import com.moakiee.ae2lt.registry.ModFumos;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import com.moakiee.ae2lt.event.NaturalLightningTransformationHandler;
import com.moakiee.ae2lt.registry.ModAttachmentTypes;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;

public final class PigmeeLightningSenseGameTests {
    public static void tintRequiresBothEquipmentAndNaturalOrigin(GameTestHelper h) {
        var player = player(h);
        var natural = bolt(h, true);
        var artificial = bolt(h, false);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get()));
        h.assertTrue(com.moakiee.pigmeecraft.integration.lt.LightningTechPigmeeFeatures.shouldTintLightning(player, natural),
                "Equipped Pigmee must tint LT natural lightning");
        h.assertTrue(!com.moakiee.pigmeecraft.integration.lt.LightningTechPigmeeFeatures.shouldTintLightning(player, artificial),
                "Artificial lightning must keep its original color");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get()));
        h.assertTrue(!com.moakiee.pigmeecraft.integration.lt.LightningTechPigmeeFeatures.shouldTintLightning(player, natural),
                "Holding a Pigmee must not enable the LT effect");
        natural.discard();
        artificial.discard();
        h.succeed();
    }

    public static void naturalOriginTravelsInTheSpawnBundle(GameTestHelper h) {
        var bolt = bolt(h, true);
        h.assertTrue(Boolean.TRUE.equals(bolt.getExistingDataOrNull(ModAttachmentTypes.NATURAL_LIGHTNING)),
                "Natural marker was not copied by the real entity join event");
        var player = player(h);
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(h.getLevel().getServer(),
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public boolean hasChannel(net.minecraft.resources.Identifier id) {
                return SyncAttachmentsPayload.TYPE.id().equals(id);
            }
        };
        var packets = new ArrayList<Packet<? super ClientGamePacketListener>>();
        new ServerEntity(h.getLevel(), bolt, net.minecraft.world.entity.UpdateInterval.NEVER, false, new ServerEntity.Synchronizer() {
            public void sendToTrackingPlayers(Packet<? super ClientGamePacketListener> packet) {}
            public void sendToTrackingPlayersAndSelf(Packet<? super ClientGamePacketListener> packet) {}
            public void sendToTrackingPlayersFiltered(Packet<? super ClientGamePacketListener> packet,
                    java.util.function.Predicate<net.minecraft.server.level.ServerPlayer> predicate) {}
        })
                .sendPairingData(player, packets::add);
        h.assertTrue(packets.getFirst() instanceof ClientboundAddEntityPacket, "Entity must spawn before its metadata");
        var payload = packets.stream()
                .filter(packet -> packet instanceof ClientboundCustomPayloadPacket)
                .map(packet -> ((ClientboundCustomPayloadPacket) packet).payload())
                .filter(packet -> packet instanceof SyncAttachmentsPayload)
                .map(packet -> (SyncAttachmentsPayload) packet)
                .filter(packet -> packet.types().contains(ModAttachmentTypes.NATURAL_LIGHTNING.get()))
                .findFirst().orElseThrow();
        h.assertTrue(payload.target().equals(new SyncAttachmentsPayload.EntityTarget(bolt.getId())),
                "Origin must be attached to this bolt, not broadcast as global state");
        h.assertTrue(payload.syncPayload().length == 2 && payload.syncPayload()[0] == 1
                        && payload.syncPayload()[1] == 1,
                "Initial sync must contain the present, true origin flag");
        bolt.discard();
        h.succeed();
    }

    public static void artificialLightningWithoutPlayerCauseStaysArtificial(GameTestHelper h) {
        var bolt = bolt(h, false);
        h.assertTrue(bolt.getCause() == null, "Command-like fixture must have no player cause");
        h.assertTrue(!bolt.hasData(ModAttachmentTypes.NATURAL_LIGHTNING), "Null cause is not natural lightning");
        bolt.discard();
        h.succeed();
    }

    public static void allPigmeesWorkOnlyWhenWorn(GameTestHelper h) {
        var player = player(h);
        for (var item : new net.minecraft.world.item.Item[] {PigmeeFumos.PIGMEE_FUMO_ITEM.get(),
                PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(), PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get(),
                PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get()}) {
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(item));
            h.assertTrue(com.moakiee.pigmeecraft.item.PigmeeEquipment.isWearingPigmee(player), "Pigmee head variant missing: " + item);
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
            h.assertTrue(!com.moakiee.pigmeecraft.item.PigmeeEquipment.isWearingPigmee(player), "Holding Pigmee must not enable the effect");
        }
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModFumos.MOAKIEE_FUMO_ITEM.get()));
        h.assertTrue(!com.moakiee.pigmeecraft.item.PigmeeEquipment.isWearingPigmee(player), "Unrelated Fumo must not enable the effect");
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        h.assertTrue(!com.moakiee.pigmeecraft.item.PigmeeEquipment.isWearingPigmee(player), "Normal helmets must not enable the effect");
        h.assertTrue(ModList.get().isLoaded("curios") == Boolean.getBoolean("ae2lt.pigmeeSenseWithCurios"),
                "Optional dependency test did not load the requested environment");
        h.succeed();
    }

    public static void curiosHeadSlotWorksWhenInstalled(GameTestHelper h) {
        if (ModList.get().isLoaded("curios")) CuriosChecks.run(h);
        h.succeed();
    }

    private static LightningBolt bolt(GameTestHelper h, boolean natural) {
        var bolt = EntityTypes.LIGHTNING_BOLT.create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        bolt.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1, 2, 1)));
        bolt.setVisualOnly(true);
        if (natural) bolt.getPersistentData().putBoolean(
                NaturalLightningTransformationHandler.NATURAL_WEATHER_LIGHTNING_TAG, true);
        h.assertTrue(h.getLevel().addFreshEntity(bolt), "Could not spawn test bolt");
        return bolt;
    }

    private static FakePlayer player(GameTestHelper h) {
        return new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "PigmeeLightningQA"));
    }

    private static final class CuriosChecks {
        private static void run(GameTestHelper h) {
            var player = player(h);
            // Fake players skip the login event that initializes Curios slots.
            var inventory = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player).orElseThrow();
            inventory.loadDatapacks();
            var head = inventory.getStacksHandler("head").orElseThrow();
            h.assertTrue(head.getSlots() > 0, "Pigmee Curios head slot must exist");
            head.getStacks().setStackInSlot(0, new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get()));
            h.assertTrue(com.moakiee.pigmeecraft.item.PigmeeEquipment.isWearingPigmee(player), "Functional Curios head slot must enable the effect");
            head.getStacks().setStackInSlot(0, ItemStack.EMPTY);
            h.assertTrue(!com.moakiee.pigmeecraft.item.PigmeeEquipment.isWearingPigmee(player), "Unequipping Curios must disable the effect");
            if (head.getCosmeticStacks().getSlots() > 0) {
                head.getCosmeticStacks().setStackInSlot(0, new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get()));
                h.assertTrue(!com.moakiee.pigmeecraft.item.PigmeeEquipment.isWearingPigmee(player), "Cosmetic slot must not grant the effect");
            }
        }
    }
}

package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.item.PigmeeEquipment;
import com.mojang.authlib.GameProfile;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class FlyingPigmeeGameTests {
    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void helmetGrantsFlightAndRemovalStopsIt(GameTestHelper h) {
        var player = player(h);
        player.setItemSlot(EquipmentSlot.HEAD, flying());
        tick(player);
        h.assertTrue(player.mayFly(), "Worn flying Pigmee must grant flight");
        h.assertTrue(!player.getAbilities().mayfly, "Must not change the game-mode flight flag");
        h.assertTrue(!player.getAbilities().flying, "Equipping must not force takeoff");
        h.assertTrue(PigmeeEquipment.isWearingPigmee(player), "New variant must retain Pigmee lightning sense");
        player.getAbilities().flying = true;
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        tick(player);
        h.assertTrue(!player.mayFly() && !player.getAbilities().flying, "Removal must revoke flight and stop hovering");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void inventoryAndOtherPigmeesDoNotGrantFlight(GameTestHelper h) {
        var player = player(h);
        player.getInventory().add(flying());
        player.setItemSlot(EquipmentSlot.MAINHAND, flying());
        player.setItemSlot(EquipmentSlot.OFFHAND, flying());
        for (var item : new net.minecraft.world.item.Item[] {PigmeeFumos.PIGMEE_FUMO_ITEM.get(),
                PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get(), PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(),
                PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get(),
                (ModList.get().isLoaded("ae2lt") ? PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get() : PigmeeFumos.PIGMEE_FUMO_ITEM.get())}) {
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(item));
            tick(player);
            h.assertTrue(!player.mayFly(), "Only the worn flying variant should grant flight: " + item);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void otherFlightSourcesSurviveRemoval(GameTestHelper h) {
        var player = player(h);
        var other = new AttributeModifier(PigmeeCraft.id("test_other_flight"), 1,
                AttributeModifier.Operation.ADD_VALUE);
        var attribute = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        attribute.addTransientModifier(other);
        player.setItemSlot(EquipmentSlot.HEAD, flying());
        tick(player);
        player.getAbilities().flying = true;
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        tick(player);
        h.assertTrue(attribute.hasModifier(other.id()) && player.mayFly() && player.getAbilities().flying,
                "Removal must preserve another mod's modifier and active flight");
        attribute.removeModifier(other.id());
        for (var mode : new GameType[] {GameType.CREATIVE, GameType.SPECTATOR}) {
            player.setGameMode(mode);
            player.setItemSlot(EquipmentSlot.HEAD, flying());
            tick(player);
            player.getAbilities().flying = true;
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            tick(player);
            h.assertTrue(player.mayFly() && player.getAbilities().flying, "Removal broke " + mode + " flight");
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void modifierDoesNotStackOrPersistAfterDeath(GameTestHelper h) {
        var player = player(h);
        player.setItemSlot(EquipmentSlot.HEAD, flying());
        for (int i = 0; i < 100; i++) tick(player);
        var attribute = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        h.assertTrue(attribute.getModifiers().size() == 1, "Repeated ticks must not stack modifiers");
        h.assertTrue(!attribute.save().toString().contains("pigmeecraft:flying_pigmee"),
                "Flight modifier must not survive as a permanent saved grant");
        player.setHealth(0);
        tick(player);
        h.assertTrue(!player.mayFly(), "Dead players must lose the Pigmee modifier");
        var respawned = player(h);
        tick(respawned);
        h.assertTrue(!respawned.mayFly(), "New player without equipment must not inherit flight");
        respawned.setItemSlot(EquipmentSlot.HEAD, flying());
        tick(respawned);
        h.assertTrue(respawned.mayFly(), "Restored equipment must restore flight");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void pigmeeFlightIsQuarterSpeedWithoutChangingBaseAbilities(GameTestHelper h) {
        var player = player(h);
        player.setItemSlot(EquipmentSlot.HEAD, flying());
        tick(player);
        player.getAbilities().flying = true;
        h.assertTrue(Math.abs(player.movementFlightSpeed() - 0.0125F) < 0.00001F, "Flight must be 1/4 speed");
        player.setSprinting(true);
        h.assertTrue(Math.abs(player.movementFlightSpeed() - 0.025F) < 0.00001F, "Sprint flight must also be 1/4 speed");
        player.setSprinting(false);
        h.assertTrue(Math.abs(player.getAbilities().getFlyingSpeed() - 0.05F) < 0.00001F,
                "Saved/networked base speed must remain unchanged");
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        h.assertTrue(Math.abs(player.movementFlightSpeed() - 0.05F) < 0.00001F, "Creative flight must keep its speed");
        player.setGameMode(GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        tick(player);
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;
        h.assertTrue(Math.abs(player.movementFlightSpeed() - 0.05F) < 0.00001F, "Other flight must keep its speed");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void curiosFunctionalAndCosmeticSlots(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("curios") == Boolean.getBoolean("pigmee.flightTestWithCurios"),
                "Incorrect optional-dependency environment");
        if (ModList.get().isLoaded("curios")) CuriosChecks.run(h);
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void placeableVariantHasNoOldNamespaceAlias(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, PigmeeFumos.FLYING_PIGMEE_FUMO.get());
        h.assertTrue(h.getBlockEntity(pos) instanceof FumoBlockEntity, "New Pigmee must be a working Fumo block");
        h.assertTrue(!BuiltInRegistries.ITEM.containsKey(
                net.minecraft.resources.ResourceLocation.parse("ae2lt:flying_pigmee_fumo")),
                "New content must not create a fictitious legacy alias");
        h.succeed();
    }

    private static ItemStack flying() { return PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.toStack(); }

    private static FlightPlayer player(GameTestHelper h) {
        var player = new FlightPlayer(h.getLevel());
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static final class FlightPlayer extends FakePlayer {
        private FlightPlayer(net.minecraft.server.level.ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "FlyingPigmeeQA"));
        }

        private float movementFlightSpeed() { return getFlyingSpeed(); }
    }

    private static void tick(FakePlayer player) {
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
    }

    private static final class CuriosChecks {
        private static void run(GameTestHelper h) {
            var player = player(h);
            var head = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player)
                    .flatMap(inventory -> inventory.getStacksHandler("head")).orElseThrow();
            head.getStacks().setStackInSlot(0, flying());
            tick(player);
            h.assertTrue(player.mayFly(), "Functional head Curio must grant flight");
            player.setItemSlot(EquipmentSlot.HEAD, flying());
            tick(player);
            head.getStacks().setStackInSlot(0, ItemStack.EMPTY);
            tick(player);
            h.assertTrue(player.mayFly(), "Removing one of two equipped Pigmees must retain flight");
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            tick(player);
            h.assertTrue(!player.mayFly(), "Removing the last Pigmee must revoke flight");
            if (head.getCosmeticStacks().getSlots() > 0) {
                head.getCosmeticStacks().setStackInSlot(0, flying());
                tick(player);
                h.assertTrue(!player.mayFly(), "Cosmetic Pigmee must not grant flight");
            }
        }
    }
}

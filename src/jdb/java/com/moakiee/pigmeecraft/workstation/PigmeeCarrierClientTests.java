package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeClientIdentity;
import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeCarrierClientTests {
    private static final BlockPos FLOOR = new BlockPos(24, 99, 24);
    private static final InteractionHand CARRIER_HAND = InteractionHand.OFF_HAND;
    private static int ticks, phase;
    private static UUID actorId;
    private static boolean done;
    private static CompletableFuture<Void> work;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeCarrierClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        try {
            if (++ticks > 1600) throw new AssertionError("carrier client timeout at phase " + phase);
            if (mc.player == null || mc.getSingleplayerServer() == null || mc.level == null || ticks % 10 != 0) return;
            if (work != null) {
                if (!work.isDone()) return;
                work.join();
            }
            mc.setWindowActive(true);
            switch (phase) {
                case 0 -> {
                    GLFW.glfwHideWindow(mc.getWindow().getWindow());
                    server(mc, owner -> {
                        var level = owner.serverLevel();
                        PigmeeCarrierGameTests.buildSpace(level, FLOOR);
                        owner.setGameMode(GameType.SURVIVAL);
                        moveNear(owner, level);
                        owner.getInventory().clearContent();
                        owner.getInventory().selected = 0;
                        owner.getInventory().setItem(0, PigmeeItems.PIGMEE_REMOTE_CONTROL.toStack());
                        owner.getInventory().setItem(1, new ItemStack(Items.STICK, 19));
                        owner.setItemInHand(CARRIER_HAND, PigmeeItems.PIGMEE_CARRIER.toStack());
                        var actor = manager(owner).create(owner.getUUID(), level, Vec3.atBottomCenterOf(FLOOR.above()), 0);
                        actorId = actor.getUUID();
                        actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
                        if (ModList.get().isLoaded("mekanism")) {
                            var pack = mekanism.common.registries.MekanismItems.JETPACK.asStack();
                            pack.getCapability(mekanism.common.capabilities.Capabilities.CHEMICAL.item()).setChemicalInTank(0,
                                    new mekanism.api.chemical.ChemicalStack(mekanism.common.registries.MekanismChemicals.HYDROGEN.get(), 40));
                            actor.setItemSlot(EquipmentSlot.CHEST, pack);
                        }
                        PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
                    });
                }
                case 1 -> {
                    var actor = mc.level.getPlayerByUUID(actorId);
                    if (actor == null || PigmeeClientIdentity.variant(actorId) == null
                            || !PigmeeCarrierItem.empty(mc.player.getOffhandItem())) return;
                    require(mc.gameMode.interact(mc.player, actor, CARRIER_HAND).consumesAction(), "carrier consumes native entity click");
                }
                case 2 -> {
                    var claim = PigmeeCarrierItem.claim(mc.player.getOffhandItem());
                    if (claim == null || mc.level.getPlayerByUUID(actorId) != null) return;
                    require(claim.actor().equals(actorId), "client receives original identity in carried item");
                    server(mc, owner -> {
                        require(manager(owner).active(actorId) == null, "packed actor removed before moving owner");
                        var nether = owner.server.getLevel(Level.NETHER);
                        PigmeeCarrierGameTests.buildSpace(nether, FLOOR);
                        moveNear(owner, nether);
                    });
                }
                case 3 -> {
                    if (mc.level.dimension() != Level.NETHER || mc.screen != null || !mc.level.getBlockState(FLOOR).is(Blocks.STONE)) return;
                    var hit = new BlockHitResult(Vec3.atCenterOf(FLOOR).add(0, .5, 0), Direction.UP, FLOOR, false);
                    require(mc.gameMode.useItemOn(mc.player, CARRIER_HAND, hit).consumesAction(), "native block click deploys");
                }
                case 4 -> {
                    if (mc.level.getPlayerByUUID(actorId) == null || !PigmeeCarrierItem.empty(mc.player.getOffhandItem())) return;
                    require(actorId.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem())), "original remote still bound");
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                case 5 -> {
                    if (!(mc.screen instanceof PigmeeControlScreen) || mc.level.getPlayerByUUID(actorId) == null) return;
                    if (ModList.get().isLoaded("mekanism")) mc.screen.keyPressed(GLFW.GLFW_KEY_SPACE, 0, 0);
                }
                case 6 -> {
                    if (ModList.get().isLoaded("mekanism")) mc.screen.keyReleased(GLFW.GLFW_KEY_SPACE, 0, 0);
                    server(mc, owner -> {
                        var manager = manager(owner);
                        var actor = manager.active(actorId);
                        require(actor != null && actor.level().dimension() == Level.NETHER && manager.controls().controlsActor(actorId)
                                && actor.getInventory().countItem(Items.DIAMOND) == 7, "original actor and inventory controlled in Nether");
                        require(PigmeeCarrierItem.empty(owner.getOffhandItem()) && owner.getInventory().countItem(Items.DIAMOND) == 0
                                && owner.getInventory().countItem(Items.STICK) == 19, "operator receives the original empty carrier");
                        if (ModList.get().isLoaded("mekanism")) {
                            long fuel = actor.getItemBySlot(EquipmentSlot.CHEST)
                                    .getCapability(mekanism.common.capabilities.Capabilities.CHEMICAL.item()).getChemicalInTank(0).getAmount();
                            require(fuel > 0 && fuel < 40 && actor.getY() > FLOOR.getY() + 2,
                                    "manual space input produces native thrust and consumes carried jetpack fuel");
                        }
                    });
                }
                case 7 -> { finish(null); return; }
            }
            phase++;
        } catch (Throwable problem) {
            finish(problem);
        }
    }

    private static void moveNear(ServerPlayer owner, net.minecraft.server.level.ServerLevel level) {
        owner.teleportTo(level, FLOOR.getX() + .5, FLOOR.getY() + 1, FLOOR.getZ() - 1.5, 0, 0);
    }

    private static PigmeeActorManager manager(ServerPlayer owner) { return PigmeeWorkstationRuntime.manager(owner.server); }

    private static void server(Minecraft mc, java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        var ownerId = mc.player.getUUID();
        work = server.submit(() -> action.accept(server.getPlayerList().getPlayer(ownerId)));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void finish(Throwable failure) {
        done = true;
        var mc = Minecraft.getInstance();
        String result = failure == null ? "PIGMEE_CARRIER_CLIENT_PASS: native clicks, dimension transfer, same identity, remote reacquisition and equipment"
                : "PIGMEE_CARRIER_CLIENT_FAIL phase=" + phase + ": " + failure;
        System.out.println(result);
        if (failure != null) failure.printStackTrace();
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-carrier-client-result.txt"), result); }
        catch (java.io.IOException error) { error.printStackTrace(); }
        mc.stop();
    }
}

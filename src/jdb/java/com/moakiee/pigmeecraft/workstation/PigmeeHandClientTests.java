package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess;
import com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderScope;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** Observe real native hand callbacks, including cancellation and the stack passed to rendering. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeHandClientTests {
    private record Frame(ItemStack stack, boolean canceled, int light, float pitch, float swing, float equip) {}
    private static Frame main, off, bodyMain, bodyOff;
    private static int ticks, phase;
    private static boolean done;
    private static UUID id, ownerId;
    private static ListTag ownerInventory;
    private static CompletableFuture<Void> pending;
    private static net.minecraft.client.player.LocalPlayer forgePlayer;
    private static boolean forgeShieldUsing;
    private static boolean throwInForge;
    private static float maximumSwing;
    private static int mainFrames, offFrames, caseIndex, caseStage, windowTick, caseStarted;
    private static ItemStack wantedMain, wantedOff;
    private static int effectIndex, effectStage, overlayFrames;
    private static net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent.OverlayType overlay;
    private static net.minecraft.world.entity.player.Player overlayPlayer;
    private record HandCase(String label, net.minecraft.world.item.Item main, net.minecraft.world.item.Item off,
            InteractionHand use, boolean chargedMain, boolean chargedOff, boolean showMain, boolean showOff) {}
    private static final HandCase[] CASES = {
        new HandCase("empty", null, null, null, false, false, true, true),
        new HandCase("map-both-arms", Items.FILLED_MAP, null, null, false, false, true, true),
        new HandCase("map-one-arm", Items.FILLED_MAP, Items.SHIELD, null, false, false, true, true),
        new HandCase("map-offhand-left-arm", Items.SHIELD, Items.FILLED_MAP, null, false, false, true, true),
        new HandCase("bow-idle", Items.BOW, Items.SHIELD, null, false, false, true, true),
        new HandCase("bow-main-use", Items.BOW, Items.SHIELD, InteractionHand.MAIN_HAND, false, false, true, false),
        new HandCase("bow-off-use", Items.SHIELD, Items.BOW, InteractionHand.OFF_HAND, false, false, false, true),
        new HandCase("charged-main", Items.CROSSBOW, Items.SHIELD, null, true, false, true, false),
        new HandCase("charged-off", Items.SHIELD, Items.CROSSBOW, null, false, true, true, true),
        new HandCase("eat-beside-charged-off", Items.APPLE, Items.CROSSBOW, InteractionHand.MAIN_HAND, false, true, true, false),
        new HandCase("shield-beside-charged-main", Items.CROSSBOW, Items.SHIELD, InteractionHand.OFF_HAND, true, false, true, true),
        new HandCase("spyglass", Items.SPYGLASS, Items.SHIELD, InteractionHand.MAIN_HAND, false, false, true, true),
        new HandCase("trident", Items.TRIDENT, Items.SHIELD, InteractionHand.MAIN_HAND, false, false, true, true)
    };
    @EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Extensions {
        @SubscribeEvent public static void register(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
            if (!Boolean.getBoolean("pigmeecraft.pigmeeHandClientProbe")) return;
            event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                @Override public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.player.LocalPlayer player,
                        net.minecraft.world.entity.HumanoidArm arm, ItemStack stack, float delta, float equip, float swing) {
                    if (Minecraft.getInstance().screen instanceof PigmeeControlScreen) {
                        if (throwInForge) { throwInForge = false; throw new IllegalStateException("expected Forge render failure"); }
                        forgePlayer = player;
                        if (stack.is(Items.SHIELD)) forgeShieldUsing = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND;
                    }
                    return false;
                }
            }, Items.DIAMOND_SWORD, Items.SHIELD);
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void hand(RenderHandEvent event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeHandClientProbe") || done) return;
        var frame = new Frame(event.getItemStack().copy(), event.isCanceled(), event.getPackedLight(), event.getInterpolatedPitch(), event.getSwingProgress(), event.getEquipProgress());
        if (Minecraft.getInstance().screen instanceof PigmeeControlScreen) {
            if (event.getHand() == InteractionHand.MAIN_HAND) { main = frame; mainFrames++; maximumSwing = Math.max(maximumSwing, frame.swing()); } else { off = frame; offFrames++; }
        } else if (event.getHand() == InteractionHand.MAIN_HAND) bodyMain = frame; else bodyOff = frame;
    }
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void overlay(net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeHandClientProbe") || done || !(Minecraft.getInstance().screen instanceof PigmeeControlScreen)) return;
        overlayFrames++; overlay = event.getOverlayType(); overlayPlayer = event.getPlayer();
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeHandClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        try {
            if (++ticks > 4000) throw new AssertionError("hand timeout phase=" + phase);
            if (pending != null) { if (!pending.isDone()) return; pending.join(); pending = null; }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || ticks % (phase == 6 ? 5 : 20) != 0) return;
            if (ticks % 100 == 0) System.out.println("PIGMEE_HAND_CLIENT_PROGRESS phase=" + phase + " focused=" + mc.isWindowActive() + " screen=" + mc.screen);
            switch (phase) {
                case 0 -> {
                    mc.options.pauseOnLostFocus = false; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); ownerId = mc.player.getUUID();
                    server(() -> {
                        var player = owner(); var level = player.serverLevel(); var manager = manager();
                        for (var old : manager.ids()) manager.deactivate(old);
                        for (int x = -4; x <= 12; x++) for (int z = -5; z <= 5; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState());
                            for (int y = 100; y <= 104; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                        }
                        level.setBlockAndUpdate(new BlockPos(6, 99, 0), Blocks.SEA_LANTERN.defaultBlockState());
                        player.setGameMode(GameType.SURVIVAL); player.getInventory().clearContent(); player.getInventory().selected = 0;
                        player.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get())); player.getInventory().setItem(40, new ItemStack(Items.IRON_INGOT, 13));
                        var actor = manager.create(player.getUUID(), level, new Vec3(6.5, 100, .5), 0); id = actor.getUUID();
                        actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD)); actor.getInventory().setItem(40, new ItemStack(Items.SHIELD));
                        player.teleportTo(level, 6.5, 100, -1.5, java.util.Set.of(), 0, 0); PigmeeRemoteControlItem.bind(player, player.getMainHandItem(), actor);
                        player.teleportTo(level, .5, 100, .5, java.util.Set.of(), -90, 0); ownerInventory = player.getInventory().save(new ListTag());
                    });
                }
                case 1 -> {
                    mc.player.getInventory().selected = 0; mc.gameMode.tick();
                    if (!id.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem()))) return;
                    var actor = mc.level.getPlayerByUUID(id); if (actor == null || !actor.getMainHandItem().is(Items.DIAMOND_SWORD) || !actor.getOffhandItem().is(Items.SHIELD)) return;
                    org.lwjgl.glfw.GLFW.glfwFocusWindow(mc.getWindow().getWindow());
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                case 2 -> { if (!(mc.screen instanceof PigmeeControlScreen)) return; main = null; off = null; }
                case 3 -> {
                    require(main != null && off != null, "native callbacks for both hands");
                    require(!main.canceled() && main.stack().is(Items.DIAMOND_SWORD), "proxy main hand rendered: canceled=" + main.canceled() + " stack=" + main.stack());
                    require(!off.canceled() && off.stack().is(Items.SHIELD), "proxy offhand rendered: canceled=" + off.canceled() + " stack=" + off.stack());
                    require(ownerId.equals(mc.player.getUUID()) && mc.getCameraEntity() == mc.player, "logical player and camera remain owner");
                    int actorLight = mc.getEntityRenderDispatcher().getPackedLightCoords(mc.level.getPlayerByUUID(id), 1F);
                    require(main.light() == actorLight && main.light() != mc.getEntityRenderDispatcher().getPackedLightCoords(mc.player, 1F), "hand lighting comes from actor at a different light level");
                    require(forgePlayer != null && forgePlayer != mc.player && forgePlayer.getUUID().equals(id) && forgePlayer.getGameProfile().getId().equals(id)
                            && forgePlayer.getMainHandItem().is(Items.DIAMOND_SWORD) && forgePlayer.getOffhandItem().is(Items.SHIELD), "Forge hand extension receives proxy LocalPlayer and equipment");
                    require(mc.level.players().size() == 2 && !forgePlayer.connection.getConnection().isConnected() && PigmeeHandRenderScope.current() == null,
                            "render subject never joins world, connects or escapes its scope");
                    forgePlayer.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(
                            net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS, BlockPos.ZERO, net.minecraft.core.Direction.DOWN));
                    forgePlayer.respawn(); forgePlayer.closeContainer(); forgePlayer.swing(InteractionHand.MAIN_HAND);
                    throwingNativeRender(mc);
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_R, 0, 0);
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_UP, 0, 0);
                }
                case 4 -> {
                    maximumSwing = 0;
                    server(() -> { require(manager().active(id).isUsingItem() && manager().active(id).getUsedItemHand() == InteractionHand.OFF_HAND, "proxy natively uses shield"); manager().active(id).swing(InteractionHand.MAIN_HAND); });
                }
                case 5 -> {
                    require(off != null && off.stack().is(Items.SHIELD) && !off.canceled() && forgeShieldUsing, "native and Forge shield use rendering follow proxy state");
                    require(main.pitch() < -30 && Math.abs(mc.player.getXRot()) < 1 && maximumSwing > 0, "hand pitch and native swing follow actor independently of owner");
                    mc.screen.keyReleased(org.lwjgl.glfw.GLFW.GLFW_KEY_R, 0, 0); mc.screen.keyReleased(org.lwjgl.glfw.GLFW.GLFW_KEY_UP, 0, 0);
                }
                case 6 -> { if (!matrix()) return; }
                case 7 -> {
                    if (!effects()) return; mc.screen.onClose();
                }
                case 8 -> {
                    require(mc.screen == null && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK, "exit restores previous camera");
                    require(((PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer() == null && PigmeeHandRenderScope.current() == null, "exit clears render cache and scope");
                    mc.options.setCameraType(CameraType.FIRST_PERSON); bodyMain = null; bodyOff = null;
                }
                case 9 -> {
                    require(bodyMain != null && !bodyMain.canceled() && bodyMain.stack().getItem() instanceof PigmeeRemoteControlItem
                            && bodyOff != null && !bodyOff.canceled() && bodyOff.stack().is(Items.IRON_INGOT) && bodyOff.stack().getCount() == 13, "exit restores native owner hand stacks");
                    server(() -> {
                        require(owner().getInventory().save(new ListTag()).equals(ownerInventory), "rendering preserves owner inventory");
                        var actor = manager().active(id); require(actor.getMainHandItem().is(Items.DIAMOND_SWORD) && actor.getOffhandItem().is(Items.SHIELD)
                                && !actor.isUsingItem() && manager().controls().count() == 0, "rendering preserves proxy equipment and clears use/lease"); manager().deactivate(id);
                    });
                }
                case 10 -> { finish(null); return; }
            }
            phase++;
        } catch (Throwable failure) { finish(failure); }
    }
    private static net.minecraft.server.level.ServerPlayer owner() { return Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayer(ownerId); }
    private static void throwingNativeRender(Minecraft mc) throws ReflectiveOperationException {
        var renderer = mc.gameRenderer.itemInHandRenderer;
        var field = net.minecraft.client.renderer.ItemInHandRenderer.class.getDeclaredField("mainHandItem"); field.setAccessible(true); var ownerStack = (ItemStack) field.get(renderer);
        throwInForge = true;
        try (var vertices = new com.mojang.blaze3d.vertex.ByteBufferBuilder(1024)) {
            try { renderer.renderHandsWithItems(1F, new com.mojang.blaze3d.vertex.PoseStack(), net.minecraft.client.renderer.MultiBufferSource.immediate(vertices), mc.player, 0); throw new AssertionError("Forge callback must throw"); }
            catch (IllegalStateException expected) { require(expected.getMessage().equals("expected Forge render failure"), "expected native Forge exception"); }
        } finally { throwInForge = false; }
        require(PigmeeHandRenderScope.current() == null && field.get(renderer) == ownerStack && mc.getCameraEntity() == mc.player, "throwing native Forge hook restores owner renderer cache and scope");
    }
    private static boolean matrix() throws ReflectiveOperationException {
        var mc = Minecraft.getInstance();
        if (caseIndex == CASES.length) {
            server(() -> { var actor = manager().active(id); actor.stopUsingItem(); actor.getInventory().selected = 0; actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD)); actor.getInventory().setItem(40, new ItemStack(Items.SHIELD)); });
            return true;
        }
        var test = CASES[caseIndex];
        var actor = mc.level.getPlayerByUUID(id); var view = ((PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer();
        require(mc.screen instanceof PigmeeControlScreen, "hand matrix keeps control screen: " + test.label() + " screen=" + mc.screen + " focus=" + mc.isWindowActive());
        if (caseStage == 0) {
            caseStarted = ticks;
            server(() -> {
                var body = manager().active(id); body.stopUsingItem(); body.getInventory().selected = 4;
                body.getInventory().setItem(0, new ItemStack(Items.STONE, 3)); body.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
                body.setMainArm(caseIndex % 2 == 0 ? net.minecraft.world.entity.HumanoidArm.RIGHT : net.minecraft.world.entity.HumanoidArm.LEFT);
                wantedMain = stack(test.main(), test.chargedMain()); wantedOff = stack(test.off(), test.chargedOff());
                body.getInventory().setItem(4, wantedMain.copy()); body.getInventory().setItem(40, wantedOff.copy());
                if (test.main() == Items.APPLE) body.getFoodData().setFoodLevel(10);
            }); caseStage = 1; return false;
        }
        require(ticks - caseStarted < 300, "hand case timeout " + test.label() + " stage=" + caseStage + " view=" + (view == null ? "null" : view.getMainHandItem() + "/" + view.getOffhandItem()) + " actor=" + actor.getMainHandItem() + "/" + actor.getOffhandItem());
        if (view == null || !ItemStack.matches(view.getMainHandItem(), wantedMain) || !ItemStack.matches(view.getOffhandItem(), wantedOff)) return false;
        if (caseStage == 1) {
            var wantedArm = caseIndex % 2 == 0 ? net.minecraft.world.entity.HumanoidArm.RIGHT : net.minecraft.world.entity.HumanoidArm.LEFT;
            if (actor.getMainArm() != wantedArm) return false;
            require(view.getMainArm() == wantedArm, "native rendering follows actor main arm");
            require(view.getInventory().selected == 4 && view.getInventory().getItem(0).is(Items.STONE), "native rendering keeps full actor hotbar selection");
            require(view.getInventory().getItem(9).is(Items.ARROW) && view.getInventory().getItem(9).getCount() == 64, "native rendering includes ammunition outside hotbar");
            if (test.main() == Items.BOW) require(view.getProjectile(view.getMainHandItem()).is(Items.ARROW), "native bow finds actor inventory ammunition");
            if (test.use() != null) mc.screen.keyPressed(test.use() == InteractionHand.MAIN_HAND ? org.lwjgl.glfw.GLFW.GLFW_KEY_E : org.lwjgl.glfw.GLFW.GLFW_KEY_R, 0, 0);
            caseStage = 2; return false;
        }
        if (caseStage == 2) {
            if (actor.isUsingItem() != (test.use() != null)) return false;
            if (test.use() != null && (actor.getUsedItemHand() != test.use()
                    || !actor.getUseItem().is((test.use() == InteractionHand.MAIN_HAND ? wantedMain : wantedOff).getItem()))) return false;
            main = null; off = null; mainFrames = 0; offFrames = 0; windowTick = ticks; caseStage = 3; return false;
        }
        if (ticks - windowTick < 5) return false;
        require((mainFrames > 0) == test.showMain() && (offFrames > 0) == test.showOff(), "native hand selection: " + test.label() + " main=" + mainFrames + " off=" + offFrames);
        if (test.showMain()) require(main != null && !main.canceled() && ItemStack.matches(main.stack(), wantedMain), "main stack: " + test.label());
        if (test.showOff()) require(off != null && !off.canceled() && ItemStack.matches(off.stack(), wantedOff), "off stack: " + test.label());
        if (test.main() == Items.FILLED_MAP || test.off() == Items.FILLED_MAP) {
            var map = net.minecraft.world.item.MapItem.getSavedData(test.main() == Items.FILLED_MAP ? wantedMain : wantedOff, mc.level);
            require(map != null && map.colors[0] == 46, "native map colors arrive at controller: " + test.label());
        }
        if (test.main() == Items.SPYGLASS) {
            require(view.isScoping(), "render player uses actor spyglass state");
            var fov = net.minecraft.client.renderer.GameRenderer.class.getDeclaredMethod("getFov", net.minecraft.client.Camera.class, float.class, boolean.class); fov.setAccessible(true);
            require((double) fov.invoke(mc.gameRenderer, mc.gameRenderer.getMainCamera(), 1F, true) < 15, "spyglass zoom follows proxy");
        }
        if (test.use() != null) mc.screen.keyReleased(test.use() == InteractionHand.MAIN_HAND ? org.lwjgl.glfw.GLFW.GLFW_KEY_E : org.lwjgl.glfw.GLFW.GLFW_KEY_R, 0, 0);
        System.out.println("PIGMEE_HAND_CASE_PASS " + test.label()); caseIndex++; caseStage = 0; return false;
    }
    private static boolean effects() {
        var mc = Minecraft.getInstance();
        if (effectIndex == 5) {
            server(() -> { manager().active(id).setNoGravity(false); owner().clearFire(); owner().setHealth(20); }); return true;
        }
        if (effectStage == 0) {
            windowTick = ticks;
            server(() -> {
                var actor = manager().active(id); var level = actor.serverLevel(); actor.clearFire(); owner().clearFire(); actor.setNoGravity(true);
                actor.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE).setBaseValue(effectIndex == 0 ? .75 : 1);
                actor.setPos(6.5, 100, .5); actor.setDeltaMovement(Vec3.ZERO); actor.setHealth(20);
                for (int x = 5; x <= 7; x++) for (int y = 100; y <= 105; y++) for (int z = -1; z <= 1; z++)
                    level.setBlockAndUpdate(new BlockPos(x, y, z), effectIndex == 2 ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState());
                if (effectIndex == 1) actor.setRemainingFireTicks(200);
                if (effectIndex == 3) for (int y = 100; y <= 103; y++) level.setBlockAndUpdate(new BlockPos(6, y, 0), Blocks.STONE.defaultBlockState());
                if (effectIndex == 4) owner().setRemainingFireTicks(200);
            }); effectStage = 1; return false;
        }
        var actor = mc.level.getPlayerByUUID(id); var view = ((PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer();
        require(ticks - windowTick < 300, "effect scene timeout index=" + effectIndex + " actor=" + actor.position() + " eye=" + actor.getEyeY() + " pose=" + actor.getPose() + " block=" + mc.level.getBlockState(BlockPos.containing(actor.getX(), actor.getEyeY(), actor.getZ())));
        if (effectStage == 1) {
            if (actor.isOnFire() != (effectIndex == 1) || actor.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) != (effectIndex == 2)) return false;
            if (actor.getScale() != (effectIndex == 0 ? .75F : 1F)) return false;
            if (effectIndex == 3 && !mc.level.getBlockState(BlockPos.containing(actor.getX(), actor.getEyeY(), actor.getZ())).is(Blocks.STONE)) return false;
            require(view.isOnFire() == actor.isOnFire() && view.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) == actor.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)
                    && view.getEyeInFluidType() == actor.getEyeInFluidType(), "render snapshot copies native fire and eye fluid");
            require(view.getScale() == actor.getScale() && Math.abs(view.getEyeHeight() - actor.getEyeHeight()) < .001 && view.getBbHeight() == actor.getBbHeight(), "render snapshot follows actor scale, eye height and dimensions");
            overlayFrames = 0; overlay = null; overlayPlayer = null; effectStage = 2; return false;
        }
        if (effectIndex >= 1 && effectIndex <= 3) {
            var expected = effectIndex == 1 ? net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent.OverlayType.FIRE
                    : effectIndex == 2 ? net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent.OverlayType.WATER
                    : net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent.OverlayType.BLOCK;
            require(overlayFrames > 0 && overlay == expected && overlayPlayer == view && overlayPlayer.getUUID().equals(id), "native overlay routes to actor: " + expected + " frames=" + overlayFrames + " actual=" + overlay + " eye=" + view.getEyeY() + "/" + actor.getEyeY() + " noPhysics=" + view.noPhysics);
        } else require(overlayFrames == 0, "clear actor view ignores owner fire");
        try { PigmeeHandRenderScope.run(view, () -> { throw new IllegalStateException("expected render callback failure"); }); }
        catch (IllegalStateException expected) { require(expected.getMessage().equals("expected render callback failure"), "expected callback failure"); }
        require(PigmeeHandRenderScope.current() == null && mc.getCameraEntity() == mc.player, "throwing extension restores render scope and logical camera");
        System.out.println("PIGMEE_HAND_EFFECT_PASS " + effectIndex); effectIndex++; effectStage = 0; return false;
    }
    private static ItemStack stack(net.minecraft.world.item.Item item, boolean charged) {
        if (item == null) return ItemStack.EMPTY;
        var stack = new ItemStack(item, item == Items.APPLE ? 64 : 1);
        if (item == Items.FILLED_MAP) {
            stack = net.minecraft.world.item.MapItem.create(owner().serverLevel(), 6, 0, (byte) 0, true, false);
            var data = net.minecraft.world.item.MapItem.getSavedData(stack, owner().serverLevel()); java.util.Arrays.fill(data.colors, (byte) 46);
            owner().serverLevel().setMapData(stack.get(net.minecraft.core.component.DataComponents.MAP_ID), data.locked());
        }
        if (charged) stack.set(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES, net.minecraft.world.item.component.ChargedProjectiles.of(new ItemStack(Items.ARROW)));
        return stack;
    }
    private static PigmeeActorManager manager() { return PigmeeWorkstationRuntime.manager(owner().server); }
    private static void server(Runnable work) { pending = new CompletableFuture<>(); var result = pending; Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { work.run(); result.complete(null); } catch (Throwable failure) { result.completeExceptionally(failure); } }); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void finish(Throwable failure) {
        done = true; var mc = Minecraft.getInstance(); String result = failure == null ? "PIGMEE_HAND_CLIENT_PASS: native main/offhand rendering, proxy shield use, independent inventories, native owner hands and camera restored" : "PIGMEE_HAND_CLIENT_FAIL phase=" + phase + ": " + failure;
        System.out.println(result); if (failure != null) failure.printStackTrace();
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-hand-client-result.txt"), result); } catch (Exception ignored) { }
        mc.stop();
    }
}

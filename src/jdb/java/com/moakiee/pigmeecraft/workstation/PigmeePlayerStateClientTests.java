package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess;
import com.moakiee.pigmeecraft.client.workstation.PigmeeOverviewScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Different server abilities, food and XP must remain distinct from the controller. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeePlayerStateClientTests {
    private static int ticks, phase, since;
    private static UUID actorId, ownerId, targetId, otherId;
    private static boolean done;
    private static CompletableFuture<Void> pending;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeePlayerStateProbe") || done) return;
        var mc = Minecraft.getInstance();
        try {
            if (++ticks > 2000) throw new AssertionError("player state timeout phase=" + phase);
            if (pending != null) { if (!pending.isDone()) return; pending.join(); pending = null; }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || ticks % 10 != 0) return;
            switch (phase) {
                case 0 -> {
                    mc.options.pauseOnLostFocus = false; ownerId = mc.player.getUUID();
                    server(() -> {
                        var owner = owner(); var level = owner.serverLevel(); var manager = manager();
                        for (var old : manager.ids()) manager.deactivate(old);
                        for (int x = -2; x <= 12; x++) for (int z = -3; z <= 9; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState());
                            for (int y = 100; y <= 104; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                        }
                        level.setBlockAndUpdate(new BlockPos(0, 101, 3), Blocks.EMERALD_BLOCK.defaultBlockState());
                        level.setBlockAndUpdate(new BlockPos(6, 101, 4), Blocks.DIAMOND_BLOCK.defaultBlockState());
                        owner.setGameMode(GameType.SURVIVAL); owner.getInventory().clearContent(); owner.getInventory().selected = 0;
                        owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
                        owner.getFoodData().setFoodLevel(15); owner.getFoodData().setSaturation(4.25F); owner.experienceLevel = 3; owner.totalExperience = 10; owner.experienceProgress = .25F;
                        var body = manager.activate(manager.prepare(ownerId, level, new Vec3(6.5, 100, .5), 0, PigmeeVariant.CREATIVE).id); actorId = body.getUUID();
                        body.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD)); body.setNoGravity(true);
                        body.setCustomName(net.minecraft.network.chat.Component.literal("HUD Engineer")); body.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                        body.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD)); body.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 12000));
                        var abilities = body.getAbilities(); abilities.flying = true; abilities.mayfly = true; abilities.instabuild = false; abilities.invulnerable = false; abilities.mayBuild = false;
                        abilities.setFlyingSpeed(.08F); abilities.setWalkingSpeed(.11F); body.onUpdateAbilities();
                        body.getFoodData().setFoodLevel(7); body.getFoodData().setSaturation(2.75F); body.getFoodData().setExhaustion(3.25F);
                        body.experienceLevel = 13; body.totalExperience = 250; body.experienceProgress = .5F;
                        body.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION).setBaseValue(10); body.setAbsorptionAmount(6);
                        owner.teleportTo(level, 6.5, 100, -1.5, java.util.Set.of(), 0, 0); PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), body);
                        owner.teleportTo(level, .5, 100, .5, java.util.Set.of(), 0, 0);
                    });
                }
                case 1 -> {
                    mc.player.getInventory().selected = 0; mc.gameMode.tick();
                    if (!actorId.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem()))) return;
                    org.lwjgl.glfw.GLFW.glfwFocusWindow(mc.getWindow().getWindow()); mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                case 2 -> {
                    if (!(mc.screen instanceof PigmeeControlScreen) || mc.gameRenderer.getMainCamera().getEntity() != mc.level.getPlayerByUUID(actorId)) return;
                    since = ticks;
                }
                case 3 -> {
                    if (ticks - since < 40) return;
                    var view = ((PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer(); require(view != null, "prepared render subject"); var abilities = view.getAbilities();
                    require(abilities.flying && abilities.mayfly && !abilities.instabuild && !abilities.invulnerable && !abilities.mayBuild
                            && abilities.getFlyingSpeed() == .08F && abilities.getWalkingSpeed() == .11F, "render subject receives exact server abilities, flying=" + abilities.flying + " instabuild=" + abilities.instabuild);
                    require(view.getFoodData().getFoodLevel() == 7 && view.getFoodData().getSaturationLevel() == 2.75F && view.getFoodData().getExhaustionLevel() == 3.25F, "actor food, saturation and exhaustion reach render subject");
                    require(view.experienceLevel == 13 && view.totalExperience == 250 && view.experienceProgress == .5F && view.getAbsorptionAmount() == 6 && view.isNoGravity(), "actor XP, absorption and gravity reach render subject");
                    require(!mc.player.getAbilities().flying && !mc.player.getAbilities().instabuild && mc.player.experienceLevel == 3 && mc.getCameraEntity() == mc.player,
                            "authority snapshot preserves controller state: flying=" + mc.player.getAbilities().flying + " instabuild=" + mc.player.getAbilities().instabuild + " XP=" + mc.player.experienceLevel);
                    System.out.println("PIGMEE_PLAYER_STATE_VALUES_PASS");
                    var identity = PigmeeControlScreen.class.getDeclaredMethod("identity"); identity.setAccessible(true);
                    require(((net.minecraft.network.chat.Component) identity.invoke(mc.screen)).getString().contains("HUD Engineer"), "HUD shows the actual actor name");
                    var snapshot = PigmeeControlScreen.renderState(); var renderedActor = mc.level.getPlayerByUUID(actorId);
                    require(snapshot.inventory().get(39).is(Items.DIAMOND_HELMET) && snapshot.inventory().get(40).is(Items.SHIELD) && renderedActor.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION), "equipment and native effects come from the actor");
                    net.minecraft.client.Screenshot.grab(mc.gameDirectory, "pigmee-hud.png", mc.getMainRenderTarget(), message -> {});
                    System.out.println("PIGMEE_HUD_IDENTITY_EQUIPMENT_EFFECTS_PASS");
                    mc.gameRenderer.pick(1);
                    require(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getBlockPos().equals(new BlockPos(6, 101, 4)), "native crosshair selects actor's block target");
                    var fov = net.minecraft.client.renderer.GameRenderer.class.getDeclaredField("fov"); fov.setAccessible(true);
                    require(Math.abs(fov.getFloat(mc.gameRenderer) - view.getFieldOfViewModifier()) < .01 && Math.abs(view.getFieldOfViewModifier() - 1) > .01, "native FOV uses actor's authoritative flying abilities");
                    mc.screen.onClose();
                    require(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getBlockPos().equals(new BlockPos(0, 101, 3)), "exit immediately restores owner's native target");
                    server(() -> {
                        var body = manager().active(actorId); var a = body.getAbilities(); a.flying = false; a.mayfly = false; a.invulnerable = true; a.instabuild = false; a.mayBuild = true; a.setFlyingSpeed(0); a.setWalkingSpeed(0); body.onUpdateAbilities();
                        body.getFoodData().setFoodLevel(9); body.getFoodData().setSaturation(1.5F); body.getFoodData().setExhaustion(.75F); body.experienceLevel = 21; body.totalExperience = 700; body.experienceProgress = .25F; body.setAbsorptionAmount(4);
                    }); since = ticks;
                }
                case 4 -> { if (ticks - since < 20) return; mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); since = ticks; }
                case 5 -> {
                    if (!(mc.screen instanceof PigmeeControlScreen) || ticks - since < 40) return;
                    var view = view(); var a = view.getAbilities();
                    require(!a.flying && !a.mayfly && !a.instabuild && a.invulnerable && a.mayBuild && a.getFlyingSpeed() == 0 && a.getWalkingSpeed() == 0, "reacquire receives changed flags and zero native speeds");
                    require(view.getFoodData().getFoodLevel() == 9 && view.getFoodData().getSaturationLevel() == 1.5F && view.getFoodData().getExhaustionLevel() == .75F
                            && view.experienceLevel == 21 && view.totalExperience == 700 && view.experienceProgress == .25F && view.getAbsorptionAmount() == 4, "dynamic resource changes reach snapshot");
                    require(Float.isFinite(view.getFieldOfViewModifier()) && view.getFieldOfViewModifier() == 1, "native zero walking speed FOV fallback remains finite");
                    a.flying = true; view.getFoodData().setFoodLevel(1); view.experienceLevel = 99; mc.gameRenderer.pick(1);
                    require(!view.getAbilities().flying && view.getFoodData().getFoodLevel() == 9 && view.experienceLevel == 21, "next native render query restores immutable server resource values");
                    server(() -> manager().active(actorId).getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_INTERACTION_RANGE).setBaseValue(1.5)); since = ticks;
                }
                case 6 -> {
                    if (ticks - since < 40) return; require(view().blockInteractionRange() == 2, "reduced actor block range tracked: " + view().blockInteractionRange()); mc.gameRenderer.pick(1);
                    require(mc.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.MISS, "actor block target beyond own range is missed despite owner range");
                    server(() -> { var body = manager().active(actorId); body.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_INTERACTION_RANGE).setBaseValue(5.5); body.serverLevel().setBlockAndUpdate(new BlockPos(6, 101, 4), Blocks.AIR.defaultBlockState()); body.serverLevel().setBlockAndUpdate(new BlockPos(6, 101, 6), Blocks.DIAMOND_BLOCK.defaultBlockState()); }); since = ticks;
                }
                case 7 -> {
                    if (ticks - since < 40) return; require(view().blockInteractionRange() == 6 && mc.player.blockInteractionRange() < 6, "extended actor range independent of owner"); mc.gameRenderer.pick(1);
                    require(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getBlockPos().equals(new BlockPos(6, 101, 6)), "actor selects block beyond owner range");
                    server(() -> { var body = manager().active(actorId); var target = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(body.serverLevel()); target.setPos(6.5, 100, 3.5); target.setNoGravity(true); targetId = target.getUUID(); body.serverLevel().addFreshEntity(target); body.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE).setBaseValue(0); }); since = ticks;
                }
                case 8 -> {
                    if (ticks - since < 40) return; require(view().entityInteractionRange() == 2, "reduced actor entity range tracked"); mc.gameRenderer.pick(1);
                    require(mc.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.MISS && mc.crosshairPickEntity == null, "closer entity outside actor entity range is not selected");
                    server(() -> manager().active(actorId).getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE).setBaseValue(2)); since = ticks;
                }
                case 9 -> {
                    if (ticks - since < 40) return; mc.gameRenderer.pick(1);
                    require(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity().getUUID().equals(targetId) && mc.crosshairPickEntity == hit.getEntity(), "native entity selection excludes viewed actor itself and selects target");
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_I, 0, 0); mc.screen.keyReleased(org.lwjgl.glfw.GLFW.GLFW_KEY_I, 0, 0);
                }
                case 10 -> {
                    var menu = PigmeeControlScreen.class.getDeclaredField("menu"); menu.setAccessible(true); if (menu.get(mc.screen) == null) return;
                    mc.gameRenderer.pick(1); require(mc.crosshairPickEntity != null && mc.crosshairPickEntity.getUUID().equals(targetId), "native menu retains actor view target"); mc.setWindowActive(false);
                }
                case 11 -> {
                    mc.setWindowActive(true); require(mc.screen == null && view() == null && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getBlockPos().equals(new BlockPos(0, 101, 3)), "focus exit clears snapshot and immediately restores owner target");
                    server(() -> {
                        var owner = owner(); var level = owner.serverLevel(); var other = manager().create(ownerId, level, new Vec3(9.5, 100, .5), 0); otherId = other.getUUID(); other.setNoGravity(true);
                        other.getFoodData().setFoodLevel(14); other.getFoodData().setSaturation(1.25F); other.getFoodData().setExhaustion(.25F); other.experienceLevel = 2; other.totalExperience = 20; other.experienceProgress = .125F;
                        level.setBlockAndUpdate(new BlockPos(9, 101, 3), Blocks.GOLD_BLOCK.defaultBlockState()); owner.teleportTo(level, 9.5, 100, -1.5, java.util.Set.of(), 0, 0); PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), other); owner.teleportTo(level, .5, 100, .5, java.util.Set.of(), 0, 0);
                    });
                }
                case 12 -> {
                    if (!otherId.equals(PigmeeRemoteControlItem.bound(mc.player.getMainHandItem()))) return;
                    org.lwjgl.glfw.GLFW.glfwFocusWindow(mc.getWindow().getWindow()); mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); since = ticks;
                }
                case 13 -> {
                    if (!(mc.screen instanceof PigmeeControlScreen) || ticks - since < 40) return; var view = view();
                    require(view.getUUID().equals(otherId) && !view.getAbilities().flying && !view.getAbilities().invulnerable && view.getAbilities().mayBuild
                            && view.getFoodData().getFoodLevel() == 14 && view.getFoodData().getSaturationLevel() == 1.25F && view.getFoodData().getExhaustionLevel() == .25F
                            && view.experienceLevel == 2 && view.totalExperience == 20 && view.experienceProgress == .125F && view.getAbsorptionAmount() == 0, "switching bodies uses independent profile and resource state");
                    mc.gameRenderer.pick(1); require(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getBlockPos().equals(new BlockPos(9, 101, 3)), "switching bodies updates target origin");
                    require(!mc.player.getAbilities().flying && !mc.player.getAbilities().instabuild && mc.player.experienceLevel == 3 && mc.getCameraEntity() == mc.player, "all transitions preserve controller resource identity");
                    mc.screen.onClose();
                    server(() -> {
                        var owner = owner();
                        owner.getInventory().setItem(1, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
                        owner.containerMenu.broadcastChanges();
                    }); since = ticks;
                }
                case 14 -> {
                    if (ticks - since < 15 || !(mc.player.getInventory().getItem(1).getItem() instanceof PigmeeRemoteControlItem)) return;
                    mc.player.getInventory().selected = 1; mc.gameMode.tick();
                    org.lwjgl.glfw.GLFW.glfwFocusWindow(mc.getWindow().getWindow());
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    since = ticks;
                }
                case 15 -> {
                    if (!(mc.screen instanceof com.moakiee.pigmeecraft.client.workstation.PigmeeOverviewScreen) || ticks - since < 20) return;
                    net.minecraft.client.Screenshot.grab(mc.gameDirectory, "pigmee-overview.png", mc.getMainRenderTarget(), message -> {});
                    verifyOverviewSelection(mc);
                    mc.screen.onClose();
                    server(() -> { var target = owner().serverLevel().getEntity(targetId); if (target != null) target.discard(); manager().deactivate(actorId); manager().deactivate(otherId); });
                }
                case 16 -> { finish(null); return; }
            }
            phase++;
        } catch (Throwable failure) { finish(failure); }
    }
    private static void verifyOverviewSelection(Minecraft mc) {
        var entries = new java.util.ArrayList<PigmeeOverviewPacket.Entry>();
        for (int i = 0; i < 7; i++) {
            entries.add(new PigmeeOverviewPacket.Entry(UUID.randomUUID(), 0, i == 6 ? "DEAD" : "ACTIVE",
                    "Pigmee " + i, "minecraft:overworld", 0, 100, 0, 20, 20, 0, i == 6, ""));
        }
        var dead = entries.getLast().actorId();
        mc.setScreen(new PigmeeOverviewScreen(new PigmeeOverviewPacket(
                entries, 8, 6, true, true, dead, true, Component.empty())));
        var buttons = mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();
        var recover = buttons.stream().filter(b -> b.getMessage().getString().equals(
                Component.translatable("gui.pigmeecraft.workstation_overview.recover").getString())).findFirst().orElseThrow();
        var prev = buttons.stream().filter(b -> b.getMessage().getString().equals("<")).findFirst().orElseThrow();
        require(prev.active && recover.active, "bound Pigmee selected on second page");
        prev.onPress();
        require(!prev.active && !recover.active, "paging selects a visible Pigmee");
        mc.screen.mouseScrolled(0, 0, 0, -1);
        require(prev.active && recover.active, "scrolling selects the next page");
        PigmeeOverviewScreen.receive(new PigmeeOverviewPacket(entries, 8, 6, true, true, null, false, Component.empty()));
        require(!recover.active, "claiming requires a bound remote");
    }

    private static net.minecraft.server.level.ServerPlayer owner() { return Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayer(ownerId); }
    private static com.moakiee.pigmeecraft.client.workstation.PigmeeRenderPlayer view() { return ((PigmeeHandRenderAccess) Minecraft.getInstance().gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer(); }
    private static PigmeeActorManager manager() { return PigmeeWorkstationRuntime.manager(owner().server); }
    private static void server(Runnable work) { pending = new CompletableFuture<>(); var result = pending; Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { work.run(); result.complete(null); } catch (Throwable failure) { result.completeExceptionally(failure); } }); }
    private static void require(boolean condition, String reason) { if (!condition) throw new AssertionError(reason); }
    private static void finish(Throwable failure) {
        done = true; var mc = Minecraft.getInstance(); String result = failure == null ? "PIGMEE_PLAYER_STATE_PASS: authoritative abilities, food, XP and actor targeting" : "PIGMEE_PLAYER_STATE_FAIL phase=" + phase + ": " + failure;
        System.out.println(result); if (failure != null) failure.printStackTrace();
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-player-state-result.txt"), result); } catch (Exception ignored) { }
        mc.stop();
    }
}

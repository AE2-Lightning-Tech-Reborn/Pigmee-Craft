package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Effects added after native tracking has begun must reach the rendered body. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeVisualStateClientTests {
    private static int ticks, phase, since;
    private static UUID actorId, ownerId, otherId;
    private static boolean done;
    private static CompletableFuture<Void> pending;
    private static int baselineLight;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeVisualStateProbe") || done) return;
        var mc = Minecraft.getInstance();
        try {
            if (++ticks > 2000) throw new AssertionError("visual state timeout phase=" + phase);
            if (pending != null) { if (!pending.isDone()) return; pending.join(); pending = null; }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || ticks % 10 != 0) return;
            switch (phase) {
                case 0 -> {
                    mc.options.pauseOnLostFocus = false; ownerId = mc.player.getUUID();
                    server(() -> {
                        var owner = owner(); var level = owner.serverLevel(); var manager = manager();
                        for (var old : manager.ids()) manager.deactivate(old);
                        for (int x = -2; x <= 10; x++) for (int z = -3; z <= 3; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState());
                            for (int y = 100; y <= 104; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                        }
                        owner.setGameMode(GameType.SURVIVAL); owner.getInventory().clearContent(); owner.getInventory().selected = 0;
                        owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
                        var body = manager.create(ownerId, level, new Vec3(6.5, 100, .5), 0); actorId = body.getUUID(); body.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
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
                    if (!(mc.screen instanceof PigmeeControlScreen) || mc.level.getPlayerByUUID(actorId) == null || mc.gameRenderer.getMainCamera().getEntity() != mc.level.getPlayerByUUID(actorId)) return;
                    baselineLight = light();
                    server(() -> { var body = manager().active(actorId); body.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1200)); require(body.hasEffect(MobEffects.NIGHT_VISION), "server body receives native night vision"); }); since = ticks;
                }
                case 3 -> {
                    if (ticks - since < 40) return;
                    require(mc.level.getPlayerByUUID(actorId).hasEffect(MobEffects.NIGHT_VISION), "night vision added after tracking reaches client actor");
                    var view = ((com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer();
                    require(view != null && view.hasEffect(MobEffects.NIGHT_VISION), "native render snapshot exposes actor night vision");
                    require(light() > 700 && light() > baselineLight + 300, "actual native lightmap follows actor night vision");
                    require(!mc.player.hasEffect(MobEffects.NIGHT_VISION) && mc.getCameraEntity() == mc.player, "proxy effect preserves owner effect state and logical camera");
                    var copy = view.getEffect(MobEffects.NIGHT_VISION); copy.update(new MobEffectInstance(MobEffects.NIGHT_VISION, 99999, 7));
                    require(mc.level.getPlayerByUUID(actorId).getEffect(MobEffects.NIGHT_VISION).getAmplifier() == 0, "render effect mutations preserve client actor effect");
                    server(() -> {
                        var body = manager().active(actorId); body.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1600, 1));
                        var info = body.clientInformation(); body.updateOptions(new net.minecraft.server.level.ClientInformation(info.language(), info.viewDistance(), info.chatVisibility(), info.chatColors(), 127, info.mainHand(), info.textFilteringEnabled(), info.allowsListing()));
                        var other = manager().create(ownerId, body.serverLevel(), new Vec3(8.5, 100, .5), 0); otherId = other.getUUID();
                    }); since = ticks;
                }
                case 4 -> {
                    if (ticks - since < 40) return;
                    var body = mc.level.getPlayerByUUID(actorId); var other = mc.level.getPlayerByUUID(otherId); var view = view();
                    require(body.getEffect(MobEffects.NIGHT_VISION).getAmplifier() == 1 && view.getEffect(MobEffects.NIGHT_VISION).getAmplifier() == 1, "native effect amplifier update reaches body and snapshot");
                    require(other != null && !other.hasEffect(MobEffects.NIGHT_VISION), "effect broadcasting to native trackers does not recurse through or alter another body");
                    for (var part : net.minecraft.world.entity.player.PlayerModelPart.values()) require(body.isModelPartShown(part) && view.isModelPartShown(part), "updated actor skin layer reaches snapshot: " + part);
                    server(() -> { manager().active(actorId).addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 400)); manager().active(otherId).addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60)); }); since = ticks;
                }
                case 5 -> {
                    if (ticks - since < 40) return;
                    require(mc.level.getPlayerByUUID(actorId).hasEffect(MobEffects.BLINDNESS) && !mc.player.hasEffect(MobEffects.BLINDNESS), "native blindness remains on actor");
                    net.minecraft.client.renderer.FogRenderer.setupFog(mc.gameRenderer.getMainCamera(), net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN, 64, false, 1);
                    require(Math.abs(com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd() - 5) < .01, "actual native blindness fog follows actor camera");
                    require(mc.level.getPlayerByUUID(otherId).hasEffect(MobEffects.DAMAGE_BOOST), "short effect reaches independently tracked body");
                    server(() -> { var body = manager().active(actorId); body.removeEffect(MobEffects.BLINDNESS); body.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 400)); }); since = ticks;
                }
                case 6 -> {
                    if (ticks - since < 40) return;
                    var body = mc.level.getPlayerByUUID(actorId);
                    require(body.hasEffect(MobEffects.DARKNESS) && !body.hasEffect(MobEffects.BLINDNESS) && !mc.player.hasEffect(MobEffects.DARKNESS), "native effect removal and darkness addition reach correct body");
                    var gamma = net.minecraft.client.renderer.LightTexture.class.getDeclaredMethod("getDarknessGamma", float.class); gamma.setAccessible(true);
                    float actual = (float) gamma.invoke(mc.gameRenderer.lightTexture(), 1F), expected = body.getEffect(MobEffects.DARKNESS).getBlendFactor(body, 1F);
                    require(actual > .75 && Math.abs(actual - expected) < .001, "native darkness uses actor fade state");
                    require(!mc.level.getPlayerByUUID(otherId).hasEffect(MobEffects.DAMAGE_BOOST), "natural expiration sends native effect removal");
                    server(() -> { manager().active(actorId).removeAllEffects(); owner().addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1200)); }); since = ticks;
                }
                case 7 -> {
                    if (ticks - since < 40) return;
                    require(mc.level.getPlayerByUUID(actorId).getActiveEffects().isEmpty() && view().getActiveEffects().isEmpty() && mc.player.hasEffect(MobEffects.NIGHT_VISION), "removing all actor effects preserves independent owner night vision");
                    require(light() < baselineLight + 100, "owner night vision does not brighten actor lightmap");
                    mc.screen.onClose(); since = ticks;
                }
                case 8 -> {
                    if (ticks - since < 20) return;
                    require(light() > 700 && ((com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess) mc.gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer() == null && mc.getCameraEntity() == mc.player, "exit restores native owner night vision and clears snapshot");
                    server(() -> { owner().removeAllEffects(); manager().deactivate(actorId); manager().deactivate(otherId); });
                }
                case 9 -> { finish(null); return; }
            }
            phase++;
        } catch (Throwable failure) { finish(failure); }
    }
    private static net.minecraft.server.level.ServerPlayer owner() { return Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayer(ownerId); }
    private static com.moakiee.pigmeecraft.client.workstation.PigmeeRenderPlayer view() { return ((com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess) Minecraft.getInstance().gameRenderer.itemInHandRenderer).pigmeecraft$renderPlayer(); }
    private static int light() throws ReflectiveOperationException {
        var field = net.minecraft.client.renderer.LightTexture.class.getDeclaredField("lightPixels"); field.setAccessible(true);
        var pixels = (com.mojang.blaze3d.platform.NativeImage) field.get(Minecraft.getInstance().gameRenderer.lightTexture()); int pixel = pixels.getPixelRGBA(0, 0);
        return (pixel & 255) + ((pixel >>> 8) & 255) + ((pixel >>> 16) & 255);
    }
    private static PigmeeActorManager manager() { return PigmeeWorkstationRuntime.manager(owner().server); }
    private static void server(Runnable work) { pending = new CompletableFuture<>(); var result = pending; Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { work.run(); result.complete(null); } catch (Throwable failure) { result.completeExceptionally(failure); } }); }
    private static void require(boolean condition, String reason) { if (!condition) throw new AssertionError(reason); }
    private static void finish(Throwable failure) {
        done = true; var mc = Minecraft.getInstance(); String result = failure == null ? "PIGMEE_VISUAL_STATE_PASS: native proxy effects and isolated owner state" : "PIGMEE_VISUAL_STATE_FAIL phase=" + phase + ": " + failure;
        System.out.println(result); if (failure != null) failure.printStackTrace();
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-visual-state-result.txt"), result); } catch (Exception ignored) { }
        mc.stop();
    }
}

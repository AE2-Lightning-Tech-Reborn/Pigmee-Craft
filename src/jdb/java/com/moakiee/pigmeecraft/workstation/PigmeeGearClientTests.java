package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.client.workstation.PigmeeClientIdentity;
import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Inspect real third-person frames, cosmetic selection and the first-person transition. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeGearClientTests {
    private static int ticks, phase, since;
    private static boolean done;
    private static final ArrayList<UUID> actors = new ArrayList<>();
    private static CompletableFuture<Void> pending;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeGearClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        try {
            if (++ticks > 1800) throw new AssertionError("gear timeout phase=" + phase);
            if (pending != null) { if (!pending.isDone()) return; pending.join(); pending = null; }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || ticks % 10 != 0) return;
            switch (phase) {
                case 0 -> {
                    mc.options.pauseOnLostFocus = false;
                    server(() -> {
                        var owner = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); var manager = PigmeeWorkstationRuntime.manager(owner.server); var level = owner.serverLevel();
                        for (var old : manager.ids()) manager.deactivate(old);
                        for (int x = -8; x <= 8; x++) for (int z = -4; z <= 10; z++) { level.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState()); for (int y = 100; y <= 105; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState()); }
                        owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); owner.teleportTo(level, .5, 100, -1.5, java.util.Set.of(), 0, 0); owner.getInventory().clearContent(); owner.getInventory().selected = 0; owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
                        for (var variant : PigmeeVariant.values()) {
                            var actor = manager.activate(manager.prepare(owner.getUUID(), level, new Vec3((variant.ordinal() - 1) * 2 + .5, 100, 4.5), 180, variant).id); actor.setNoGravity(true); actor.setYBodyRot(180); actor.setYHeadRot(180); actors.add(actor.getUUID());
                            actor.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET)); actor.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                            actor.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS)); actor.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
                            actor.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD)); actor.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                            actor.getMainHandItem().set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                            actor.getItemBySlot(EquipmentSlot.HEAD).set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                            var trimMaterials = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.TRIM_MATERIAL); var trimPatterns = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.TRIM_PATTERN);
                            actor.getItemBySlot(EquipmentSlot.HEAD).set(net.minecraft.core.component.DataComponents.TRIM, new net.minecraft.world.item.armortrim.ArmorTrim(trimMaterials.getOrThrow(net.minecraft.world.item.armortrim.TrimMaterials.REDSTONE), trimPatterns.getOrThrow(net.minecraft.world.item.armortrim.TrimPatterns.SENTRY)));
                            if (variant == PigmeeVariant.CREATIVE && net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
                                for (var gear : java.util.Map.of(EquipmentSlot.HEAD, "hazmat_mask", EquipmentSlot.CHEST, "hazmat_gown", EquipmentSlot.LEGS, "hazmat_pants", EquipmentSlot.FEET, "hazmat_boots").entrySet()) {
                                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("mekanism:" + gear.getValue())); require(item != Items.AIR, "native hazmat item exists"); actor.setItemSlot(gear.getKey(), new ItemStack(item));
                                }
                            }
                            if (variant == PigmeeVariant.HYPERDIMENSIONAL && net.neoforged.fml.ModList.get().isLoaded("mekanism")) actor.setItemSlot(EquipmentSlot.CHEST, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("mekanism:jetpack"))));
                            if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
                                var head = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(actor).orElseThrow().getStacksHandler("head").orElseThrow();
                                head.getStacks().setStackInSlot(0, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(PigmeeVariant.CREATIVE.blockId()).asItem()));
                                head.getCosmeticStacks().setStackInSlot(0, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(PigmeeVariant.NORMAL.blockId()).asItem())); head.getRenders().set(0, true);
                            }
                        }
                        var target = manager.active(actors.get(0)); owner.teleportTo(level, target.getX(), 100, 2.5, java.util.Set.of(), 0, 0);
                        PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), target); owner.teleportTo(level, .5, 100, -1.5, java.util.Set.of(), 0, 0);
                    }); since = ticks;
                }
                case 1 -> {
                    if (ticks - since < 40 || actors.size() != 3 || actors.stream().anyMatch(id -> mc.level.getPlayerByUUID(id) == null || !PigmeeClientIdentity.rendered(id))) return;
                    for (var id : actors) { var player = mc.level.getPlayerByUUID(id); var kind = PigmeeClientIdentity.variant(id); var chest = kind != PigmeeVariant.NORMAL && net.neoforged.fml.ModList.get().isLoaded("mekanism") ? net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(kind == PigmeeVariant.CREATIVE ? "mekanism:hazmat_gown" : "mekanism:jetpack")) : Items.DIAMOND_CHESTPLATE; require(player.getItemBySlot(EquipmentSlot.CHEST).is(chest) && player.getOffhandItem().is(Items.SHIELD), "native equipment tracking"); }
                    net.minecraft.client.Screenshot.grab(mc.gameDirectory, "pigmee-third-person-gear.png", mc.getMainRenderTarget(), message -> {});
                    var player = (net.minecraft.client.player.AbstractClientPlayer) mc.level.getPlayerByUUID(actors.get(0));
                    var types = new java.util.HashSet<String>(); var buffers = mc.renderBuffers().bufferSource(); net.minecraft.client.renderer.MultiBufferSource counted = type -> { types.add(type.toString()); return buffers.getBuffer(type); };
                    var render = com.moakiee.pigmeecraft.client.workstation.PigmeeGearRenderer.class.getDeclaredMethod("render", net.minecraft.client.player.AbstractClientPlayer.class, float.class, com.mojang.blaze3d.vertex.PoseStack.class, net.minecraft.client.renderer.MultiBufferSource.class, int.class); render.setAccessible(true);
                    render.invoke(null, player, 0F, new com.mojang.blaze3d.vertex.PoseStack(), counted, 15728880); buffers.endBatch();
                    require(types.stream().anyMatch(type -> type.contains("armor")) && types.size() >= 4, "native armor materials and hand item buffers are emitted: " + types);
                    require(types.contains(net.minecraft.client.renderer.Sheets.armorTrimsSheet(false).toString()) && types.contains(net.minecraft.client.renderer.RenderType.armorEntityGlint().toString()), "native armor trim and glint layers are emitted");
                    if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
                        var custom = (net.minecraft.client.player.AbstractClientPlayer) mc.level.getPlayerByUUID(actors.get(2)); var customTypes = new java.util.HashSet<String>();
                        net.minecraft.client.renderer.MultiBufferSource countedCustom = type -> { customTypes.add(type.toString()); return buffers.getBuffer(type); };
                        render.invoke(null, custom, 0F, new com.mojang.blaze3d.vertex.PoseStack(), countedCustom, 15728880); buffers.endBatch(); require(customTypes.stream().anyMatch(type -> type.contains("hazmat")), "native hazmat armor material emits buffers: " + customTypes);
                        var pack = (net.minecraft.client.player.AbstractClientPlayer) mc.level.getPlayerByUUID(actors.get(1));
                        require(((net.minecraft.world.item.ArmorItem) pack.getItemBySlot(EquipmentSlot.CHEST).getItem()).getMaterial().value().layers().isEmpty(), "jetpack uses its custom item model");
                        customTypes.clear(); render.invoke(null, pack, 0F, new com.mojang.blaze3d.vertex.PoseStack(), countedCustom, 15728880); buffers.endBatch(); require(customTypes.stream().anyMatch(type -> type.contains("jetpack")), "native jetpack item model emits buffers: " + customTypes);
                    }
                    if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
                        var visible = com.moakiee.pigmeecraft.integration.curios.PigmeeCuriosIntegration.visibleItems(player);
                        require(visible.size() == 1 && visible.get(0).stack().is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(PigmeeVariant.NORMAL.blockId()).asItem()), "cosmetic head overrides functional head visually");
                        require(com.moakiee.pigmeecraft.integration.curios.PigmeeCuriosIntegration.isWearing(player, stack -> stack.is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(PigmeeVariant.CREATIVE.blockId()).asItem()))
                                && !com.moakiee.pigmeecraft.integration.curios.PigmeeCuriosIntegration.isWearing(player, stack -> stack.is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(PigmeeVariant.NORMAL.blockId()).asItem())), "only functional equipment supplies abilities");
                    }
                    server(() -> { if (net.neoforged.fml.ModList.get().isLoaded("curios")) for (var id : actors) {
                        var actor = PigmeeWorkstationRuntime.manager(mc.getSingleplayerServer()).active(id);
                        top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(actor).orElseThrow().getStacksHandler("head").orElseThrow().getRenders().set(0, false);
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(actor, new top.theillusivec4.curios.common.network.server.sync.SPacketSyncRender(actor.getId(), "head", 0, false));
                    } }); since = ticks;
                }
                case 2 -> {
                    if (ticks - since < 30) return;
                    if (net.neoforged.fml.ModList.get().isLoaded("curios")) require(com.moakiee.pigmeecraft.integration.curios.PigmeeCuriosIntegration.visibleItems(mc.level.getPlayerByUUID(actors.get(0))).isEmpty(), "native render toggle hides the item");
                    net.minecraft.client.Screenshot.grab(mc.gameDirectory, "pigmee-third-person-no-curios.png", mc.getMainRenderTarget(), message -> {});
                    mc.player.getInventory().selected = 0; mc.gameMode.tick(); org.lwjgl.glfw.GLFW.glfwFocusWindow(mc.getWindow().getWindow()); mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); since = ticks;
                }
                case 3 -> {
                    if (!(mc.screen instanceof PigmeeControlScreen) || ticks - since < 30) return;
                    require(PigmeeControlScreen.renderState().hotbar().get(0).is(Items.DIAMOND_SWORD), "first-person keeps the native hand item");
                    var types = new java.util.HashSet<String>(); var buffers = mc.renderBuffers().bufferSource(); net.minecraft.client.renderer.MultiBufferSource counted = type -> { types.add(type.toString()); return buffers.getBuffer(type); };
                    var render = com.moakiee.pigmeecraft.client.workstation.PigmeeGearRenderer.class.getDeclaredMethod("render", net.minecraft.client.player.AbstractClientPlayer.class, float.class, com.mojang.blaze3d.vertex.PoseStack.class, net.minecraft.client.renderer.MultiBufferSource.class, int.class); render.setAccessible(true);
                    render.invoke(null, mc.level.getPlayerByUUID(actors.get(0)), 0F, new com.mojang.blaze3d.vertex.PoseStack(), counted, 15728880); require(types.isEmpty(), "viewed actor gear is hidden in first person");
                    net.minecraft.client.Screenshot.grab(mc.gameDirectory, "pigmee-gear-first-person.png", mc.getMainRenderTarget(), message -> {}); mc.screen.onClose();
                    server(() -> { var owner = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); owner.teleportTo(owner.serverLevel(), .5, 100, 10.5, java.util.Set.of(), 180, 0); }); since = ticks;
                }
                case 4 -> {
                    if (ticks - since < 30) return; net.minecraft.client.Screenshot.grab(mc.gameDirectory, "pigmee-third-person-back.png", mc.getMainRenderTarget(), message -> {});
                    server(() -> { var manager = PigmeeWorkstationRuntime.manager(mc.getSingleplayerServer()); for (var id : actors) manager.deactivate(id); });
                }
                case 5 -> { finish(null); return; }
            }
            phase++;
        } catch (Throwable failure) { finish(failure); }
    }
    private static void server(Runnable work) { pending = new CompletableFuture<>(); var result = pending; Minecraft.getInstance().getSingleplayerServer().execute(() -> { try { work.run(); result.complete(null); } catch (Throwable failure) { result.completeExceptionally(failure); } }); }
    private static void require(boolean value, String reason) { if (!value) throw new AssertionError(reason); }
    private static void finish(Throwable failure) { done = true; var mc = Minecraft.getInstance(); var result = failure == null ? "PIGMEE_GEAR_CLIENT_PASS: three variants, native armor, hands, cosmetics and first-person" : "PIGMEE_GEAR_CLIENT_FAIL phase=" + phase + ": " + failure; System.out.println(result); if (failure != null) failure.printStackTrace(); try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-gear-client-result.txt"), result); } catch (Exception ignored) {} mc.stop(); }
}

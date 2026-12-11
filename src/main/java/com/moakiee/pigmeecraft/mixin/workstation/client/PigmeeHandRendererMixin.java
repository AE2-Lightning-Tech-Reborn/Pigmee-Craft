package com.moakiee.pigmeecraft.mixin.workstation.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen;
import com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess;
import com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderAccess.Cache;
import com.moakiee.pigmeecraft.client.workstation.PigmeeHandRenderScope;
import com.moakiee.pigmeecraft.client.workstation.PigmeeRenderPlayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class PigmeeHandRendererMixin implements PigmeeHandRenderAccess {
    @Shadow private ItemStack mainHandItem, offHandItem;
    @Shadow private float mainHandHeight, oMainHandHeight, offHandHeight, oOffHandHeight;
    @Unique private PigmeeRenderPlayer pigmeecraft$player;
    @Unique private Cache pigmeecraft$cache;
    @Unique private Cache pigmeecraft$capture() { return new Cache(mainHandItem, offHandItem, mainHandHeight, oMainHandHeight, offHandHeight, oOffHandHeight); }
    @Unique private void pigmeecraft$restore(Cache cache) {
        mainHandItem = cache.main(); offHandItem = cache.off(); mainHandHeight = cache.mainHeight(); oMainHandHeight = cache.oldMainHeight();
        offHandHeight = cache.offHeight(); oOffHandHeight = cache.oldOffHeight();
    }
    @Override public void pigmeecraft$clearHands() { pigmeecraft$player = null; pigmeecraft$cache = null; }
    @Override public PigmeeRenderPlayer pigmeecraft$renderPlayer() { return pigmeecraft$player; }
    @Override public PigmeeRenderPlayer pigmeecraft$prepareRenderPlayer() { return pigmeecraft$prepare() ? pigmeecraft$player : null; }
    @Unique private boolean pigmeecraft$prepare() {
        var mc = Minecraft.getInstance(); var state = PigmeeControlScreen.renderState();
        if (state == null || mc.level == null || mc.getConnection() == null
                || !(PigmeeControlScreen.renderView(mc.player) instanceof net.minecraft.client.player.AbstractClientPlayer actor)
                || actor == mc.player) {
            pigmeecraft$clearHands(); return false;
        }
        if (pigmeecraft$player == null || pigmeecraft$player.actor() != actor) {
            pigmeecraft$player = new PigmeeRenderPlayer(mc, actor);
            pigmeecraft$cache = new Cache(ItemStack.EMPTY, ItemStack.EMPTY, 0, 0, 0, 0);
        }
        pigmeecraft$player.update(state); return true;
    }
    @Unique private void pigmeecraft$withCache(Runnable work) {
        var owner = pigmeecraft$capture(); var subject = pigmeecraft$player;
        pigmeecraft$restore(pigmeecraft$cache);
        try { PigmeeHandRenderScope.run(subject, work); }
        finally {
            if (pigmeecraft$player == subject) pigmeecraft$cache = pigmeecraft$capture();
            pigmeecraft$restore(owner);
        }
    }
    @ModifyVariable(method = "renderHandsWithItems", at = @At("HEAD"), argsOnly = true)
    private LocalPlayer pigmeecraft$nestedSubject(LocalPlayer player) { return PigmeeHandRenderScope.player(player); }
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$hands(float delta, PoseStack pose, MultiBufferSource.BufferSource buffers, LocalPlayer player, int light, CallbackInfo ci) {
        if (PigmeeHandRenderScope.current() != null || PigmeeControlScreen.renderState() == null) return;
        ci.cancel();
        if (!pigmeecraft$prepare()) return;
        int actorLight = Minecraft.getInstance().getEntityRenderDispatcher().getPackedLightCoords(pigmeecraft$player.actor(), delta);
        pigmeecraft$withCache(() -> ((ItemInHandRenderer) (Object) this).renderHandsWithItems(delta, pose, buffers, pigmeecraft$player, actorLight));
    }
    @Inject(method = "tick", at = @At("RETURN"))
    private void pigmeecraft$tickHands(CallbackInfo ci) {
        if (PigmeeHandRenderScope.current() != null || !pigmeecraft$prepare()) return;
        pigmeecraft$withCache(() -> ((ItemInHandRenderer) (Object) this).tick());
    }
    @WrapOperation(method = {"tick", "renderMapHand", "renderOneHandedMap", "renderTwoHandedMap", "renderPlayerArm", "renderArmWithItem"},
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;player:Lnet/minecraft/client/player/LocalPlayer;"))
    private LocalPlayer pigmeecraft$nativePlayer(Minecraft mc, Operation<LocalPlayer> original) { return PigmeeHandRenderScope.player(original.call(mc)); }
}

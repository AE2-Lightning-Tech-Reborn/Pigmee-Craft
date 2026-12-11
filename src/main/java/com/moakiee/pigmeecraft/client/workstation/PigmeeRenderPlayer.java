package com.moakiee.pigmeecraft.client.workstation;

import com.moakiee.pigmeecraft.workstation.PigmeeControlStatePacket;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.CommonListenerCookie;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.ServerLinks;
import net.minecraft.stats.StatsCounter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/** Disposable render subject. It never joins the world and its connection discards every packet. */
public final class PigmeeRenderPlayer extends LocalPlayer {
    private final AbstractClientPlayer actor;
    private int renderEnchantmentSeed;
    public PigmeeRenderPlayer(Minecraft mc, AbstractClientPlayer actor) {
        super(mc, (net.minecraft.client.multiplayer.ClientLevel) actor.level(), listener(mc, actor), new StatsCounter(), new ClientRecipeBook(), false, false);
        this.actor = actor;
        setId(actor.getId());
    }
    private static ClientPacketListener listener(Minecraft mc, AbstractClientPlayer actor) {
        var real = mc.getConnection();
        var sink = new Connection(PacketFlow.CLIENTBOUND) {
            @Override public void send(Packet<?> packet, PacketSendListener callback, boolean flush) { }
            @Override public void runOnceConnected(java.util.function.Consumer<Connection> work) { work.accept(this); }
        };
        var cookie = new CommonListenerCookie(actor.getGameProfile(), null, mc.level.registryAccess().freeze(), mc.level.enabledFeatures(),
                null, null, null, Map.of(), null, false, Map.of(), ServerLinks.EMPTY, real.getConnectionType());
        return new ClientPacketListener(mc, sink, cookie) {
            @Override public void close() { }
            @Override public PlayerInfo getPlayerInfo(java.util.UUID id) { return real.getPlayerInfo(id); }
            @Override public PlayerInfo getPlayerInfo(String name) { return real.getPlayerInfo(name); }
            @Override public net.minecraft.client.multiplayer.ClientLevel getLevel() { return (net.minecraft.client.multiplayer.ClientLevel) actor.level(); }
            @Override public net.minecraft.world.item.crafting.RecipeManager getRecipeManager() { return real.getRecipeManager(); }
        };
    }
    public AbstractClientPlayer actor() { return actor; }
    public void update(PigmeeControlStatePacket state) {
        setPos(actor.getX(), actor.getY(), actor.getZ());
        xo = actor.xo; yo = actor.yo; zo = actor.zo;
        xOld = actor.xOld; yOld = actor.yOld; zOld = actor.zOld;
        setYRot(actor.getYRot()); setXRot(actor.getXRot()); yRotO = actor.yRotO; xRotO = actor.xRotO;
        yBodyRot = actor.yBodyRot; yBodyRotO = actor.yBodyRotO; yHeadRot = actor.yHeadRot; yHeadRotO = actor.yHeadRotO;
        xBob = getXRot(); xBobO = xRotO; yBob = getYRot(); yBobO = yRotO;
        walkDist = actor.walkDist; walkDistO = actor.walkDistO; bob = actor.bob; oBob = actor.oBob; tickCount = actor.tickCount;
        noPhysics = state.noPhysics(); setOnGround(actor.onGround());
        swingingArm = actor.swingingArm; hurtTime = actor.hurtTime; hurtDuration = actor.hurtDuration; deathTime = actor.deathTime;
        setPose(actor.getPose()); setDeltaMovement(actor.getDeltaMovement());
        boolean scaleChanged = getScale() != actor.getScale(); getAttributes().assignAllValues(actor.getAttributes());
        if (scaleChanged) refreshDimensions();
        var render = state.render();
        setHealth(state.health()); getFoodData().setFoodLevel(state.food()); getFoodData().setSaturation(render.saturation()); getFoodData().setExhaustion(render.exhaustion());
        experienceLevel = render.experienceLevel(); totalExperience = render.totalExperience(); experienceProgress = render.experienceProgress(); renderEnchantmentSeed = render.enchantmentSeed();
        setAbsorptionAmount(render.absorption());
        var ownFluid = (PigmeeRenderFluidAccess) (Object) this; var sourceFluid = (PigmeeRenderFluidAccess) actor;
        ownFluid.pigmeecraft$fluidOnEyes(actor.getEyeInFluidType());
        ownFluid.pigmeecraft$fluidHeights().clear(); ownFluid.pigmeecraft$fluidHeights().putAll(sourceFluid.pigmeecraft$fluidHeights());
        getInventory().selected = state.selected();
        for (int slot = 0; slot < 41; slot++) copySlot(slot, state.inventory().get(slot));
        var abilities = getAbilities(); int flags = render.abilities();
        abilities.invulnerable = (flags & 1) != 0; abilities.flying = (flags & 2) != 0; abilities.mayfly = (flags & 4) != 0;
        abilities.instabuild = (flags & 8) != 0; abilities.mayBuild = (flags & 16) != 0;
        abilities.setFlyingSpeed(render.flyingSpeed()); abilities.setWalkingSpeed(render.walkingSpeed());
    }
    private void copySlot(int slot, ItemStack stack) { if (!ItemStack.matches(getInventory().getItem(slot), stack)) getInventory().setItem(slot, stack.copy()); }
    @Override public void tick() { }
    @Override public void aiStep() { }
    @Override public void respawn() { }
    @Override public void closeContainer() { }
    @Override public void swing(InteractionHand hand) { }
    @Override public boolean drop(boolean all) { return false; }
    @Override public boolean startRiding(net.minecraft.world.entity.Entity vehicle, boolean force) { return false; }
    @Override public void stopRiding() { }
    @Override public boolean isFakePlayer() { return true; }
    @Override public int getEnchantmentSeed() { return renderEnchantmentSeed; }
    @Override public boolean isNoGravity() { return actor != null && actor.isNoGravity(); }
    @Override public HumanoidArm getMainArm() { return actor == null ? super.getMainArm() : actor.getMainArm(); }
    @Override public boolean isUsingItem() { return actor != null && actor.isUsingItem(); }
    @Override public InteractionHand getUsedItemHand() { return actor == null ? InteractionHand.MAIN_HAND : actor.getUsedItemHand(); }
    @Override public ItemStack getUseItem() { return actor == null ? ItemStack.EMPTY : actor.getUseItem().copy(); }
    @Override public int getUseItemRemainingTicks() { return actor == null ? 0 : actor.getUseItemRemainingTicks(); }
    @Override public int getTicksUsingItem() { return actor == null ? 0 : actor.getTicksUsingItem(); }
    @Override public float getAttackAnim(float delta) { return actor == null ? 0 : actor.getAttackAnim(delta); }
    @Override public float getAttackStrengthScale(float delta) { return actor == null ? 1 : actor.getAttackStrengthScale(delta); }
    @Override public boolean isBlocking() { return actor != null && actor.isBlocking(); }
    @Override public boolean isInvisible() { return actor != null && actor.isInvisible(); }
    @Override public boolean hasEffect(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) { return actor != null && actor.hasEffect(effect); }
    @Override public net.minecraft.world.effect.MobEffectInstance getEffect(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
        var source = actor == null ? null : actor.getEffect(effect);
        return source == null ? null : new net.minecraft.world.effect.MobEffectInstance(source) {
            @Override public float getBlendFactor(net.minecraft.world.entity.LivingEntity entity, float delta) { return source.getBlendFactor(actor, delta); }
        };
    }
    @Override public java.util.Collection<net.minecraft.world.effect.MobEffectInstance> getActiveEffects() { return getActiveEffectsMap().values(); }
    @Override public java.util.Map<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>, net.minecraft.world.effect.MobEffectInstance> getActiveEffectsMap() {
        if (actor == null) return java.util.Map.of();
        return actor.getActiveEffectsMap().keySet().stream().collect(java.util.stream.Collectors.toUnmodifiableMap(java.util.function.Function.identity(), this::getEffect));
    }
    @Override public float getWaterVision() { return actor instanceof LocalPlayer local ? local.getWaterVision() : 1F; }
    @Override public boolean isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart part) { return actor != null && actor.isModelPartShown(part); }
    @Override public boolean isSpectator() { return actor != null && actor.isSpectator(); }
    @Override public boolean isOnFire() { return actor != null && actor.isOnFire(); }
    @Override public boolean isEyeInFluid(net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> fluid) { return actor != null && actor.isEyeInFluid(fluid); }
    @Override public boolean isHandsBusy() { return false; }
}

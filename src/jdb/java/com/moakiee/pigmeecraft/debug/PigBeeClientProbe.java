package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.productivebees.PigBeeIntegration;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import cy.jdkdigital.productivebees.common.entity.bee.ConfigurableBee;
import cy.jdkdigital.productivebees.init.ModBlocks;
import cy.jdkdigital.productivebees.init.ModEntities;
import java.nio.file.Files;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Render the real PB entity with and without GeckoLib. Excluded from the release jar. */
@EventBusSubscriber(modid="pigmeecraft", value=Dist.CLIENT)
public final class PigBeeClientProbe {
    private static int ticks, phase;
    private static boolean done;
    private static volatile boolean ready;
    private static volatile Throwable failure;
    private static UUID beeId;

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmee.pigBeeClientProbe") || done) return;
        var mc=Minecraft.getInstance();
        mc.options.pauseOnLostFocus=false; mc.getToasts().clear();
        if (mc.player==null || mc.getSingleplayerServer()==null || ++ticks%43!=0) return;
        try {
            require(ticks<900,"client probe timeout");
            if (failure!=null) throw new AssertionError("server fixture",failure);
            switch(phase) {
                case 0 -> {
                    mc.getWindow().setWindowed(1000,800); mc.options.fov().set(40);
                    mc.options.hideGui=true; mc.resizeDisplay();
                    mc.getSingleplayerServer().execute(()->{
                        try { setup(mc); ready=true; } catch(Throwable e) { failure=e; }
                    });
                }
                case 1 -> {
                    if (!ready) return;
                    var bee=findBee(mc);
                    if (bee==null) return;
                    require(bee.getName().getString().equals("猪bee"),"translated entity name: "+bee.getName().getString());
                    require(bee.getClass().getSimpleName().equals(ModList.get().isLoaded("geckolib")?"GeckoBee":"ConfigurableBee"),"correct PB entity implementation");
                    var renderer=mc.getEntityRenderDispatcher().getRenderer(bee);
                    require(renderer.getTextureLocation(bee).getNamespace().equals("pigmeecraft"),"own texture selected");
                    for (var suffix:new String[]{"","_angry","_nectar","_angry_nectar"})
                        require(mc.getResourceManager().getResource(PigmeeCraft.id("textures/entity/pig_bee/bee"+suffix+".png")).isPresent(),"missing texture "+suffix);
                    require(mc.getResourceManager().getResource(PigmeeCraft.id("geo/entity/pig_bee.geo.json")).isPresent(),"missing Gecko model");
                }
                case 2 -> shot(mc,"pig-bee-front");
                case 3 -> shot(mc,"pig-bee-wings");
                case 4 -> mc.getSingleplayerServer().execute(()->{
                    var player=mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                    player.teleportTo(player.serverLevel(),3.5,101,3.5,Set.of(),135,13);
                });
                case 5 -> shot(mc,"pig-bee-back");
                case 6 -> mc.getSingleplayerServer().execute(()->{
                    var player=mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                    player.teleportTo(player.serverLevel(),-3.5,101,-3.5,Set.of(),-45,9);
                });
                case 7 -> shot(mc,"pig-bee-other-side");
                case 8 -> {
                    report(mc,"PASS: PB entity and translated name synced, custom renderer and four texture states loaded; GeckoLib="+ModList.get().isLoaded("geckolib")+"; front/wing/back/both-side screenshots saved.");
                    done=true; mc.stop();
                }
            }
            phase++;
        } catch(Throwable e) { e.printStackTrace(); report(mc,"FAIL phase="+phase+": "+e); done=true; mc.stop(); }
    }

    private static void setup(Minecraft mc) {
        var server=mc.getSingleplayerServer(); var level=server.overworld();
        level.setDayTime(6000); level.setWeatherParameters(6000,0,false,false);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
        for (var e:level.getEntitiesOfClass(ConfigurableBee.class,new AABB(-8,99,-8,8,110,8))) e.discard();
        for (int x=-6;x<=6;x++) for(int z=-6;z<=6;z++) {
            level.setBlockAndUpdate(new BlockPos(x,100,z),Blocks.SMOOTH_QUARTZ.defaultBlockState());
            for(int y=101;y<=105;y++) level.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
        }
        var feederPos=new BlockPos(0,101,0);
        level.setBlockAndUpdate(feederPos,ModBlocks.FEEDER.get().defaultBlockState());
        level.getCapability(Capabilities.ItemHandler.BLOCK,feederPos,null).insertItem(0,PigmeeItems.PIGMEE_CORE.toStack(),false);
        level.setBlockAndUpdate(new BlockPos(-1,101,1),PigmeeFumos.PIGMEE_FUMO.get().defaultBlockState());
        for(var item:level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(-8,99,-8,8,110,8))) item.discard();
        var bee=ModEntities.CONFIGURABLE_BEE.get().create(level);
        bee.setBeeType(PigBeeIntegration.BEE_TYPE.toString()); bee.setDefaultAttributes();
        bee.setNoAi(true); bee.setNoGravity(true); bee.setPersistenceRequired();
        bee.moveTo(0.5,101.75,0.5,180,0); bee.yBodyRot=180; bee.yHeadRot=180;
        level.addFreshEntity(bee); beeId=bee.getUUID();
        var player=server.getPlayerList().getPlayer(mc.player.getUUID());
        player.getInventory().clearContent(); player.setGameMode(GameType.CREATIVE);
        player.teleportTo(level,3.5,101,-3.5,Set.of(),37,9);
    }

    private static ConfigurableBee findBee(Minecraft mc) {
        for(Entity e:mc.level.entitiesForRendering()) if(e.getUUID().equals(beeId)) return (ConfigurableBee)e;
        return null;
    }
    private static void shot(Minecraft mc,String name) { Screenshot.grab(mc.gameDirectory,name+".png",mc.getMainRenderTarget(),ignored->{}); }
    private static void require(boolean value,String message) { if(!value) throw new AssertionError(message); }
    private static void report(Minecraft mc,String message) {
        System.out.println("PIG_BEE_CLIENT_PROBE "+message);
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pig-bee-result.txt"),message); }
        catch(Exception e) { throw new RuntimeException(e); }
    }
}

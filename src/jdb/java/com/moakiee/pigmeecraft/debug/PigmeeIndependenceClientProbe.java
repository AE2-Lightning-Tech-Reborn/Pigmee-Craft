package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.blockentity.PigmeeBankBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity;
import com.moakiee.pigmeecraft.client.machine.PigmeeBankScreen;
import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** Isolated real packet/UI probe; it never enters the release jar. */
@EventBusSubscriber(modid="pigmeecraft",value=Dist.CLIENT)
public final class PigmeeIndependenceClientProbe {
    private static final BlockPos BANK=new BlockPos(0,101,0), TANK=new BlockPos(2,101,0);
    private static int ticks,phase;
    private static boolean done;
    private static volatile Throwable serverFailure;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(!Boolean.getBoolean("pigmee.independenceClientProbe")||done)return;
        var mc=Minecraft.getInstance();mc.options.pauseOnLostFocus=false;mc.getToasts().clear();
        if(mc.player==null||mc.getSingleplayerServer()==null||++ticks%20!=0)return;
        try {
            require(ticks<1400,"Timeout phase "+phase);
            if(serverFailure!=null)throw new AssertionError("Server fixture",serverFailure);
            switch(phase){
                case 0 -> {
                    mc.getWindow().setWindowed(1000,800); mc.options.guiScale().set(3); mc.resizeDisplay();
                    onServer(()->setup(mc));
                }
                case 1 -> {
                    if(!(mc.level.getBlockEntity(TANK) instanceof PigmeeTankBlockEntity))return;
                    checkModels(mc,"pigmee_bank");checkModels(mc,"pigmee_tank");checkAllModels(mc);
                    Screenshot.grab(mc.gameDirectory,"pigmee-bank-and-tank-world.png",mc.getMainRenderTarget(),ignored->{});
                    open(mc,BANK);
                }
                case 2 -> {require(!menu(mc).isFluid(),"Expected item bank");click(mc,29,0,ClickType.QUICK_MOVE);}
                case 3 -> {
                    require(menu(mc).principalText().equals("64.000")&&menu(mc).availableText().equals("32"),"Shift deposit must immediately charge half");
                    click(mc,30,0,ClickType.QUICK_MOVE);
                }
                case 4 -> {
                    require(menu(mc).principalText().equals("100.000"),"Second stack must deposit directly");
                    click(mc,0,1,ClickType.PICKUP);
                }
                case 5 -> {
                    require(menu(mc).getCarried().getCount()==25,"Right click must withdraw 25 from the 50-item output");
                    double principal=new BigDecimal(menu(mc).principalText()).doubleValue();
                    require(principal>=50&&principal<50.1,"Expected about 50 principal after live-time withdrawal, got "+principal);
                    click(mc,2,0,ClickType.PICKUP);
                    org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(),10,10);
                }
                case 6 -> {require(menu(mc).getCarried().isEmpty(),"Withdrawn stack must move into inventory");click(mc,31,0,ClickType.QUICK_MOVE);}
                case 7 -> {
                    require(mc.player.getInventory().getItem(2).is(Items.GOLD_INGOT),"Other item type must be rejected");
                    Screenshot.grab(mc.gameDirectory,"pigmee-bank-partial.png",mc.getMainRenderTarget(),ignored->{});
                    onServer(()->{
                        var bank=(PigmeeBankBlockEntity)mc.getSingleplayerServer().overworld().getBlockEntity(BANK);
                        var tag=bank.saveWithoutMetadata(bank.getLevel().registryAccess());
                        tag.getCompound("Ledger").putString("RateNumerator","4");
                        tag.getCompound("Ledger").putString("RateDenominator","5");
                        tag.getCompound("Ledger").putLong("Time",bank.getLevel().getGameTime());
                        bank.loadWithComponents(tag,bank.getLevel().registryAccess());
                        mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()).getInventory().setItem(0,new ItemStack(Items.DIAMOND,64));
                    });
                }
                case 8 -> {
                    require(menu(mc).returnRate()>=800_000,"Aged account rate must synchronize");
                    Screenshot.grab(mc.gameDirectory,"pigmee-bank-live.png",mc.getMainRenderTarget(),ignored->{});
                    click(mc,29,0,ClickType.QUICK_MOVE);
                }
                case 9 -> {
                    require(menu(mc).returnRate()>500_000&&menu(mc).returnRate()<800_000,"New deposit must lower the visible overall rate");
                    Screenshot.grab(mc.gameDirectory,"pigmee-bank-topup.png",mc.getMainRenderTarget(),ignored->{});
                    mc.player.closeContainer();
                }
                case 10 -> open(mc,TANK);
                case 11 -> {require(menu(mc).isFluid(),"Expected tank screen");click(mc,32,0,ClickType.QUICK_MOVE);}
                case 12 -> {
                    require(menu(mc).principalText().equals("1.000 B")&&mc.player.getInventory().getItem(3).is(Items.BUCKET),"Shift bucket must deposit one B");
                    click(mc,32,0,ClickType.QUICK_MOVE);
                }
                case 13 -> {
                    require(mc.player.getInventory().getItem(3).is(Items.BUCKET),"Insufficient fluid must not consume the empty bucket");
                    onServer(()->{
                        var tank=(PigmeeTankBlockEntity)mc.getSingleplayerServer().overworld().getBlockEntity(TANK);
                        require(tank.fill(new FluidStack(Fluids.WATER,Integer.MAX_VALUE),FluidAction.EXECUTE)==8_191_000,"Pipe fill must stop at 8192 B");
                    });
                }
                case 14 -> {
                    require(menu(mc).principalText().equals("8192.000 B"),"Full tank capacity must sync without integer overflow");
                    click(mc,32,0,ClickType.QUICK_MOVE);
                }
                case 15 -> {
                    require(mc.player.getInventory().getItem(3).is(Items.WATER_BUCKET),"Shift empty bucket must withdraw");
                    double principal=Double.parseDouble(menu(mc).principalText().replace(" B",""));
                    require(principal>=8190&&principal<8190.1,"Taking one B at 50% must debit about two B principal");
                    require(menu(mc).snapshot().fluid().is(Fluids.WATER),"Fluid identity must synchronize");
                    org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(),10,10);
                }
                case 16 -> {
                    Screenshot.grab(mc.gameDirectory,"pigmee-tank-live.png",mc.getMainRenderTarget(),ignored->{});
                    mc.player.closeContainer();
                }
                case 17 -> {
                    if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()) open(mc,new BlockPos(-2,101,0));
                    else phase = 18;
                }
                case 18 -> {
                    require(mc.screen instanceof com.moakiee.pigmeecraft.client.machine.PigmeeSynthesisStationScreen,
                            "Synthesis station must open without relying on LT UI classes");
                    Screenshot.grab(mc.gameDirectory,"pigmee-independent-synthesis.png",mc.getMainRenderTarget(),ignored->{});
                    mc.player.closeContainer();
                }
                case 19 -> {
                    report(mc,"PASS: real bank/tank screens, Shift deposit/withdraw, half-stack partial withdrawal, "
                            +"principal debit, lower weighted rate on top-up, huge fluid counter sync, bucket transfers, "
                            +"capacity, type lock, recipes and all registered block/item models; AE2 UI checked="
                            +com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()+"; "
                            +"LT loaded="+com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()+"; screenshots saved.");done=true;mc.stop();
                }
                default -> throw new AssertionError("Unexpected phase");
            }
            phase++;
        }catch(Throwable failure){failure.printStackTrace();report(mc,"FAIL phase="+phase+": "+failure);done=true;mc.stop();}
    }
    private static PigmeeBankMenu menu(Minecraft mc){require(mc.screen instanceof PigmeeBankScreen,"Expected account screen, got "+mc.screen);return ((PigmeeBankScreen)mc.screen).getMenu();}
    private static void click(Minecraft mc,int slot,int button,ClickType type){mc.gameMode.handleInventoryMouseClick(menu(mc).containerId,slot,button,type,mc.player);}
    private static void open(Minecraft mc,BlockPos pos){mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(pos.getCenter(),Direction.NORTH,pos,false));}
    private static void setup(Minecraft mc){
        var server=mc.getSingleplayerServer();var player=server.getPlayerList().getPlayer(mc.player.getUUID());var level=player.serverLevel();
        require(player.getPersistentData().getBoolean("ae2lt.pigmee_fumo_gifted"), "Real player login must execute the Pigmee gift handler");
        level.setDayTime(6000);level.setWeatherParameters(6000,0,false,false);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
        for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)level.setBlockAndUpdate(new BlockPos(x,100,z),Blocks.SMOOTH_STONE.defaultBlockState());
        level.setBlockAndUpdate(BANK,Blocks.AIR.defaultBlockState());level.setBlockAndUpdate(TANK,Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(BANK,PigmeeBlocks.PIGMEE_BANK.get().defaultBlockState());level.setBlockAndUpdate(TANK,PigmeeBlocks.PIGMEE_TANK.get().defaultBlockState());
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
            level.setBlockAndUpdate(new BlockPos(-2,101,0),Ae2Blocks.PIGMEE_SYNTHESIS_STATION.get().defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(-2,101,1),Blocks.BARREL.defaultBlockState());
        ((net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(new BlockPos(-2,101,1))).setItem(0,new ItemStack(Items.OAK_LOG,32));
        level.setBlockAndUpdate(new BlockPos(-1,101,1),com.moakiee.pigmeecraft.registry.PigmeeFumos.PIGMEE_FUMO.get().defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(0,101,1),com.moakiee.pigmeecraft.registry.PigmeeFumos.FLYING_PIGMEE_FUMO.get().defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(1,101,1),com.moakiee.pigmeecraft.registry.PigmeeFumos.RAINBOW_PIGMEE_FUMO.get().defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(2,101,1),com.moakiee.pigmeecraft.registry.PigmeeFumos.CREATIVE_PIGMEE_FUMO.get().defaultBlockState());
        for(int x=-1;x<=2;x++) level.setBlockAndUpdate(new BlockPos(x,100,1),PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(net.minecraft.world.item.DyeColor.PINK).get().defaultBlockState());
        player.getInventory().clearContent();
        player.getInventory().setItem(0,new ItemStack(Items.DIAMOND,64));player.getInventory().setItem(1,new ItemStack(Items.DIAMOND,36));
        player.getInventory().setItem(2,new ItemStack(Items.GOLD_INGOT,64));player.getInventory().setItem(3,new ItemStack(Items.WATER_BUCKET));
        player.getInventory().selected=8;player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level,0.5,101,-2.5,Set.of(),0,16);
        require(level.getRecipeManager().byKey(PigmeeCraft.id("pigmee_tank")).isPresent(),"Tank recipe missing");
    }
    private static void checkModels(Minecraft mc,String name){
        var block=name.equals("pigmee_bank")?PigmeeBlocks.PIGMEE_BANK.get():PigmeeBlocks.PIGMEE_TANK.get();
        var state=block.defaultBlockState();var world=mc.getBlockRenderer().getBlockModel(state);
        var item=mc.getModelManager().getModel(ModelResourceLocation.inventory(PigmeeCraft.id(name)));
        for(var model:new net.minecraft.client.resources.model.BakedModel[]{world,item}){
            require(model!=mc.getModelManager().getMissingModel(),"Missing model: "+name);
            var quads=new java.util.ArrayList<>(model.getQuads(state,null,RandomSource.create(42)));
            for(var direction:Direction.values())quads.addAll(model.getQuads(state,direction,RandomSource.create(42)));
            require(!quads.isEmpty()&&quads.stream().noneMatch(q->q.getSprite().contents().name().getPath().equals("missingno")),"Missing geometry/textures: "+name);
        }
    }
    private static void checkAllModels(Minecraft mc) {
        if (!com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech())
            require(!net.neoforged.fml.ModList.get().isLoaded("thunderbolt"), "Standalone client must not contain Thunderbolt");
        for (var entry : PigmeeBlocks.BLOCKS.getEntries()) {
            var state = entry.get().defaultBlockState();
            var model = mc.getBlockRenderer().getBlockModel(state);
            require(model != mc.getModelManager().getMissingModel(), "Missing block model: " + entry.getId());
            var quads = new java.util.ArrayList<>(model.getQuads(state,null,RandomSource.create(42)));
            for (var dir : Direction.values()) quads.addAll(model.getQuads(state,dir,RandomSource.create(42)));
            require(!quads.isEmpty(), "Empty block geometry: " + entry.getId());
            require(quads.stream().noneMatch(q -> q.getSprite().contents().name().getPath().equals("missingno")),
                    "Missing block texture: " + entry.getId());
        }
        for (var entry : com.moakiee.pigmeecraft.registry.PigmeeItems.ITEMS.getEntries()) {
            var model = mc.getItemRenderer().getModel(new ItemStack(entry.get()),mc.level,mc.player,0);
            require(model != mc.getModelManager().getMissingModel(), "Missing item model: " + entry.getId());
            require(!model.getParticleIcon().contents().name().getPath().equals("missingno"), "Missing item texture: " + entry.getId());
        }
    }
    private static void onServer(Runnable action){Minecraft.getInstance().getSingleplayerServer().execute(()->{try{action.run();}catch(Throwable failure){serverFailure=failure;}});}
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static void report(Minecraft mc,String message){System.out.println("PIGMEE_INDEPENDENCE_CLIENT_PROBE "+message);try{Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-independence-result.txt"),message);}catch(Exception failure){throw new RuntimeException(failure);}}
}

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

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/** Isolated real packet/UI probe; it never enters the release jar. */
@EventBusSubscriber(modid="pigmeecraft",value=Dist.CLIENT)
public final class PigmeeIndependenceClientProbe {
    private static final BlockPos BANK=new BlockPos(0,101,0), TANK=new BlockPos(2,101,0);
    private static int ticks,phase;
    private static boolean done;
    private static boolean worldQueued;
    private static volatile Throwable serverFailure;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(!Boolean.getBoolean("pigmee.independenceClientProbe")||done)return;
        var mc=Minecraft.getInstance();mc.options.pauseOnLostFocus=false;mc.gui.toastManager().clear();
        if (!worldQueued && mc.gui.overlay() == null && (mc.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen
                || mc.gui.screen() instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen)) {
            worldQueued = true;
            mc.options.renderDistance().set(4);
            var settings = new net.minecraft.world.level.LevelSettings("Pigmee port probe", GameType.SURVIVAL,
                    new net.minecraft.world.level.LevelSettings.DifficultySettings(net.minecraft.world.Difficulty.PEACEFUL, false, true),
                    true, net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("PigmeePort-" + System.currentTimeMillis(), settings,
                    new net.minecraft.world.level.levelgen.WorldOptions(0L, false, false),
                    access -> access.lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
                            .getOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).value().createWorldDimensions(), mc.gui.screen());
        }
        if(mc.player==null||mc.getSingleplayerServer()==null||++ticks%20!=0)return;
        try {
            require(ticks<1400,"Timeout phase "+phase);
            if(serverFailure!=null)throw new AssertionError("Server fixture",serverFailure);
            switch(phase){
                case 0 -> {
                    mc.getWindow().setWindowed(1000,800); mc.options.guiScale().set(3); mc.resizeGui();
                    onServer(()->setup(mc));
                }
                case 1 -> {
                    if(!(mc.level.getBlockEntity(TANK) instanceof PigmeeTankBlockEntity))return;
                    checkModels(mc,"pigmee_bank");checkModels(mc,"pigmee_tank");checkAllModels(mc);
                    Screenshot.grab(mc.gameDirectory,"pigmee-bank-and-tank-world.png",mc.gameRenderer.mainRenderTarget(),1,ignored->{});
                    open(mc,BANK);
                }
                case 2 -> {require(!menu(mc).isFluid(),"Expected item bank");click(mc,29,0,ContainerInput.QUICK_MOVE);}
                case 3 -> {
                    require(menu(mc).principalText().equals("64.000")&&menu(mc).availableText().equals("32"),"Shift deposit must immediately charge half");
                    click(mc,30,0,ContainerInput.QUICK_MOVE);
                }
                case 4 -> {
                    require(menu(mc).principalText().equals("100.000"),"Second stack must deposit directly");
                    click(mc,0,1,ContainerInput.PICKUP);
                }
                case 5 -> {
                    require(menu(mc).getCarried().getCount()==25,"Right click must withdraw 25 from the 50-item output");
                    double principal=new BigDecimal(menu(mc).principalText()).doubleValue();
                    require(principal>=50&&principal<50.1,"Expected about 50 principal after live-time withdrawal, got "+principal);
                    click(mc,2,0,ContainerInput.PICKUP);
                    mc.mouseHandler.onMove(mc.getWindow().handle(), 10, 10, 0, 0);
                }
                case 6 -> {require(menu(mc).getCarried().isEmpty(),"Withdrawn stack must move into inventory");click(mc,31,0,ContainerInput.QUICK_MOVE);}
                case 7 -> {
                    require(mc.player.getInventory().getItem(2).is(Items.GOLD_INGOT),"Other item type must be rejected");
                    Screenshot.grab(mc.gameDirectory,"pigmee-bank-partial.png",mc.gameRenderer.mainRenderTarget(),1,ignored->{});
                    onServer(()->{
                        var bank=(PigmeeBankBlockEntity)mc.getSingleplayerServer().overworld().getBlockEntity(BANK);
                        var tag=bank.saveWithoutMetadata(bank.getLevel().registryAccess());
                        tag.getCompoundOrEmpty("Ledger").putString("RateNumerator","4");
                        tag.getCompoundOrEmpty("Ledger").putString("RateDenominator","5");
                        tag.getCompoundOrEmpty("Ledger").putLong("Time",bank.getLevel().getGameTime());
                        bank.loadWithComponents(com.moakiee.pigmeecraft.util.PigmeeValueIo.input(tag,bank.getLevel().registryAccess()));
                        mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()).getInventory().setItem(0,new ItemStack(Items.DIAMOND,64));
                    });
                }
                case 8 -> {
                    require(menu(mc).returnRate()>=800_000,"Aged account rate must synchronize");
                    Screenshot.grab(mc.gameDirectory,"pigmee-bank-live.png",mc.gameRenderer.mainRenderTarget(),1,ignored->{});
                    click(mc,29,0,ContainerInput.QUICK_MOVE);
                }
                case 9 -> {
                    require(menu(mc).returnRate()>500_000&&menu(mc).returnRate()<800_000,"New deposit must lower the visible overall rate");
                    Screenshot.grab(mc.gameDirectory,"pigmee-bank-topup.png",mc.gameRenderer.mainRenderTarget(),1,ignored->{});
                    mc.player.closeContainer();
                }
                case 10 -> open(mc,TANK);
                case 11 -> {require(menu(mc).isFluid(),"Expected tank screen");click(mc,32,0,ContainerInput.QUICK_MOVE);}
                case 12 -> {
                    require(menu(mc).principalText().equals("1.000 B")&&mc.player.getInventory().getItem(3).is(Items.BUCKET),"Shift bucket must deposit one B");
                    click(mc,32,0,ContainerInput.QUICK_MOVE);
                }
                case 13 -> {
                    require(mc.player.getInventory().getItem(3).is(Items.BUCKET),"Insufficient fluid must not consume the empty bucket");
                    onServer(()->{
                        var tank=(PigmeeTankBlockEntity)mc.getSingleplayerServer().overworld().getBlockEntity(TANK);
                        require(tank.fill(new FluidStack(Fluids.WATER,Integer.MAX_VALUE),true)==8_191_000,"Pipe fill must stop at 8192 B");
                    });
                }
                case 14 -> {
                    require(menu(mc).principalText().equals("8192.000 B"),"Full tank capacity must sync without integer overflow");
                    click(mc,32,0,ContainerInput.QUICK_MOVE);
                }
                case 15 -> {
                    require(mc.player.getInventory().getItem(3).is(Items.WATER_BUCKET),"Shift empty bucket must withdraw");
                    double principal=Double.parseDouble(menu(mc).principalText().replace(" B",""));
                    require(principal>=8190&&principal<8190.1,"Taking one B at 50% must debit about two B principal");
                    require(menu(mc).snapshot().fluid().is(Fluids.WATER),"Fluid identity must synchronize");
                    mc.mouseHandler.onMove(mc.getWindow().handle(), 10, 10, 0, 0);
                }
                case 16 -> {
                    Screenshot.grab(mc.gameDirectory,"pigmee-tank-live.png",mc.gameRenderer.mainRenderTarget(),1,ignored->{});
                    mc.player.closeContainer();
                }
                case 17 -> {
                    if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()) open(mc,new BlockPos(-2,101,0));
                    else phase = 18;
                }
                case 18 -> {
                    require(mc.gui.screen() instanceof com.moakiee.pigmeecraft.client.machine.PigmeeSynthesisStationScreen,
                            "Synthesis station must open without relying on LT UI classes");
                    Screenshot.grab(mc.gameDirectory,"pigmee-independent-synthesis.png",mc.gameRenderer.mainRenderTarget(),1,ignored->{});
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
    private static PigmeeBankMenu menu(Minecraft mc){require(mc.gui.screen() instanceof PigmeeBankScreen,"Expected account screen, got "+mc.gui.screen());return ((PigmeeBankScreen)mc.gui.screen()).getMenu();}
    private static void click(Minecraft mc,int slot,int button,ContainerInput type){mc.gameMode.handleContainerInput(menu(mc).containerId,slot,button,type,mc.player);}
    private static void open(Minecraft mc,BlockPos pos){mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.NORTH,pos,false));}
    private static void setup(Minecraft mc){
        var server=mc.getSingleplayerServer();var player=server.getPlayerList().getPlayer(mc.player.getUUID());var level=player.level();
        require(player.getPersistentData().getBooleanOr("ae2lt.pigmee_fumo_gifted", false), "Real player login must execute the Pigmee gift handler");
        level.clockManager().setTotalTicks(level.dimensionType().defaultClock().orElseThrow(),6000);server.setWeatherParameters(6000,0,false,false);
        level.getGameRules().set(GameRules.ADVANCE_TIME,false,server);
        level.getGameRules().set(GameRules.SPAWN_MOBS,false,server);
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
        player.getInventory().setSelectedSlot(8);player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level,0.5,101,-2.5,Set.of(),0,16,false);
        require(level.recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id("pigmee_tank"))).isPresent(),"Tank recipe missing");
    }
    private static void checkModels(Minecraft mc, String name) {
        var block = name.equals("pigmee_bank") ? PigmeeBlocks.PIGMEE_BANK.get() : PigmeeBlocks.PIGMEE_TANK.get();
        checkBlock(block.defaultBlockState(), name);
    }

    private static void checkBlock(net.minecraft.world.level.block.state.BlockState state, String name) {
        if (state.getBlock() instanceof com.moakiee.pigmeecraft.block.FumoBlock) {
            var path = name.endsWith("flying_pigmee_fumo") ? "block/flying_pigmee/body" : "item/" + name.substring(name.indexOf(':') + 1);
            var geometry = com.moakiee.pigmeecraft.client.render.PigmeeModels.get(com.moakiee.pigmeecraft.client.render.PigmeeModels.key(path));
            require(geometry != null && !geometry.geometry().getAll().isEmpty(), "Missing doll geometry: " + name);
            return;
        }
        var quads = com.moakiee.pigmeecraft.client.render.PigmeeModels.block(state,
                net.minecraft.client.renderer.block.BlockAndTintGetter.EMPTY, BlockPos.ZERO);
        require(!quads.isEmpty(), "Empty block geometry: " + name);
        require(quads.stream().noneMatch(q -> q.materialInfo().sprite().contents().name().getPath().equals("missingno")), "Missing block texture: " + name);
    }

    private static void checkAllModels(Minecraft mc) {
        require(com.moakiee.pigmeecraft.client.render.RainbowPigmeeShader.isLoaded(), "Rainbow shader did not compile");
        for (var entry : PigmeeBlocks.BLOCKS.getEntries()) checkBlock(entry.get().defaultBlockState(), entry.getId().toString());
        for (var entry : com.moakiee.pigmeecraft.registry.PigmeeItems.ITEMS.getEntries()) {
            var renderState = new net.minecraft.client.renderer.item.ItemStackRenderState();
            mc.getItemModelResolver().updateForLiving(renderState, new ItemStack(entry.get()), net.minecraft.world.item.ItemDisplayContext.GUI, mc.player);
            require(!renderState.isEmpty(), "Missing item model: " + entry.getId());
            var material = renderState.pickParticleMaterial(RandomSource.create(42));
            require(material != null && !material.sprite().contents().name().getPath().equals("missingno"), "Missing item texture: " + entry.getId());
        }
    }
    private static void onServer(Runnable action){Minecraft.getInstance().getSingleplayerServer().execute(()->{try{action.run();}catch(Throwable failure){serverFailure=failure;}});}
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static void report(Minecraft mc,String message){System.out.println("PIGMEE_INDEPENDENCE_CLIENT_PROBE "+message);try{Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-independence-result.txt"),message);}catch(Exception failure){throw new RuntimeException(failure);}}
}

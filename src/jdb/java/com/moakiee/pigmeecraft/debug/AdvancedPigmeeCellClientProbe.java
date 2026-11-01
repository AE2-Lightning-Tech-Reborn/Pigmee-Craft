package com.moakiee.pigmeecraft.debug;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.menu.me.common.MEStorageMenu;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Items;
import java.nio.file.Files;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Real terminal packet/screen checks in an isolated world; never included in release jars. */
@EventBusSubscriber(modid="pigmeecraft", value=Dist.CLIENT)
public final class AdvancedPigmeeCellClientProbe {
    private static final BlockPos TERMINAL=new BlockPos(0,101,0), DRIVE=TERMINAL.east();
    private static int ticks, phase, firstReadTick;
    private static long firstCarrots;
    private static boolean done;
    private static volatile Throwable serverFailure;

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(!Boolean.getBoolean("pigmee.advancedCellClientProbe")||done)return;
        var mc=Minecraft.getInstance();mc.options.pauseOnLostFocus=false;mc.getToasts().clear();
        if(mc.player==null||mc.getSingleplayerServer()==null||++ticks%20!=0)return;
        try {
            require(ticks<1200,"timeout phase "+phase);
            if(serverFailure!=null)throw new AssertionError("server fixture",serverFailure);
            switch(phase) {
                case 0 -> {
                    mc.getWindow().setWindowed(1200,850);mc.options.guiScale().set(3);mc.resizeDisplay();
                    server(()->setup(mc));
                }
                case 1 -> {
                    if(!(mc.level.getBlockEntity(DRIVE) instanceof DriveBlockEntity))return;
                    var item=Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL.toStack();
                    var model=mc.getItemRenderer().getModel(item,mc.level,mc.player,0);
                    require(model!=mc.getModelManager().getMissingModel(),"item model exists");
                    require(!model.getParticleIcon().contents().name().getPath().equals("missingno"),"item texture exists");
                    require(!item.getHoverName().getString().contains("item.pigmeecraft"),"localized item name");
                    server(()->{
                        var drive=(DriveBlockEntity)mc.getSingleplayerServer().overworld().getBlockEntity(DRIVE);
                        require(drive.isPowered(),"powered drive");
                        var crafted=AdvancedPigmeeCellGameTests.craftedCell(mc.getSingleplayerServer().overworld());
                        var contents=appeng.api.storage.StorageCells.getCellInventory(crafted,null);
                        require(contents.getAvailableStacks().get(AEItemKey.of(Items.CARROT))==8,"crafted result has eight starter carrots");
                        contents.insert(AEItemKey.of(Items.DIAMOND),64,Actionable.MODULATE,IActionSource.ofMachine(drive));contents.persist();
                        drive.getInternalInventory().setItemDirect(0,crafted);
                    });
                }
                case 2 -> {
                    capture(mc,"advanced-cell-drive.png");
                    mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(
                            Vec3.atCenterOf(TERMINAL).add(0,0,-.5),Direction.NORTH,TERMINAL,false));
                }
                case 3 -> {
                    require(mc.player.containerMenu instanceof MEStorageMenu,"real terminal opened through client packet");
                    firstCarrots=amount(mc,Items.CARROT);
                    firstReadTick=ticks;
                    require(firstCarrots>0&&firstCarrots<8,"fresh crafted cell survives and terminal receives live feeding amounts");
                    require(amount(mc,Items.DIAMOND)==64,"terminal displays other items");
                    capture(mc,"advanced-cell-terminal-feeding.png");
                }
                case 4 -> {
                    // Client and server ticks are independent; await the actual update packet.
                    long current=amount(mc,Items.CARROT);
                    if(current==firstCarrots&&ticks-firstReadTick<80)return;
                    require(current>0&&current<firstCarrots&&amount(mc,Items.DIAMOND)==64,
                            "terminal updates after next meal without reopening or losing the cell");
                    server(()->{
                        var drive=(DriveBlockEntity)mc.getSingleplayerServer().overworld().getBlockEntity(DRIVE);
                        drive.getCellInventory(0).extract(AEItemKey.of(Items.CARROT),Long.MAX_VALUE,Actionable.MODULATE,IActionSource.ofMachine(drive));
                    });
                }
                case 5 -> { }
                case 6 -> {
                    require(amount(mc,Items.DIAMOND)==0&&amount(mc,Items.CARROT)==0,"terminal clears all destroyed contents live");
                    require(((DriveBlockEntity)mc.level.getBlockEntity(DRIVE)).getCellItem(0)==null,"client drive shows empty slot after death");
                    capture(mc,"advanced-cell-terminal-starved.png");
                    server(()->{
                        var drive=(DriveBlockEntity)mc.getSingleplayerServer().overworld().getBlockEntity(DRIVE);
                        drive.getInternalInventory().setItemDirect(0,AdvancedPigmeeCellGameTests.cell(64,128));
                        var player=mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        player.containerMenu.setCarried(new net.minecraft.world.item.ItemStack(Items.CARROT,64));
                    });
                }
                case 7 -> {
                    require(amount(mc,Items.DIAMOND)==128&&amount(mc,Items.CARROT)>0,"replacement cell mounted");
                    require(mc.player.containerMenu.getCarried().getCount()==64,"refill stack synced to cursor");
                    ((MEStorageMenu)mc.player.containerMenu).handleInteraction(-1,appeng.helpers.InventoryAction.PICKUP_OR_SET_DOWN);
                }
                case 8 -> { }
                case 9 -> {
                    require(mc.player.containerMenu.getCarried().isEmpty(),"terminal refill packet inserted all64");
                    require(amount(mc,Items.CARROT)==0&&amount(mc,Items.DIAMOND)==0,"overfeeding clears all terminal contents");
                    require(((DriveBlockEntity)mc.level.getBlockEntity(DRIVE)).getCellItem(0)==null,"overfed cell removed on client");
                    capture(mc,"advanced-cell-terminal-overfed.png");
                    mc.player.closeContainer();
                    server(()->{
                        var player=mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        player.getInventory().setItem(0,AdvancedPigmeeCellGameTests.craftedCell(player.serverLevel()));
                    });
                }
                case 10 -> {
                    var stack=mc.player.getInventory().getItem(0);
                    require(stack.is(Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL.get()),"client inventory receives advanced cell");
                    var lines=stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level),mc.player,TooltipFlag.NORMAL);
                    require(lines.stream().noneMatch(l->l.getString().contains("1%")),"old percentage tooltip removed");
                    require(lines.stream().anyMatch(l->l.getString().contains("64")),"food limit tooltip");
                    require(lines.stream().anyMatch(l->l.getString().contains("256")),"capacity and type tooltip");
                    // Render the real inventory tooltip at a fixed hover point even if the OS window loses focus.
                    mc.setScreen(new InventoryScreen(mc.player) {
                        @Override public void render(net.minecraft.client.gui.GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {
                            super.render(graphics,leftPos+17,topPos+151,partialTick);
                        }
                    });
                }
                case 11 -> {
                    double scale=mc.getWindow().getGuiScale();
                    double x=(mc.getWindow().getGuiScaledWidth()-176)/2.0+17;
                    double y=(mc.getWindow().getGuiScaledHeight()-166)/2.0+151;
                    org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(),x*scale,y*scale);
                }
                case 12 -> capture(mc,"advanced-cell-tooltip.png");
                case 13 -> {
                    report(mc,"PASS: crafted cell starts with eight carrots; real terminal open/refill packets; fixed food decrease; starvation and overfeeding clear contents/drive slot; localized fixed-rate/cap tooltip and item/drive rendering.");
                    done=true;mc.stop();
                }
            }
            phase++;
        } catch(Throwable failure) {
            failure.printStackTrace();report(mc,"FAIL phase="+phase+": "+failure);done=true;mc.stop();
        }
    }
    private static void setup(Minecraft mc) {
        var player=mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());var level=player.serverLevel();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,level.getServer());level.setDayTime(1000);
        for(int x=-3;x<=3;x++)for(int z=-4;z<=3;z++) {
            level.setBlockAndUpdate(new BlockPos(x,100,z),Blocks.QUARTZ_BLOCK.defaultBlockState());
            for(int y=101;y<=104;y++)level.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
        }
        level.setBlockAndUpdate(TERMINAL.south(),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        level.setBlockAndUpdate(DRIVE,AEBlocks.DRIVE.block().defaultBlockState());
        PartHelper.setPart(level,TERMINAL,null,player,AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
        PartHelper.setPart(level,TERMINAL,Direction.NORTH,player,AEParts.TERMINAL.get());
        player.getInventory().clearContent();player.getInventory().selected=8;player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level,.5,101,-2.5,Set.of(),0,15);
    }
    private static long amount(Minecraft mc,net.minecraft.world.item.Item item) {
        var menu=(MEStorageMenu)mc.player.containerMenu;
        return menu.getClientRepo().getAllEntries().stream().filter(e->e.getWhat().equals(AEItemKey.of(item))).mapToLong(e->e.getStoredAmount()).sum();
    }
    private static void server(Runnable action) { Minecraft.getInstance().getSingleplayerServer().execute(()->{try{action.run();}catch(Throwable t){serverFailure=t;}}); }
    private static void capture(Minecraft mc,String name) { Screenshot.grab(mc.gameDirectory,name,mc.getMainRenderTarget(),ignored->{}); }
    private static void require(boolean condition,String message) { if(!condition)throw new AssertionError(message); }
    private static void report(Minecraft mc,String message) {
        System.out.println("ADVANCED_PIGMEE_CELL_CLIENT "+message);
        try{Files.writeString(mc.gameDirectory.toPath().resolve("advanced-cell-result.txt"),message);}catch(Exception e){throw new RuntimeException(e);}
    }
}

package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.productivebees.PigBeeIntegration;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import cy.jdkdigital.productivebees.common.entity.bee.ConfigurableBee;
import cy.jdkdigital.productivebees.init.ModBlocks;
import cy.jdkdigital.productivebees.init.ModEntities;
import cy.jdkdigital.productivebees.setup.BeeReloadListener;
import cy.jdkdigital.productivebees.util.BeeHelper;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigBeeGameTests {
    private static final BlockPos POS = new BlockPos(2,2,2);

    private static ConfigurableBee bee(GameTestHelper h) {
        var bee = ModEntities.CONFIGURABLE_BEE.get().create(h.getLevel());
        h.assertTrue(bee != null, "PB configurable bee missing");
        bee.setBeeType(PigBeeIntegration.BEE_TYPE.toString());
        bee.setDefaultAttributes();
        return bee;
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void feedOrdinaryBeeExactlyOnePigmee(GameTestHelper h) {
        h.assertTrue(BeeReloadListener.INSTANCE.getData(PigBeeIntegration.BEE_TYPE) != null, "Pigbee data must load");
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"PigBeeQA"));
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND,PigmeeFumos.PIGMEE_FUMO_ITEM.toStack(3));
        var original=h.spawn(EntityType.BEE,POS);
        original.setNoAi(true);
        var event=new PlayerInteractEvent.EntityInteract(player,InteractionHand.MAIN_HAND,original);
        NeoForge.EVENT_BUS.post(event);
        h.assertTrue(event.isCanceled() && original.isRemoved(), "PB right-click conversion must replace the original bee");
        h.assertTrue(player.getMainHandItem().getCount()==2,"exactly one ordinary Pigmee must be consumed");
        var transformed=h.getLevel().getEntitiesOfClass(ConfigurableBee.class,new AABB(h.absolutePos(POS)).inflate(2),
                b->PigBeeIntegration.BEE_TYPE.equals(b.getBeeType()));
        h.assertTrue(transformed.size()==1,"must spawn exactly one Pigbee");
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void coreIsAFlowerOnlyThroughAFeedingSlab(GameTestHelper h) {
        var bee=bee(h);
        h.setBlock(POS,ModBlocks.FEEDER.get());
        var handler=h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,h.absolutePos(POS),null);
        h.assertTrue(handler!=null,"feeder must expose inventory");
        h.assertTrue(handler.insertItem(0,PigmeeItems.PIGMEE_CORE.toStack(),false).isEmpty(),"feeder accepts core");
        h.assertTrue(bee.isFlowerValid(h.absolutePos(POS)),"Pigmee core in feeder is a valid flower");
        h.assertTrue(!bee.isFlowerBlock(Blocks.DANDELION.defaultBlockState()),"ordinary flowers are not Pigbee flowers");
        h.assertTrue(!bee.isFlowerItem(PigmeeFumos.PIGMEE_FUMO_ITEM.toStack()),"Pigmee is conversion food, not pollen source");
        h.assertTrue(handler.getStackInSlot(0).getCount()==1,"flower checks must not consume core");
        h.setBlock(POS,Blocks.AIR);
        h.setBlock(POS,ModBlocks.FEEDER.get());
        handler=h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,h.absolutePos(POS),null);
        handler.insertItem(0,new ItemStack(Items.CARROT),false);
        h.assertTrue(!bee.isFlowerValid(h.absolutePos(POS)),"unrelated feeder items must be rejected");
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=1200)
    public static void beePollinatesCoreWithoutConsumingIt(GameTestHelper h) {
        h.getLevel().setDayTime(6000);
        h.getLevel().setWeatherParameters(6000,0,false,false);
        // Keep random wandering inside flower-search range while using the real flight/pollination AI.
        for (int x=0;x<=4;x++) for (int y=0;y<=5;y++) for (int z=0;z<=4;z++) {
            if (x==0 || x==4 || y==0 || y==5 || z==0 || z==4)
                h.setBlock(new BlockPos(x,y,z),Blocks.GLASS);
        }
        h.setBlock(POS.below(),Blocks.SMOOTH_STONE);
        h.setBlock(POS,ModBlocks.FEEDER.get());
        var handler=h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,h.absolutePos(POS),null);
        handler.insertItem(0,PigmeeItems.PIGMEE_CORE.toStack(),false);
        var bee=bee(h);
        var center=h.absolutePos(POS).getCenter();
        bee.moveTo(center.x,center.y+0.7,center.z,0,0);
        bee.setPersistenceRequired();
        h.getLevel().addFreshEntity(bee);
        h.succeedWhen(()->{
            h.assertTrue(bee.hasNectar(),"bee must finish an actual AI pollination cycle; position="
                    +bee.position()+", flower="+bee.getSavedFlowerPos()+", alive="+bee.isAlive());
            h.assertTrue(handler.getStackInSlot(0).is(PigmeeItems.PIGMEE_CORE.get())
                    && handler.getStackInSlot(0).getCount()==1,"pollination preserves the core");
        });
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    @SuppressWarnings("unchecked")
    public static void beeTypeSurvivesSaveAndExposesLowChanceCombAndCentrifuge(GameTestHelper h) throws Exception {
        var original=bee(h);
        var tag=new CompoundTag();original.save(tag);
        var restored=EntityType.loadEntityRecursive(tag,h.getLevel(),e->e);
        h.assertTrue(restored instanceof ConfigurableBee b && PigBeeIntegration.BEE_TYPE.equals(b.getBeeType()),"saved bee type must survive");
        h.assertTrue(original.getNBTData().getBoolean("createComb"),"Pigbee must register its configurable comb");
        h.assertTrue(original.isFood(PigmeeItems.HONEY_GLAZED_CARROT.toStack()),"Pigbee must breed with honey-glazed carrot");
        h.assertTrue(!original.isFood(new ItemStack(Items.DANDELION)),"ordinary flowers must not breed Pigbee");
        var comb = PigBeeIntegration.createCombStack();
        var produceHolder = h.getLevel().getRecipeManager().byKey(PigmeeCraft.id("bee_produce/pig_bee")).orElseThrow();
        var produceOutputs = (Map<ItemStack, ?>) produceHolder.value().getClass().getMethod("getRecipeOutputs").invoke(produceHolder.value());
        h.assertTrue(produceOutputs.size() == 1,"Pigbee hive recipe must output only its comb");
        var combEntry = produceOutputs.entrySet().iterator().next();
        h.assertTrue(ItemStack.isSameItemSameComponents(combEntry.getKey(), comb),"hive output must match Pigbee comb");
        float combChance = (float) combEntry.getValue().getClass().getMethod("chance").invoke(combEntry.getValue());
        h.assertTrue(Math.abs(combChance - 0.02F) < 0.001F,"comb chance must stay very low (2%), got " + combChance);
        original.internalSetHasNectar(true);
        int produced = 0;
        for (int i = 0; i < 1000; i++) {
            var drops = BeeHelper.getBeeProduce(h.getLevel(), original, false, 1);
            for (var drop : drops) {
                h.assertTrue(ItemStack.isSameItemSameComponents(drop, comb), "hive drop must be Pigbee comb");
                produced += drop.getCount();
            }
        }
        h.assertTrue(produced > 0 && produced < 80, "low-chance produce should occasionally emit combs, got " + produced + "/1000");
        var centHolder = h.getLevel().getRecipeManager().byKey(PigmeeCraft.id("centrifuge/honeycomb_pig_bee")).orElseThrow();
        var centRecipe = (Recipe<RecipeInput>) centHolder.value();
        var centInput = new RecipeInput() {
            @Override public ItemStack getItem(int index) { return index == 1 ? comb : ItemStack.EMPTY; }
            @Override public int size() { return 2; }
        };
        h.assertTrue(centRecipe.matches(centInput, h.getLevel()),"centrifuge must match Pigbee comb");
        var fluid = (FluidStack) centRecipe.getClass().getMethod("getFluidOutputs").invoke(centRecipe);
        h.assertTrue(fluid.getAmount() == 10,"centrifuge must output 10mB honey");
        var outputs = (Map<ItemStack, ?>) centRecipe.getClass().getMethod("getRecipeOutputs").invoke(centRecipe);
        h.assertTrue(outputs.keySet().stream().anyMatch(s -> s.is(Items.CARROT)),"centrifuge must include carrot");
        h.assertTrue(outputs.keySet().stream().anyMatch(s -> s.is(Items.PINK_WOOL)),"centrifuge must include pink wool");
        h.assertTrue(outputs.keySet().stream().anyMatch(s -> s.is(PigmeeItems.DYE_BASE.get())),"centrifuge must include dye base");
        h.assertTrue(outputs.keySet().stream().anyMatch(s -> s.is(PigmeeItems.HONEY_GLAZED_CARROT.get())),"centrifuge must include honey-glazed carrot");
        h.assertTrue(outputs.keySet().stream().anyMatch(s -> s.is(PigmeeFumos.PIGMEE_FUMO_ITEM.get())),"centrifuge must include rare Pigmee bonus");
        h.succeed();
    }
}

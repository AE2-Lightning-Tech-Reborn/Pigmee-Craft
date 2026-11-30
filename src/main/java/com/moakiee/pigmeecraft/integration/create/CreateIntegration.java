package com.moakiee.pigmeecraft.integration.create;

import com.moakiee.pigmeecraft.PigmeeCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Only loaded after checking that Create is installed. */
public final class CreateIntegration {
    private static final DeferredRegister<net.minecraft.world.level.block.Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, PigmeeCraft.MODID);
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, PigmeeCraft.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PigmeeCraft.MODID);
    public static final RegistryObject<RunningWheelBlock> RUNNING_WHEEL =
            BLOCKS.register("pigmee_running_wheel", RunningWheelBlock::new);
    public static final RegistryObject<BlockItem> RUNNING_WHEEL_ITEM =
            ITEMS.register("pigmee_running_wheel", () -> new RunningWheelItem(RUNNING_WHEEL.get(), new Item.Properties()));
    public static final RegistryObject< BlockEntityType<RunningWheelBlockEntity>> RUNNING_WHEEL_ENTITY =
            ENTITIES.register("pigmee_running_wheel", () -> BlockEntityType.Builder.of(
                    RunningWheelBlockEntity::new, RUNNING_WHEEL.get()).build(null));

    private CreateIntegration() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
    }
}

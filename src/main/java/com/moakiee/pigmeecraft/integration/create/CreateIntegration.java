package com.moakiee.pigmeecraft.integration.create;

import com.moakiee.pigmeecraft.PigmeeCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Only loaded after checking that Create is installed. */
public final class CreateIntegration {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PigmeeCraft.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PigmeeCraft.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PigmeeCraft.MODID);
    public static final DeferredBlock<RunningWheelBlock> RUNNING_WHEEL =
            BLOCKS.register("pigmee_running_wheel", RunningWheelBlock::new);
    public static final DeferredItem<BlockItem> RUNNING_WHEEL_ITEM =
            ITEMS.register("pigmee_running_wheel", () -> new RunningWheelItem(RUNNING_WHEEL.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RunningWheelBlockEntity>> RUNNING_WHEEL_ENTITY =
            ENTITIES.register("pigmee_running_wheel", () -> BlockEntityType.Builder.of(
                    RunningWheelBlockEntity::new, RUNNING_WHEEL.get()).build(null));

    private CreateIntegration() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
    }
}

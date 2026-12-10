package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_observation")
@PrefixGameTestTemplate(false)
public final class PigmeeObservationGameTests {
    @GameTest(template = "empty", timeoutTicks = 70)
    public static void paginatedEntitiesDropsAndEnvironment(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var owner = UUID.randomUUID();
        var actor = PigmeeCommandGameTests.actor(h, owner, 40008); actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
        for (int i = 0; i < 18; i++) {
            var item = new ItemEntity(h.getLevel(), actor.getX() + 1, actor.getY(), actor.getZ(), new ItemStack(Items.EMERALD));
            item.setUUID(new UUID(1, i + 1)); item.setNoGravity(true); item.setPickUpDelay(32767); h.getLevel().addFreshEntity(item);
        }
        h.runAtTickTime(3, () -> {
            var request = PigmeeCommandGameTests.request(manager.commands(), "pigmee.observe", actor.getUUID());
            var first = manager.commands().execute(owner, request);
            h.assertTrue(PigmeeCommandGameTests.status(first).equals("COMPLETED"), "observation available without control lease");
            h.assertTrue(first.getAsJsonArray("blocks").size() == 32 && first.get("next_offset").getAsInt() == 32, "bounded block page");
            h.assertTrue(first.getAsJsonArray("entities").size() == 16 && first.get("next_entity_offset").getAsInt() == 16, "bounded entity page");
            h.assertTrue(first.getAsJsonArray("inventory").get(0).getAsJsonObject().get("count").getAsInt() == 7, "inventory belongs to actor");
            h.assertTrue(first.getAsJsonObject("environment").has("biome") && first.getAsJsonObject("environment").has("block_light"), "authoritative environment present");
            request.addProperty("entity_offset", 16); request.addProperty("offset", 32);
            var second = manager.commands().execute(owner, request);
            h.assertTrue(second.getAsJsonArray("entities").size() == 2 && !second.has("next_entity_offset"), "second page finishes eighteen drops");
            var drop = second.getAsJsonArray("entities").get(0).getAsJsonObject();
            h.assertTrue(drop.get("entity_id").getAsString().equals(new UUID(1, 17).toString()) && drop.getAsJsonObject("item").get("item").getAsString().equals("minecraft:emerald"), "stable UUID ordering and actual dropped stack");
            h.assertTrue(PigmeeCommandGameTests.status(manager.commands().execute(UUID.randomUUID(), request)).equals("NO_CONTROL"), "foreign observer refused");
            for (var entity : h.getLevel().getEntities(actor, actor.getBoundingBox().inflate(3))) if (entity instanceof ItemEntity) entity.discard();
            manager.deactivate(actor.getUUID()); h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void nativeBlockNbtRedstoneAndTargetValidation(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var owner = UUID.randomUUID();
        var actor = PigmeeCommandGameTests.actor(h, owner, 40200); var pos = actor.blockPosition().east(2);
        h.getLevel().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) h.getLevel().getBlockEntity(pos); chest.setItem(0, new ItemStack(Items.DIAMOND, 7));
        h.getLevel().setBlockAndUpdate(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        var request = block(manager.commands(), actor, pos); var result = manager.commands().execute(owner, request);
        h.assertTrue(PigmeeCommandGameTests.status(result).equals("COMPLETED") && result.getAsJsonObject("target").get("powered").getAsBoolean(), "native redstone observed");
        h.assertTrue(result.getAsJsonObject("nbt").has("Items") && chest.getItem(0).getCount() == 7, "native NBT read does not modify real inventory");
        request.addProperty("dimension", "minecraft:the_nether");
        h.assertTrue(PigmeeCommandGameTests.status(manager.commands().execute(owner, request)).equals("WRONG_DIMENSION"), "dimension checked before coordinates");
        request.addProperty("dimension", actor.level().dimension().location().toString()); request.addProperty("x", pos.getX() + .5);
        h.assertTrue(PigmeeCommandGameTests.status(manager.commands().execute(owner, request)).equals("INVALID_REQUEST"), "fractional target refused");
        request.addProperty("x", 29_999_000); var chunks = h.getLevel().getChunkSource().getLoadedChunksCount();
        h.assertTrue(PigmeeCommandGameTests.status(manager.commands().execute(owner, request)).equals("OUT_OF_REACH") && h.getLevel().getChunkSource().getLoadedChunksCount() == chunks, "distant read never loads a chunk");
        manager.deactivate(actor.getUUID()); h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void entityIdentityAndStructuredNbtBudget(GameTestHelper h) {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var owner = UUID.randomUUID();
        var actor = PigmeeCommandGameTests.actor(h, owner, 40408); var cow = EntityType.COW.create(h.getLevel());
        cow.moveTo(actor.getX() + 2, actor.getY(), actor.getZ()); cow.setNoGravity(true); h.getLevel().addFreshEntity(cow);
        h.runAtTickTime(3, () -> {
            var request = PigmeeCommandGameTests.request(manager.commands(), "pigmee.inspect", actor.getUUID());
            request.addProperty("dimension", actor.level().dimension().location().toString()); request.addProperty("kind", "entity"); request.addProperty("entity_id", cow.getUUID().toString());
            var result = manager.commands().execute(owner, request);
            h.assertTrue(PigmeeCommandGameTests.status(result).equals("COMPLETED") && result.getAsJsonObject("target").get("entity_id").getAsString().equals(cow.getUUID().toString()) && result.has("nbt"), "entity snapshot uses stable identity and native data");
            var data = new CompoundTag(); data.putString("huge", "\\\"".repeat(40000)); data.putIntArray("array", new int[4096]);
            var current = data; for (int i = 0; i < 20; i++) { var next = new CompoundTag(); current.put("child", next); current = next; }
            var bounded = new JsonObject(); PigmeeWorldObservation.addNbt(bounded, data);
            h.assertTrue(bounded.get("nbt_truncated").getAsBoolean() && bounded.toString().length() < 8192, "escaped strings arrays and deep compounds remain bounded and report truncation");
            cow.discard(); h.assertTrue(PigmeeCommandGameTests.status(manager.commands().execute(owner, request)).equals("TARGET_CHANGED"), "removed entity is not silently retargeted");
            manager.deactivate(actor.getUUID()); h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 30)
    public static void discoveryPagesDescribeParameterContracts(GameTestHelper h) {
        var dispatcher = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()).commands(); var owner = UUID.randomUUID();
        var request = PigmeeCommandGameTests.request(dispatcher, "capabilities", null); int count = 0;
        while (true) {
            var response = dispatcher.execute(owner, request); h.assertTrue(PigmeeCommandGameTests.status(response).equals("COMPLETED"), "bounded capability page");
            var descriptions = response.getAsJsonArray("operation_descriptions"); h.assertTrue(descriptions.size() <= 16, "at most sixteen operation descriptions");
            for (var entry : descriptions) { var description = entry.getAsJsonObject(); h.assertTrue(description.has("parameters") && description.has("resource_requirements") && description.has("permission") && description.has("verification_fields"), "contract fields present"); count++; }
            if (!response.has("next_offset")) { h.assertTrue(count == response.getAsJsonArray("supported_operations").size(), "every advertised operation described"); break; }
            request.add("offset", response.get("next_offset"));
        }
        h.succeed();
    }

    static JsonObject block(PigmeeCommandDispatcher dispatcher, PigmeeServerPlayer actor, BlockPos pos) {
        var request = PigmeeCommandGameTests.request(dispatcher, "pigmee.inspect", actor.getUUID()); request.addProperty("dimension", actor.level().dimension().location().toString());
        request.addProperty("kind", "block"); request.addProperty("x", pos.getX()); request.addProperty("y", pos.getY()); request.addProperty("z", pos.getZ()); return request;
    }
}

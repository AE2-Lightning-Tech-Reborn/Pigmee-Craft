package com.moakiee.pigmeecraft.gametest;

import com.google.gson.Gson;
import com.moakiee.pigmeecraft.PigmeeCraft;
import java.io.InputStreamReader;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Registers the selected development tests through Minecraft's function test registry. */
@EventBusSubscriber(modid = PigmeeCraft.MODID)
public final class PigmeeGameTests {
    private record Spec(String owner, String method, String id, String structure, int timeout, int setup,
            boolean required, boolean sky, int attempts, int successes, int rotation) {}
    private record Test(Spec spec, Consumer<GameTestHelper> function) {}
    private static final List<Spec> SPECS = loadSpecs();
    private static final List<Test> TESTS = bindTests();
    private PigmeeGameTests() {}

    private static List<Spec> loadSpecs() {
        var stream = PigmeeGameTests.class.getResourceAsStream("/pigmee-tests.json");
        if (stream == null) throw new IllegalStateException("Missing development test descriptors");
        try (var reader = new InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)) {
            return List.of(new Gson().fromJson(reader, Spec[].class));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot read development test descriptors", e);
        }
    }

    private static void allStructuresLoad(GameTestHelper helper) {
        var structures = helper.getLevel().getStructureTemplateManager();
        for (var spec : SPECS) {
            helper.assertTrue(structures.get(Identifier.parse(spec.structure())).isPresent(),
                    spec.id() + " cannot load " + spec.structure());
        }
        helper.succeed();
    }

    private static List<Test> bindTests() {
        var tests = new ArrayList<Test>();
        try {
            for (var spec : SPECS) {
                if (spec.owner().endsWith("$Ae2") && !com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()) continue;
                Class<?> owner;
                try { owner = Class.forName(spec.owner(), false, PigmeeGameTests.class.getClassLoader()); }
                catch (ClassNotFoundException excluded) { continue; }
                var method = owner.getDeclaredMethod(spec.method(), GameTestHelper.class);
                method.setAccessible(true);
                tests.add(new Test(spec, helper -> {
                    try { method.invoke(Modifier.isStatic(method.getModifiers()) ? null : owner.getDeclaredConstructor().newInstance(), helper); }
                    catch (InvocationTargetException failure) {
                        if (failure.getCause() instanceof RuntimeException exception) throw exception;
                        if (failure.getCause() instanceof Error error) throw error;
                        throw new IllegalStateException(failure.getCause());
                    } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
                }));
            }
        } catch (Exception failure) { throw new IllegalStateException("Cannot load development tests", failure); }
        return List.copyOf(tests);
    }

    @SubscribeEvent public static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> {
            for (var test : TESTS) helper.register(PigmeeCraft.id(test.spec().id()), test.function());
        });
    }

    @SubscribeEvent public static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PigmeeCraft.id("default"), new TestEnvironmentDefinition.AllOf());
        var reload = event.registerEnvironment(PigmeeCraft.id("harvest_reload"));
        var dimensionEnvironment = event.registerEnvironment(PigmeeCraft.id("dimension_environment"));
        for (var test : TESTS) {
            var spec = test.spec();
            var testEnv = spec.owner().endsWith(".CrystalHarvestReloadGameTests") ? reload
                    : spec.method().equals("pigmeeDimensionCountsAsClearDaytimeDuringOverworldNightStorm") ? dimensionEnvironment
                            : environment;
            var data = new TestData<>(testEnv,
                    Level.OVERWORLD, Identifier.parse(spec.structure()), spec.timeout(), spec.setup(), spec.required(),
                    Rotation.values()[Math.floorMod(spec.rotation(), 4)], false, spec.attempts(), spec.successes(), spec.sky(), 0);
            event.registerTest(PigmeeCraft.id(spec.id()), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, PigmeeCraft.id(spec.id())), data));
        }
    }
}

package com.moakiee.pigmeecraft.workstation;

import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_mcp")
@PrefixGameTestTemplate(false)
public final class PigmeeMcpGameTests {
    static String python(Path repo) {
        String override = System.getenv("PIGMEE_MCP_PYTHON");
        if (override != null && !override.isBlank()) return override;
        String binary = java.io.File.separatorChar == '\\' ? "Scripts/python.exe" : "bin/python";
        for (String env : new String[]{"tools/pigmee-mcp/.venv", "build/pigmee-mcp-env"}) {
            Path interpreter = repo.resolve(env).resolve(binary);
            if (java.nio.file.Files.isRegularFile(interpreter)) return interpreter.toString();
        }
        throw new IllegalStateException("Run python tools/pigmee-mcp/setup_mcp.py or set PIGMEE_MCP_PYTHON");
    }

    @GameTest(template = "empty", timeoutTicks = 1000000)
    public static void standardMcpControlsRealActorWithoutClient(GameTestHelper h) throws Exception {
        var manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); var owner = UUID.randomUUID();
        var actor = PigmeeCommandGameTests.actor(h, owner, 30400); actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
        h.getLevel().setChunkForced(actor.chunkPosition().x, actor.chunkPosition().z, true);
        String token = "mcp-fixture-" + UUID.randomUUID();
        var endpoint = new PigmeeHttpEndpoint(0, Map.of(token, owner), manager.commandQueue()::submit);
        Path repo = Path.of(System.getProperty("pigmeecraft.pigmeeRepo"));
        var builder = new ProcessBuilder(python(repo), repo.resolve("tools/pigmee-mcp/tests/live_probe.py").toString());
        builder.redirectErrorStream(true); builder.environment().put("PIGMEE_GATEWAY_URL", "http://127.0.0.1:" + endpoint.port() + "/v1/command");
        builder.environment().put("PIGMEE_GATEWAY_TOKEN", token); builder.environment().put("PIGMEE_LIVE_ACTOR", actor.getUUID().toString());
        Process process;
        try { process = builder.start(); } catch (Exception failed) { endpoint.close(); h.getLevel().setChunkForced(actor.chunkPosition().x, actor.chunkPosition().z, false); throw failed; }
        var output = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            try { return new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8); }
            catch (java.io.IOException failed) { throw new java.io.UncheckedIOException(failed); }
        }).thenCombine(process.onExit(), (report, ended) -> report);
        poll(h, manager, actor, endpoint, process, output, System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(60));
    }
    private static void poll(GameTestHelper h, PigmeeActorManager manager, PigmeeServerPlayer actor, PigmeeHttpEndpoint endpoint,
            Process process, java.util.concurrent.CompletableFuture<String> output, long deadline) {
        h.runAfterDelay(100, () -> {
            if (!output.isDone() && System.nanoTime() < deadline) { poll(h, manager, actor, endpoint, process, output, deadline); return; }
            try {
                h.assertTrue(output.isDone(), "bounded MCP subprocess completes"); String report = output.join();
                System.out.println(report);
                h.assertTrue(process.exitValue() == 0 && report.contains("PIGMEE_LIVE_MCP_PASS"), "standard MCP session passes: " + report.substring(Math.max(0, report.length() - 800)));
                var body = manager.active(actor.getUUID()); if (body == null) body = manager.activate(actor.getUUID());
                int diamonds = 0; for (int i = 0; i < 36; i++) if (body.getInventory().getItem(i).is(Items.DIAMOND)) diamonds += body.getInventory().getItem(i).getCount();
                for (var entity : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, body.getBoundingBox().inflate(10))) if (entity.getItem().is(Items.DIAMOND)) diamonds += entity.getItem().getCount();
                h.assertTrue(diamonds == 7 && !manager.commands().controlsActor(body.getUUID()), "MCP spent one authoritative stack and released control; diamonds=" + diamonds);
                System.out.println("PIGMEE_LIVE_MCP_PASS: native world resources and lease verified"); manager.deactivate(actor.getUUID()); h.succeed();
            } finally { process.descendants().forEach(ProcessHandle::destroyForcibly); process.destroyForcibly(); endpoint.close(); manager.deactivate(actor.getUUID()); h.getLevel().setChunkForced(actor.chunkPosition().x, actor.chunkPosition().z, false); }
        });
    }
}

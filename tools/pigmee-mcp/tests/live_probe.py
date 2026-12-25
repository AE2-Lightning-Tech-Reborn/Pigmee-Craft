"""Exercise the standard MCP transport against a disposable running GameTest world."""
import asyncio
import json
import os
from pathlib import Path
from urllib.parse import urlsplit
import sys
import uuid
from mcp import ClientSession, StdioServerParameters
from mcp.client.stdio import stdio_client


async def run():
    server_script = Path(__file__).resolve().parent.parent / "server.py"
    sys.path.insert(0, str(server_script.parent))
    from setup_mcp import check
    await check(Path(sys.executable), os.environ["PIGMEE_GATEWAY_URL"], os.environ["PIGMEE_GATEWAY_TOKEN"])
    port = urlsplit(os.environ["PIGMEE_GATEWAY_URL"]).port
    demo = await asyncio.create_subprocess_exec(sys.executable, str(server_script.parent / "http_example.py"),
                                                "--port", str(port), stdout=asyncio.subprocess.PIPE)
    output, _ = await demo.communicate()
    assert demo.returncode == 0 and os.environ["PIGMEE_LIVE_ACTOR"].encode() in output, output
    demo = await asyncio.create_subprocess_exec(sys.executable, str(server_script.parent / "http_example.py"),
                                                "--port", str(port), "--actor", os.environ["PIGMEE_LIVE_ACTOR"],
                                                stdout=asyncio.subprocess.PIPE)
    output, _ = await demo.communicate()
    assert demo.returncode == 0 and b"Wait completed" in output, output
    parameters = StdioServerParameters(command=sys.executable, args=[str(server_script)], env=dict(os.environ))
    async with stdio_client(parameters) as (read, write):
        async with ClientSession(read, write) as session:
            await session.initialize()

            async def call(name, request=None):
                response = await session.call_tool(name, {} if request is None else {"request": request})
                assert not response.isError, response
                result = response.structuredContent
                if result is None:
                    result = json.loads(response.content[0].text)
                return result

            capabilities = await call("pigmee.capabilities")
            assert capabilities["status"] == "COMPLETED", capabilities
            actor = os.environ["PIGMEE_LIVE_ACTOR"]
            root = {"server_id": capabilities["server_id"], "actor_id": actor}
            lease = await call("pigmee.acquire", dict(root, request_id=str(uuid.uuid4())))
            assert lease["status"] == "COMPLETED", lease
            control = dict(root, session_id=lease["session_id"], generation=lease["generation"])

            async def ensure_control():
                renewed = await call("pigmee.heartbeat", dict(control, request_id=str(uuid.uuid4())))
                if renewed["status"] == "STALE_SESSION":
                    acquired = await call("pigmee.acquire", dict(root, request_id=str(uuid.uuid4())))
                    assert acquired["status"] == "COMPLETED", acquired
                    control.update(session_id=acquired["session_id"], generation=acquired["generation"])
                else:
                    assert renewed["status"] == "COMPLETED", renewed

            state = await call("pigmee.status", control)
            assert state["status"] == "COMPLETED" and state["variant"] == "NORMAL" and state["state"] == "ACTIVE", state
            assert state["loading"]["active"] and "abilities" in state and state["control"] == "AI", state
            observed = await call("pigmee.observe", control)
            assert observed["status"] == "COMPLETED" and observed["inventory"][0]["count"] == 7, observed
            assert "entities" in observed and "environment" in observed and "supported_operations" in observed, observed
            described = await call("pigmee.inspect", dict(control, dimension=observed["dimension"], kind="entity", entity_id=actor))
            assert described["status"] == "COMPLETED" and described["target"]["entity_id"] == actor and "nbt" in described, described
            recipe = await call("recipes.inspect", dict(control, recipe_id="minecraft:glass"))
            assert recipe["status"] == "COMPLETED" and len(recipe["recipe_hash"]) == 64 and recipe["codec_available"], recipe
            assert "recipe_codec" in recipe and recipe["machine_conditions"]["source"] == "runtime_native_recipe_serializer", recipe
            await ensure_control()
            waiting = await call("pigmee.wait", dict(control, request_id=str(uuid.uuid4()), ticks=1))
            assert waiting["status"] == "ACCEPTED", waiting
            for _ in range(20):
                finished = await call("pigmee.task_status", dict(control, task_id=waiting["task_id"]))
                if finished["status"] != "RUNNING":
                    break
                await asyncio.sleep(.01)
            assert finished["status"] == "COMPLETED" and finished["kind"] == "WAIT", finished
            await ensure_control()
            drop = dict(control, request_id=str(uuid.uuid4()), action=11, yaw=0, pitch=0)
            first = await call("pigmee.interact", drop)
            second = await call("pigmee.interact", drop)
            assert first["status"] == "COMPLETED" and first == second, (first, second)
            receipt = await call("pigmee.receipt", {"server_id": root["server_id"], "original_request_id": drop["request_id"]})
            assert receipt == first, receipt
            released = await call("pigmee.release", dict(control, request_id=str(uuid.uuid4())))
            assert released["status"] in {"COMPLETED", "STALE_SESSION"}, released
            print("PIGMEE_LIVE_MCP_PASS: real observe/inspect/runtime-recipe/wait/task/action/duplicate/receipt/release", flush=True)


if __name__ == "__main__":
    asyncio.run(run())

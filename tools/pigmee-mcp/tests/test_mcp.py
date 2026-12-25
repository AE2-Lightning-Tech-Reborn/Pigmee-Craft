"""Run real MCP initialize/list/call messages against a disposable HTTP fixture."""
import asyncio
import json
import os
from pathlib import Path
import sys
import threading
import unittest
from unittest.mock import patch
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from mcp import ClientSession, StdioServerParameters
from mcp.client.stdio import stdio_client


class McpProtocolTest(unittest.TestCase):
    def test_invalid_settings_do_not_open_a_connection(self):
        with patch.object(sys, "path", [str(Path(__file__).resolve().parent.parent), *sys.path]):
            import server
        with patch.object(server, "HTTPConnection") as connection, patch.dict(os.environ):
            for url in ("http://localhost:8765/v1/command", "http://127.0.0.1:bad/v1/command",
                        "http://127.0.0.1:0/v1/command", "http://[invalid"):
                os.environ["PIGMEE_GATEWAY_URL"] = url
                self.assertEqual(server.call_http("capabilities", {})["status"], "INVALID_GATEWAY_ADDRESS")
            os.environ["PIGMEE_GATEWAY_URL"] = "http://127.0.0.1:8765/v1/command"
            for token in ("x" * 31, "x" * 257, "x" * 32 + " ", "x" * 32 + "密"):
                os.environ["PIGMEE_GATEWAY_TOKEN"] = token
                self.assertEqual(server.call_http("capabilities", {})["status"], "CREDENTIAL_REQUIRED")
            connection.assert_not_called()

    def test_bounded_renewal_stops_at_takeover_or_release(self):
        with patch.object(sys, "path", [str(Path(__file__).resolve().parent.parent), *sys.path]):
            import server

        async def run():
            lease = dict(status="COMPLETED", session_id="lease", generation="gen")
            context = dict(actor_id="actor", server_id="server", world_id="world")
            with patch.object(server, "RENEW_INTERVAL", 0.005), patch.object(server, "call_http") as send:
                send.side_effect = [{"status": "COMPLETED"}, {"status": "STALE_SESSION"}]
                server.track_lease("pigmee.acquire", context, lease, 0)
                self.assertFalse(server._renewals)
                server.track_lease("pigmee.acquire", context, lease, 2)
                task = server._renewals["lease"]
                server.track_lease("pigmee.acquire", context, lease, 2)
                self.assertIs(task, server._renewals["lease"])
                await asyncio.wait_for(task, 1)
                self.assertEqual([c.args[1]["sequence"] for c in send.call_args_list], [1, 2])
                self.assertTrue(all(c.args[0] == "pigmee.heartbeat" for c in send.call_args_list))
                self.assertFalse(server._renewals)
                server.track_lease("pigmee.acquire", context, lease, 2)
                server.track_lease("pigmee.release", lease, {"status": "COMPLETED"}, 0)
                await asyncio.sleep(.02)
                self.assertEqual(send.call_count, 2)
                self.assertFalse(server._renewals)
        asyncio.run(run())

    def test_stdio_tools_preserve_request_identity(self):
        receipts = {}
        executions = []
        beats = []
        token = "mcp-test-only-credential-0000000000000000"

        class Handler(BaseHTTPRequestHandler):
            def do_POST(self):
                if self.headers.get("Authorization") != "Bearer " + token:
                    self.send_error(401)
                    return
                request = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
                if request["operation"] == "pigmee.list":
                    self.send_response(302)
                    self.send_header("Location", "/unexpected")
                    self.end_headers()
                    return
                if request["operation"] == "capabilities":
                    response = {"status": "COMPLETED", "server_id": "fixture-server", "offset": request.get("offset", 0)}
                elif request["operation"] == "pigmee.acquire":
                    executions.append(request)
                    response = {"status": "COMPLETED", "session_id": "acquired", "generation": "acquired"}
                elif request["operation"] == "pigmee.heartbeat":
                    beats.append(request)
                    response = {"status": "COMPLETED"}
                elif request["operation"] == "pigmee.ui_inspect":
                    response = {"status": "COMPLETED", "actor_id": "fixture-actor", "screenshot": {"mime_type": "image/png", "width": 1, "height": 1, "data": "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aN1sAAAAASUVORK5CYII="}}
                else:
                    key = request["request_id"]
                    if key not in receipts:
                        executions.append(request)
                        receipts[key] = {"status": "COMPLETED", "request_id": key}
                    response = receipts[key]
                body = json.dumps(response).encode()
                self.send_response(200)
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)

            def log_message(self, *_args):
                pass

        with ThreadingHTTPServer(("127.0.0.1", 0), Handler) as http:
            thread = threading.Thread(target=http.serve_forever, daemon=True)
            thread.start()

            async def run():
                env = dict(os.environ, PIGMEE_GATEWAY_URL=f"http://127.0.0.1:{http.server_port}/v1/command", PIGMEE_GATEWAY_TOKEN=token)
                server_script = Path(__file__).resolve().parent.parent / "server.py"
                parameters = StdioServerParameters(command=sys.executable, args=[str(server_script)], env=env)
                async with stdio_client(parameters) as (read, write):
                    async with ClientSession(read, write) as session:
                        initialized = await session.initialize()
                        self.assertEqual(initialized.serverInfo.name, "Pigmee Workstation")
                        tools = await session.list_tools()
                        self.assertIn("pigmee.capabilities", {tool.name for tool in tools.tools})
                        schemas = {t.name: t.inputSchema for t in tools.tools}
                        self.assertIn("auto_renew_seconds", json.dumps(schemas["pigmee.acquire"]))
                        self.assertIn("summary", json.dumps(schemas["pigmee.list"]))
                        self.assertIn("maximum", json.dumps(schemas["pigmee.select_slot"]))
                        invalid = await session.call_tool("pigmee.select_slot", {"request": {"slot": 10}})
                        self.assertTrue(invalid.isError)
                        self.assertFalse(executions)
                        self.assertIn("ae2.encode_pattern", {tool.name for tool in tools.tools})
                        self.assertIn("pigmee.inspect", {tool.name for tool in tools.tools})
                        self.assertIn("pigmee.configure", {tool.name for tool in tools.tools})
                        self.assertIn("pigmee.transfer_control", {tool.name for tool in tools.tools})
                        self.assertTrue({"pigmee.ui_inspect", "pigmee.ui_action"}.issubset({tool.name for tool in tools.tools}))
                        image = await session.call_tool("pigmee.ui_inspect", {"request": {"actor_id": "fixture-actor", "screenshot": True}})
                        self.assertFalse(image.isError)
                        self.assertEqual(image.content[1].type, "image")
                        self.assertEqual(image.content[1].mimeType, "image/png")
                        self.assertNotIn("data", image.structuredContent["screenshot"])
                        self.assertTrue({"pigmee.place", "pigmee.break", "pigmee.interact_entity", "pigmee.use_item", "pigmee.wait", "pigmee.transfer"}.issubset({tool.name for tool in tools.tools}))
                        redirect = await session.call_tool("pigmee.list", {"request": {}})
                        self.assertEqual(redirect.structuredContent["status"], "INVALID_RESPONSE")
                        capabilities = await session.call_tool("pigmee.capabilities", {})
                        self.assertFalse(capabilities.isError)
                        page = await session.call_tool("pigmee.capabilities", {"offset": 16})
                        self.assertEqual(page.structuredContent["offset"], 16)
                        request = {"server_id": "fixture-server", "request_id": "lost-response-1", "actor_id": "fixture-actor", "session_id": "fixture-session", "generation": "fixture-session", "slot": 2}
                        first = await session.call_tool("pigmee.select_slot", {"request": request})
                        second = await session.call_tool("pigmee.select_slot", {"request": request})
                        self.assertFalse(first.isError)
                        self.assertEqual(first.structuredContent, second.structuredContent)
                        self.assertEqual(len(executions), 1)
                        self.assertEqual(executions[0]["request_id"], "lost-response-1")
                        self.assertEqual(executions[0]["operation"], "pigmee.select_slot")
                        acquire = dict(server_id="fixture-server", actor_id="fixture-actor",
                                       request_id="acquire", auto_renew_seconds=30)
                        reply = await session.call_tool("pigmee.acquire", {"request": acquire})
                        self.assertFalse(reply.isError)
                        self.assertNotIn("auto_renew_seconds", executions[-1])
                        for _ in range(60):
                            if beats:
                                break
                            await asyncio.sleep(.1)
                        self.assertTrue(beats)
                        self.assertEqual(beats[0]["sequence"], 1)
                        self.assertNotIn("request_id", beats[0])
                        self.assertEqual(beats[0]["session_id"], "acquired")
                        release = dict(server_id="fixture-server", actor_id="fixture-actor", request_id="release",
                                       session_id="acquired", generation="acquired")
                        reply = await session.call_tool("pigmee.release", {"request": release})
                        self.assertFalse(reply.isError)
            try:
                asyncio.run(run())
            finally:
                http.shutdown()
                thread.join(timeout=3)


if __name__ == "__main__":
    unittest.main()

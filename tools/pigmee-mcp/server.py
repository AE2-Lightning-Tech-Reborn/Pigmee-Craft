"""Standard MCP stdio adapter for a configured Pigmee loopback HTTP gateway."""
import asyncio
import json
import os
from typing import Any
from http.client import HTTPConnection, HTTPException
from urllib.parse import urlsplit

from contracts import request_model
from mcp.server.fastmcp import FastMCP
from mcp.types import CallToolResult, ImageContent, TextContent

mcp = FastMCP("Pigmee Workstation")
OPERATIONS = (
    "pigmee.list", "pigmee.status", "pigmee.receipt", "pigmee.new_window", "pigmee.acquire", "pigmee.release",
    "pigmee.heartbeat", "pigmee.observe", "pigmee.inspect", "pigmee.select_slot", "pigmee.input",
    "pigmee.interact", "pigmee.stop", "pigmee.menu", "pigmee.menu_click",
    "pigmee.place", "pigmee.break", "pigmee.interact_entity", "pigmee.use_item", "pigmee.wait", "pigmee.transfer",
    "pigmee.move_to", "pigmee.task_status", "pigmee.cancel", "pigmee.toggle_flight",
    "pigmee.hazards", "machine.describe", "machine.configure",
    "pigmee.menu_close", "recipes.query", "recipes.inspect", "ae2.inventory",
    "ae2.transfer", "ae2.craft_manual", "ae2.plan_craft", "ae2.craft",
    "ae2.task_status", "ae2.forget_task", "ae2.cancel", "ae2.encode_pattern", "ae2.pattern_providers",
    "ae2.install_pattern", "ae2.remove_pattern", "configuration.describe",
    "configuration.apply", "pigmee.configure", "pigmee.transfer_control", "pigmee.ui_action",
)


def call_http(operation: str, request: dict[str, Any]) -> dict[str, Any]:
    address = os.environ.get("PIGMEE_GATEWAY_URL", "http://127.0.0.1:8765/v1/command")
    try:
        parsed = urlsplit(address)
        port = parsed.port
    except ValueError:
        return {"status": "INVALID_GATEWAY_ADDRESS"}
    if (parsed.scheme != "http" or parsed.hostname != "127.0.0.1" or not port
            or parsed.path != "/v1/command" or parsed.username is not None
            or parsed.query or parsed.fragment):
        return {"status": "INVALID_GATEWAY_ADDRESS"}
    token = os.environ.get("PIGMEE_GATEWAY_TOKEN", "")
    if not 32 <= len(token) <= 256 or not all("!" <= c <= "~" for c in token):
        return {"status": "CREDENTIAL_REQUIRED"}
    if "operation" in request and request["operation"] != operation:
        return {"status": "INVALID_REQUEST"}
    payload = dict(request, operation=operation)
    payload.setdefault("protocol_version", 1)
    body = json.dumps(payload, ensure_ascii=False, allow_nan=False).encode("utf-8")
    if len(body) > 8192:
        return {"status": "REQUEST_TOO_LARGE"}
    # Connect directly so proxy settings and HTTP redirects cannot forward the local token.
    connection = HTTPConnection("127.0.0.1", port, timeout=7)
    try:
        connection.request("POST", parsed.path, body, {"Authorization": "Bearer " + token,
                                                       "Content-Type": "application/json"})
        with connection.getresponse() as response:
            if 300 <= response.status < 400:
                return {"status": "INVALID_RESPONSE"}
            raw = response.read(131073)
    except (HTTPException, OSError):
        return {"status": "RESPONSE_UNKNOWN"}
    finally:
        connection.close()
    if len(raw) > 131072:
        return {"status": "INVALID_RESPONSE"}
    try:
        result = json.loads(raw)
    except (ValueError, UnicodeError):
        return {"status": "INVALID_RESPONSE"}
    return result if isinstance(result, dict) and "status" in result else {"status": "INVALID_RESPONSE"}


@mcp.tool(name="pigmee.capabilities")
async def capabilities(offset: int = 0) -> dict[str, Any]:
    """Read the server ID and supported operations; page operation parameter contracts with next_offset."""
    return await asyncio.to_thread(call_http, "capabilities", {"offset": offset})


_renewals: dict[str, asyncio.Task] = {}
RENEW_INTERVAL = 3.0


async def renew(control: dict[str, Any], seconds: int) -> None:
    deadline = asyncio.get_running_loop().time() + seconds
    sequence = 0
    while True:
        await asyncio.sleep(RENEW_INTERVAL)
        if asyncio.get_running_loop().time() >= deadline:
            return
        sequence += 1
        response = await asyncio.to_thread(call_http, "pigmee.heartbeat", dict(control, sequence=sequence))
        if response["status"] != "COMPLETED":
            return


def track_lease(operation: str, request: dict, response: dict, seconds: int) -> None:
    session = request.get("session_id")
    completed = response.get("status") == "COMPLETED"
    if response.get("status") in {"STALE_SESSION", "MANUAL_CONTROL", "SOURCE_DISCONNECTED"} or (
            completed and operation in {"pigmee.release", "pigmee.transfer_control"}):
        if isinstance(session, str) and (task := _renewals.pop(session, None)):
            task.cancel()
    if (completed and operation in {"pigmee.acquire", "pigmee.transfer_control"} and seconds
            and isinstance(response.get("session_id"), str) and isinstance(response.get("generation"), str)):
        session = response["session_id"]
        if session in _renewals:
            return
        control = {key: request[key] for key in ("world_id", "server_id", "actor_id") if key in request}
        control.update(session_id=session, generation=response["generation"])
        task = asyncio.create_task(renew(control, seconds))
        _renewals[session] = task

        def finished(done):
            if _renewals.get(session) is done:
                del _renewals[session]

        task.add_done_callback(finished)


def register(operation: str) -> None:
    schema = request_model(operation)

    async def invoke(request: schema) -> dict[str, Any]:
        payload = request.model_dump(exclude_unset=True)
        seconds = payload.pop("auto_renew_seconds", 0) if operation in {"pigmee.acquire", "pigmee.transfer_control"} else 0
        response = await asyncio.to_thread(call_http, operation, payload)
        track_lease(operation, payload, response, seconds)
        return response
    invoke.__name__ = operation.replace(".", "_")
    invoke.__doc__ = (f"Execute {operation} using the documented Pigmee JSON parameters. "
                      "For mutations retain request_id and server_id, and include the current "
                      "actor_id, session_id and generation when required. HTTP errors have unknown "
                      "outcomes; query/retry the identical request rather than issuing a new mutation.")
    mcp.tool(name=operation)(invoke)


for operation in OPERATIONS:
    register(operation)


@mcp.tool(name="pigmee.ui_inspect")
async def ui_inspect(request: request_model("pigmee.ui_inspect")) -> CallToolResult:
    """Inspect the current authorized client proxy menu; optionally capture a bounded PNG image."""
    result = await asyncio.to_thread(call_http, "pigmee.ui_inspect", request.model_dump(exclude_unset=True))
    image = result.pop("screenshot", None)
    content = [TextContent(type="text", text=json.dumps(result, ensure_ascii=False))]
    if isinstance(image, dict) and image.get("mime_type") == "image/png" and isinstance(image.get("data"), str):
        content.append(ImageContent(type="image", mimeType="image/png", data=image["data"]))
        result["screenshot"] = {key: value for key, value in image.items() if key != "data"}
    return CallToolResult(content=content, structuredContent=result)

if __name__ == "__main__":
    mcp.run(transport="stdio")

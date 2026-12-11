"""Verify the standard MCP image response against a running authorized proxy menu."""
import asyncio
import os
from pathlib import Path
import sys
from mcp import ClientSession, StdioServerParameters
from mcp.client.stdio import stdio_client


async def run():
    server_script = Path(__file__).resolve().parent.parent / "server.py"
    parameters = StdioServerParameters(command=sys.executable, args=[str(server_script)], env=dict(os.environ))
    async with stdio_client(parameters) as (read, write):
        async with ClientSession(read, write) as session:
            await session.initialize()
            result = await session.call_tool("pigmee.ui_inspect", {"request": {"actor_id": os.environ["PIGMEE_UI_ACTOR"], "screenshot": True}})
            assert not result.isError and result.structuredContent["status"] == "COMPLETED", result
            assert result.structuredContent["actor_id"] == os.environ["PIGMEE_UI_ACTOR"]
            assert {"client_id", "session_id", "menu_id", "revision", "layout_revision", "slots"}.issubset(result.structuredContent)
            images = [content for content in result.content if content.type == "image"]
            assert len(images) == 1 and images[0].mimeType == "image/png"
            assert "data" not in result.structuredContent["screenshot"]
    print("PIGMEE_UI_MCP_PASS: current proxy menu, connection binding and standard PNG image content")


if __name__ == "__main__":
    asyncio.run(run())

"""Install the adapter locally, print client settings or check a gateway without acquiring control."""
import argparse
import asyncio
import getpass
import json
import os
from pathlib import Path
import subprocess
import sys
import venv

ROOT = Path(__file__).resolve().parent
ENV = ROOT / ".venv"
PYTHON = ENV / ("Scripts/python.exe" if os.name == "nt" else "bin/python")
SERVER = ROOT / "server.py"


def templates(url: str) -> None:
    config = {"command": str(PYTHON), "args": [str(SERVER)],
              "env": {"PIGMEE_GATEWAY_URL": url, "PIGMEE_GATEWAY_TOKEN": "REPLACE_WITH_LOCAL_TOKEN"}}
    print(json.dumps({"mcpServers": {"pigmee": config}}, indent=2, ensure_ascii=False))
    print("\n[mcp_servers.pigmee]")
    for key in ("command", "args"):
        print(f"{key} = {json.dumps(config[key], ensure_ascii=False)}")
    print("[mcp_servers.pigmee.env]")
    for key, value in config["env"].items():
        print(f"{key} = {json.dumps(value)}")


async def check(python: Path, url: str, token: str) -> None:
    from mcp import ClientSession, StdioServerParameters
    from mcp.client.stdio import stdio_client

    parameters = StdioServerParameters(command=str(python), args=[str(SERVER)],
        env={"PIGMEE_GATEWAY_URL": url, "PIGMEE_GATEWAY_TOKEN": token})
    async with stdio_client(parameters) as (reader, writer):
        async with ClientSession(reader, writer) as session:
            await session.initialize()
            tools = (await session.list_tools()).tools
            print(f"MCP stdio OK ({len(tools)} tools)", flush=True)
            caps = (await session.call_tool("pigmee.capabilities", {})).structuredContent or {}
            check_status(caps)
            print(f"Gateway OK ({caps['entry_type']}, {len(caps['supported_operations'])} operations)")
            if "pigmee.list" not in caps["supported_operations"]:
                print("List permission is disabled for this credential.")
                return
            response = await session.call_tool("pigmee.list", {"request": {"world_id": caps["world_id"]}})
            page = response.structuredContent or {}
            check_status(page)
            print(f"Authorized actors: {page.get('total', len(page['actors']))}")


def check_status(result: dict) -> None:
    status = result.get("status", "INVALID_RESPONSE")
    if status != "COMPLETED":
        hints = {"CREDENTIAL_REQUIRED": "Use 32-256 visible ASCII characters.",
                 "UNAUTHORIZED": "Verify the token for the selected gateway.",
                 "RESPONSE_UNKNOWN": "Check the port and the HTTP listening log. Join a world for client mode.",
                 "INVALID_GATEWAY_ADDRESS": "Use http://127.0.0.1:PORT/v1/command."}
        raise ValueError(f"{status} {hints.get(status, 'Check the gateway log.')}")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--client", action="store_true", help="use the client gateway (default port 8766)")
    parser.add_argument("--port", type=int, help="override the port")
    parser.add_argument("--check", action="store_true", help="check the installed adapter and gateway")
    parser.add_argument("--config", action="store_true", help="print settings without installation")
    args = parser.parse_args()
    port = args.port if args.port is not None else (8766 if args.client else 8765)
    if not 1 <= port <= 65535:
        parser.error("port must be between 1 and 65535")
    url = f"http://127.0.0.1:{port}/v1/command"
    if args.check:
        if not PYTHON.is_file():
            parser.error("Run setup_mcp.py first.")
        if Path(sys.prefix).resolve() != ENV.resolve():
            return subprocess.call([str(PYTHON), str(Path(__file__).resolve()), *sys.argv[1:]])
        token = os.getenv("PIGMEE_GATEWAY_TOKEN") or getpass.getpass("Gateway token: ")
        try:
            asyncio.run(asyncio.wait_for(check(PYTHON, url, token), timeout=25))
        except Exception as error:
            while getattr(error, "exceptions", None):
                error = error.exceptions[0]
            print(str(error) if isinstance(error, ValueError) else
                  f"MCP check failed ({type(error).__name__}). Check Python and the gateway log.", file=sys.stderr)
            return 1
        return 0
    if not args.config:
        if not PYTHON.is_file():
            venv.create(ENV, with_pip=True)
        subprocess.run([str(PYTHON), "-m", "pip", "install", "-r", str(ROOT / "requirements.txt")], check=True)
    templates(url)
    return 0


if __name__ == "__main__":
    if sys.version_info < (3, 10):
        raise SystemExit("Python 3.10 or later required.")
    raise SystemExit(main())

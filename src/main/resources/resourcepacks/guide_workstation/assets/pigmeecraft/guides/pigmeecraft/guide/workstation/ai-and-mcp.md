---
navigation:
  title: AI & MCP Integration
  icon: pigmeecraft:pigmee_core
  position: 40
  parent: pigmeecraft:workstation/index.md
---

# AI & MCP Integration

The Pigmee Remote Workstation includes an opt-in **loopback HTTP / SSE gateway** and a companion **MCP (Model Context Protocol)** adapter for advanced players, modpack developers, and automation tools. Ordinary gameplay does not require enabling any API gateway.

## Security & Control Boundaries

- **Disabled by Default**: Both the server and client gateways are off by default and open no network ports.
- **Loopback Only**: When enabled, listeners bind exclusively to `127.0.0.1` and reject browser requests carrying an `Origin` header.
- **Separate Secret Files**: Tokens live in standalone local files rather than inside `pigmeecraft-common.toml` or `pigmeecraft-client.toml`, so config files remain safe to share. Every token must be **32–256** visible ASCII characters.
- **Ownership & Human Priority**: Each credential can only operate Pigmees owned by its configured player (and can optionally be scoped to specific `actor_ids` and `operations`). **Right-clicking your bound remote immediately reclaims manual control and terminates any active AI session.**
- **Double Opt-In for Offline Work**: Server API commands require the owner to be online unless both `workstation.allowOfflineTasks = true` in `pigmeecraft-common.toml` and `allow_offline: true` on the credential entry are enabled.

## Gateway Modes

| Gateway | Default Address | Best For | Config Location |
| --- | --- | --- | --- |
| **Server Gateway** | `127.0.0.1:8765` | Background singleplayer/dedicated-server automation (pathfinding, building, AE2 patterns & crafting, Mekanism side configuration) | `[workstation.api]` in `config/pigmeecraft-common.toml` |
| **Client Gateway** | `127.0.0.1:8766` | Acting as the connected player plus **client assistive UI** (inspecting the open remote menu, clicks/drags, and bounded PNG screenshots) | `[workstation.api]` in `config/pigmeecraft-client.toml` |

## Enabling via Config Files

Activate a Pigmee and choose one gateway. Run the MCP adapter on the same computer as the gateway. Generate a token locally with `python -c "import secrets; print(secrets.token_hex(32))"`. Edit existing TOML entries in place.

### 1. Server Gateway

Enable it in `config/pigmeecraft-common.toml`:

```toml
[workstation.api]
serverHttpEnabled = true
serverHttpPort = 8765
credentialsFile = "pigmeecraft-workstation-credentials.json"
```

Then create `config/pigmeecraft-workstation-credentials.json` with a 32+ character secret token:

```json
{
  "owners": [
    {
      "owner_id": "your-player-uuid",
      "token": "replace-with-a-32-plus-character-random-secret",
      "operations": ["pigmee.list", "pigmee.status"],
      "allow_offline": false
    }
  ]
}
```

Admins can find the full owner UUID with `/pigmee_workstation list`. This example grants list and status access only. To enable AI control, add the actions you want plus `pigmee.acquire`, `pigmee.heartbeat`, `pigmee.release`, and `pigmee.receipt` to `operations`. Use `actor_ids` to restrict access to specific Pigmee UUIDs. Omitted scopes allow all. Empty arrays are rejected. Restart the server after saving.

### 2. Client Gateway

Enable it in `config/pigmeecraft-client.toml`:

```toml
[workstation.api]
clientHttpEnabled = true
clientHttpPort = 8766
tokenFile = "pigmeecraft-workstation-client-token.txt"
```

Write a single 32+ character secret token into `config/pigmeecraft-workstation-client-token.txt` (lines starting with `#` are ignored), or provide it via `PIGMEE_CLIENT_HTTP_TOKEN`. Leaving a world or switching servers automatically closes the old session and revokes pending requests.

## Connecting the MCP Adapter & HTTP / SSE Overview

Get the complete `tools/pigmee-mcp` folder from the [workstation branch](https://github.com/AE2-Lightning-Tech-Reborn/Pigmee-Craft/tree/feat/pigmee-workstation/tools/pigmee-mcp) or the companion ZIP. Run these commands there with Python 3.10 or later.

```text
python setup_mcp.py
python setup_mcp.py --check
```

For the client gateway, rejoin the world and add `--client` to both commands. Use `--port NUMBER` for a custom port. Choose the generated JSON or TOML template for your AI client and replace `REPLACE_WITH_LOCAL_TOKEN` with the gateway token. The check reads capabilities and authorized actors. For `UNAUTHORIZED`, verify the port and token.

Call `pigmee.capabilities` and check for `COMPLETED`. Call `pigmee.list` with `{"request":{"summary":true}}` and follow `next_offset` until the last page. Set `auto_renew_seconds` on acquisition for up to 600 seconds of automatic renewal. Always call `pigmee.release` when finished.

Choose **Stop AI** in the overview to end the current control session. To disable access, turn the gateway off and restart the server or rejoin the world.

- **Unified REST (`/api/v1/*`) & Commands (`POST /v1/command`)**: Capability and actor queries, lease acquisition/heartbeat/transfer/release, and idempotent `request_id` actions and async tasks.
- **Live SSE Stream (`GET /api/v1/events`)**: Server-side `lease`, `loading`, `task`, and `death` events with `Last-Event-ID` replay.
- **Core Capabilities**: World observation (`pigmee.observe` / `pigmee.inspect` / `pigmee.hazards`), 64-block bounded pathfinding & building (`pigmee.move_to` / `pigmee.place` / `pigmee.break` / `pigmee.interact`), native containers & runtime recipes (`pigmee.menu` / `pigmee.transfer` / `recipes.query`), AE2 terminals/patterns/crafting/memory cards, Mekanism machine side config, and client assistive UI (`pigmee.ui_inspect` / `pigmee.ui_action`).

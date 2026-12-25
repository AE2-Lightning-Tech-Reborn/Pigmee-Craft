---
navigation:
  title: AI 与 MCP 接入
  icon: pigmeecraft:pigmee_core
  position: 40
  parent: pigmeecraft:workstation/index.md
---

# AI 与 MCP 接入

猪咪远程工作站为进阶玩家、整合包作者与自动化工具提供**本机回环 HTTP / SSE 网关**及配套 **MCP（Model Context Protocol）** 适配器。普通游玩完全不需要开启此功能。

## 安全与权限边界

- **默认关闭**：服务端与客户端 API 网关默认均为关闭状态，不会监听任何端口。
- **仅限本机回环**：开启后只绑定 `127.0.0.1`，拒绝带有浏览器 `Origin` 请求头的跨域访问，避免网页脚本越权调用。
- **密钥与配置分离**：凭据保存在独立的本地文件中，不写入 `pigmeecraft-common.toml` 或 `pigmeecraft-client.toml`，方便分享整合包配置而不泄露密钥；所有 Token 须为 **32–256 个可见 ASCII 字符**组成的随机串。
- **严格所有权与人工优先**：每个凭据只能控制对应玩家的猪咪（可进一步限定具体猪咪 UUID 与允许的操作集合）；**玩家随时右键已绑定的遥控器即可立即夺回控制权并终止原 AI 会话**。
- **离线作业双锁**：服务端入口默认要求所有者在线；如需无人在线作业，须同时在 `pigmeecraft-common.toml` 开启 `workstation.allowOfflineTasks = true` 并在对应凭据条目中显式设置 `allow_offline: true`。

## 两种接入入口

| 入口 | 默认地址 | 适用场景 | 配置文件位置 |
| --- | --- | --- | --- |
| **服务端网关** | `127.0.0.1:8765` | 单人或专用服后台长期作业（寻路施工、AE2 样板与合成、Mekanism 机器配置、多猪咪调度） | `config/pigmeecraft-common.toml` 中的 `[workstation.api]` |
| **客户端网关** | `127.0.0.1:8766` | 以当前在线玩家身份转发命令，并支持**客户端辅助界面**（读取当前遥控菜单、点击／拖动与低分辨率截图） | `config/pigmeecraft-client.toml` 中的 `[workstation.api]` |

## 通过配置文件启用

先激活一只猪咪，选择上表中的一个入口。MCP 适配器与网关需要在同一台电脑上运行。可用 `python -c "import secrets; print(secrets.token_hex(32))"` 在本机生成密钥。直接修改已有配置项，避免重复添加表头。

### 1. 服务端网关

在 `config/pigmeecraft-common.toml` 中开启：

```toml
[workstation.api]
serverHttpEnabled = true
serverHttpPort = 8765
credentialsFile = "pigmeecraft-workstation-credentials.json"
```

随后在 `config/pigmeecraft-workstation-credentials.json` 创建凭据文件（至少 32 位随机 Token）：

```json
{
  "owners": [
    {
      "owner_id": "当前存档中的玩家 UUID",
      "token": "替换为本机生成的密钥",
      "operations": ["pigmee.list", "pigmee.status"],
      "allow_offline": false
    }
  ]
}
```

管理员可以用 `/pigmee_workstation list` 查看所有者的完整 UUID。上例只允许查看列表和状态。要让 AI 操作猪咪，需在 `operations` 中加入具体操作及 `pigmee.acquire`、`pigmee.heartbeat`、`pigmee.release` 和 `pigmee.receipt`。可以用 `actor_ids` 数组限定猪咪 UUID。省略范围字段表示允许全部，空数组无效。保存后重启服务端。

### 2. 客户端网关

在 `config/pigmeecraft-client.toml` 中开启：

```toml
[workstation.api]
clientHttpEnabled = true
clientHttpPort = 8766
tokenFile = "pigmeecraft-workstation-client-token.txt"
```

在 `config/pigmeecraft-workstation-client-token.txt` 写入一行至少 32 位的随机密钥（以 `#` 开头的注释行会被忽略）；也可通过环境变量 `PIGMEE_CLIENT_HTTP_TOKEN` 提供。离开世界或切换服务器时，客户端网关会自动关闭旧会话并撤销待处理请求。

## 连接 MCP 适配器与 HTTP / SSE 能力

从 [工作站分支](https://github.com/AE2-Lightning-Tech-Reborn/Pigmee-Craft/tree/feat/pigmee-workstation/tools/pigmee-mcp) 或配套 MCP 压缩包获取完整的 `tools/pigmee-mcp` 目录。使用 Python 3.10 及以上版本，在该目录运行：

```text
python setup_mcp.py
python setup_mcp.py --check
```

使用客户端网关时，重新进入世界并给两条命令都加上 `--client`。自定义端口可加 `--port 端口号`。

安装脚本会生成 JSON 和 TOML 两份配置模板。按 AI 客户端的格式选择一份，将 `REPLACE_WITH_LOCAL_TOKEN` 替换为所选入口的密钥。检查命令只读取能力与授权列表。收到 `UNAUTHORIZED` 时核对密钥与端口。

在 AI 客户端调用 `pigmee.capabilities` 确认返回 `COMPLETED`，再用 `{"request":{"summary":true}}` 调用 `pigmee.list`。有 `next_offset` 时继续翻页。申请控制时可选 `auto_renew_seconds`，最多自动续约 600 秒。结束工作后调用 `pigmee.release`。

在总览中点击**终止 AI**可结束当前控制。要关闭接入，请关闭对应网关并重启服务端或重新进入世界。

- **REST 接口（`/api/v1/*`）与命令入口（`POST /v1/command`）**：查询能力与状态、申请／续期／转移／释放租约、提交带 `request_id` 去重的世界交互与异步任务。
- **实时事件流（`GET /api/v1/events`）**：服务端按授权范围推送，客户端同步当前玩家的 `lease`、`loading`、`task`、`death` 等 SSE 事件，支持 `Last-Event-ID` 断线补取。
- **核心工具范围**：环境与目标观察（`pigmee.observe` / `pigmee.inspect` / `pigmee.hazards`）、64 格有界寻路与施工（`pigmee.move_to` / `pigmee.place` / `pigmee.break` / `pigmee.interact`）、原生容器与运行时配方查询（`pigmee.menu` / `pigmee.transfer` / `recipes.query`）、AE2 终端／样板／合成与记忆卡配置、Mekanism 侧面配置，以及客户端菜单辅助（`pigmee.ui_inspect` / `pigmee.ui_action`）。

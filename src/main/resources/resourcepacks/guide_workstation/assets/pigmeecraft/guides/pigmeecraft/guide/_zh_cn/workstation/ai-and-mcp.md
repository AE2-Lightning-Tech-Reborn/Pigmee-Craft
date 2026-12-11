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
- **密钥与配置分离**：凭据保存在独立的本地文件中，不写入 `pigmeecraft-common.toml` 或 `pigmeecraft-client.toml`，方便分享整合包配置而不泄露密钥；所有 Token 须为 **32–256 位**无空白字符的随机串。
- **严格所有权与人工优先**：每个凭据只能控制对应玩家的猪咪（可进一步限定具体猪咪 UUID 与允许的操作集合）；**玩家随时右键已绑定的遥控器即可立即夺回控制权并终止原 AI 会话**。
- **离线作业双锁**：服务端入口默认要求所有者在线；如需无人在线作业，须同时在 `pigmeecraft-common.toml` 开启 `workstation.allowOfflineTasks = true` 并在对应凭据条目中显式设置 `allow_offline: true`。

## 两种接入入口

| 入口 | 默认地址 | 适用场景 | 配置文件位置 |
| --- | --- | --- | --- |
| **服务端网关** | `127.0.0.1:8765` | 单人或专用服后台长期作业（寻路施工、AE2 样板与合成、Mekanism 机器配置、多猪咪调度） | `config/pigmeecraft-common.toml` 中的 `[workstation.api]` |
| **客户端网关** | `127.0.0.1:8766` | 以当前在线玩家身份转发命令，并支持**客户端辅助界面**（读取当前遥控菜单、点击／拖动与低分辨率截图） | `config/pigmeecraft-client.toml` 中的 `[workstation.api]` |

## 通过配置文件启用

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
      "owner_id": "你的玩家 UUID",
      "token": "替换为至少32位随机安全密钥",
      "actor_ids": ["可选：限定允许控制的猪咪 UUID"],
      "operations": ["可选：限定允许的操作名"],
      "allow_offline": false
    }
  ]
}
```

省略 `actor_ids` 或 `operations` 表示允许该所有者的全部猪咪或全部已实现操作（不要传入空数组）。环境变量 `PIGMEE_HTTP_CREDENTIALS` 与 JVM 参数 `-Dpigmeecraft.pigmeeServerHttp` / `-Dpigmeecraft.pigmeeServerHttpPort` 仍可用作覆盖。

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

如需接入支持 MCP 的 AI 客户端，可前往 [Pigmee Craft GitHub](https://github.com/AE2-Lightning-Tech-Reborn/Pigmee-Craft) 获取配套的 Python MCP 适配器（位于 `tools/pigmee-mcp`）与详细安装说明。配置 MCP 客户端启动 `server.py` 并设置环境变量：

```text
PIGMEE_GATEWAY_URL=http://127.0.0.1:8765/v1/command
PIGMEE_GATEWAY_TOKEN=与所选入口一致的密钥
```

切换到客户端入口时，将端口改为 `8766`。网关同时暴露：

- **统一 REST 接口（`/api/v1/*`）与兼容入口（`POST /v1/command`）**：查询能力与状态、申请／续期／转移／释放租约、提交带 `request_id` 去重的世界交互与异步任务。
- **实时事件流（`GET /api/v1/events`）**：按主体与代理范围推送 `lease`、`loading`、`task`、`death` 等 SSE 事件，支持 `Last-Event-ID` 断线补取。
- **核心工具范围**：环境与目标观察（`pigmee.observe` / `inspect` / `hazards`）、64 格有界寻路与施工（`move_to` / `place` / `break` / `interact`）、原生容器与运行时配方查询（`menu` / `transfer` / `recipes.query`）、AE2 终端／样板／合成与记忆卡配置、Mekanism 侧面配置，以及客户端菜单辅助（`ui_inspect` / `ui_action`）。

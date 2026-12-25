# 猪咪工作站 MCP

适用 Minecraft 1.21.1 / NeoForge 21.1.220。MCP 适配器使用官方 Python SDK 的 stdio 传输，把工具调用转交给已配置的猪咪 HTTP 网关。服务端和客户端入口共用世界中的作业账本。工作站开关和游戏操作见 [使用说明](../../docs/remote-workstation.md)。

## 快速接入

准备 Python 3.10 或更高版本。从 [工作站分支](https://github.com/AE2-Lightning-Tech-Reborn/Pigmee-Craft/tree/feat/pigmee-workstation/tools/pigmee-mcp) 获取完整适配器目录，或解压与模组配套的 `pigmee-mcp-1.21.1-版本号.zip`。下文命令均在 `tools/pigmee-mcp` 目录运行。

1. 激活一只猪咪，按下文配置一个网关。
2. 使用服务端入口运行 `python setup_mcp.py`，使用客户端入口运行 `python setup_mcp.py --client`。
3. 服务端启动或客户端进入世界后，加上 `--check` 运行同一命令，确认 MCP 可用并核对授权数量。
4. 把安装时生成的配置填入 AI 客户端。首次调用先查能力与列表，确认身份后再申请控制。

只使用 HTTP 时，可跳过 MCP 安装，直接阅读 [REST 示例](#直接使用-http)。

## 选择网关

工作站默认开启，两个 AI 网关默认关闭。只需选择一个入口。用本机游戏账号连接或操作遥控菜单，选客户端网关。要在服务器上单独限定玩家、猪咪和操作权限，选服务端网关。MCP 适配器和所选网关必须在同一台电脑上运行。

先在游戏里激活一只猪咪。用 `python -c "import secrets; print(secrets.token_hex(32))"` 在本机生成随机密钥。网关接受 32–256 个可见 ASCII 字符，密钥单独保存。修改现有 TOML 中的同名配置项，避免重复添加表头。

### 方式一：通过配置文件启用（推荐）

服务端在 `config/pigmeecraft-common.toml` 的 `[workstation.api]` 启用（默认端口 `8765`）：

```toml
[workstation.api]
serverHttpEnabled = true
serverHttpPort = 8765
credentialsFile = "pigmeecraft-workstation-credentials.json"
```

在 `config/pigmeecraft-workstation-credentials.json` 写入凭据 JSON（相对路径默认解析至 `config/` 下）：

```json
{"owners":[{"owner_id":"玩家的完整 UUID","token":"替换为本机生成的密钥","operations":["pigmee.list","pigmee.status"]}]}
```

这个示例仅授权列表和状态查询。使用玩家在当前存档中的 UUID，可由管理员用 `/pigmee_workstation list` 查看 `owner=` 字段。需要 AI 操作时，为 `operations` 增加对应操作及 `pigmee.acquire`、`pigmee.heartbeat`、`pigmee.release` 和 `pigmee.receipt`。长期作业还需要 `pigmee.new_window`。保存后重启服务端。单人游戏重新进入存档即可重启内置服务端。

客户端在 `config/pigmeecraft-client.toml` 的 `[workstation.api]` 启用（默认端口 `8766`）：

```toml
[workstation.api]
clientHttpEnabled = true
clientHttpPort = 8766
tokenFile = "pigmeecraft-workstation-client-token.txt"
```

在 `config/pigmeecraft-workstation-client-token.txt` 写入一行随机密钥（`#` 开头行忽略）。

### 方式二：JVM 参数与环境变量覆盖（用于脚本与自动化测试）

- 服务端：`-Dpigmeecraft.pigmeeServerHttp=true`、`-Dpigmeecraft.pigmeeServerHttpPort=8765` 与环境变量 `PIGMEE_HTTP_CREDENTIALS`（填写凭据 JSON 文件的绝对路径，优先级高于配置文件）。
- 客户端：`-Dpigmeecraft.pigmeeClientHttp=true`、`-Dpigmeecraft.pigmeeClientHttpPort=8766` 与环境变量 `PIGMEE_CLIENT_HTTP_TOKEN`（优先级高于 token 文件）。

每个服务端凭据只能访问对应玩家拥有的猪咪。可添加 `controller_id` 指定唯一控制者、`actor_ids` 限定猪咪 UUID、`operations` 限定操作；省略两个范围字段时允许该所有者的全部猪咪及已实现操作，显式空数组会被拒绝。默认根据凭据生成控制者 ID。端口冲突、凭据缺失或格式无效时，网关会停用并在日志中提示，游戏继续运行。

服务端 API 默认要求所有者在线。无人在线作业需同时开启服务端配置 `workstation.allowOfflineTasks`，并为该凭据设置 `allow_offline: true`。离线读取授权状态仍可用；作业继续受租约、预算和停驻规则控制。HTTP 连接关闭保留已经完成的游戏结果，游戏客户端断线则撤销该连接的租约。客户端入口以当前游戏连接的真人身份发往服务端；离开世界或换服后，旧传输请求失效。

管理员请注意，`serverHttpEnabled` 只控制服务端 HTTP 监听。工作站开启后，在线玩家仍可自选客户端入口操作自己名下的猪咪。服务端凭据的 `actor_ids` 和 `operations` 仅适用于对应凭据。

## 启动并验证 MCP

安装脚本在当前适配器目录创建 `.venv`。它会打印当前电脑的绝对路径和两份配置模板。选用其中一份，将 `REPLACE_WITH_LOCAL_TOKEN` 替换为本地密钥。配置只写到个人客户端设置，避免随项目共享。移动适配器后请重新安装并更新路径。

| 入口 | 安装并生成模板 | 只读检查 |
| --- | --- | --- |
| 服务端 8765 | `python setup_mcp.py` | `python setup_mcp.py --check` |
| 客户端 8766 | `python setup_mcp.py --client` | `python setup_mcp.py --client --check` |

自定义端口时给两条命令都加上 `--port 端口号`。只重新打印模板可用 `--config`。检查时优先读取 `PIGMEE_GATEWAY_TOKEN`，否则在终端隐藏输入。检查会启动真实 stdio 进程，列出工具，查询能力，并在获得列表权限时显示猪咪数量。

- 采用 `mcpServers` 的 JSON 配置（如 Claude Desktop、Cursor）使用脚本第一段输出。已有其他服务时只合并 `pigmee` 项。
- 采用 `[mcp_servers.pigmee]` 的 TOML 配置（如 Codex）使用第二段输出。已存在同名表时更新原表。
- 手动配置时，命令填写虚拟环境 Python 的绝对路径，参数为 `server.py` 的绝对路径，设置 `PIGMEE_GATEWAY_URL=http://127.0.0.1:8765/v1/command` 和 `PIGMEE_GATEWAY_TOKEN`。客户端端口改为 `8766`。

重新加载 MCP 服务后，按下表调用。所有 ID 都从当前网关的实际返回值取得。每次新操作使用新的 `request_id`，重试保留原参数。示例中的 `S`、`A`、`L`、`G`、`T` 分别替换为 `server_id`、`actor_id`、`session_id`、`generation`、`task_id`。

| 工具 | MCP 参数 | 核对结果 |
| --- | --- | --- |
| `pigmee.capabilities` | `{}` | `COMPLETED`、入口类型、可用操作与 S |
| `pigmee.list` | `{"request":{"summary":true}}` | 选择空闲的 A，有 `next_offset` 时继续翻页 |
| `pigmee.acquire` | `{"request":{"server_id":"S","request_id":"demo-1","actor_id":"A","auto_renew_seconds":60}}` | 获得 L、G |
| `pigmee.wait` | `{"request":{"server_id":"S","request_id":"demo-2","actor_id":"A","session_id":"L","generation":"G","ticks":5}}` | `ACCEPTED` 与 T |
| `pigmee.task_status` | `{"request":{"actor_id":"A","task_id":"T"}}` | `RUNNING` 时稍后再查，直至终态 |
| `pigmee.release` | `{"request":{"server_id":"S","request_id":"demo-3","actor_id":"A","session_id":"L","generation":"G"}}` | 释放租约，结束本次作业 |

以上等待示例需要为服务端凭据设置以下操作。列表与状态的只读示例只能完成前两步。

```json
["pigmee.list","pigmee.status","pigmee.acquire","pigmee.wait","pigmee.task_status","pigmee.heartbeat","pigmee.release","pigmee.receipt","pigmee.new_window"]
```

在工作站总览中点击「终止 AI」可释放当前控制。要关闭后续接入，关闭对应的 HTTP 开关并重启服务端或重新进入世界。

实际验证使用 MCP Python SDK 1.30.0。配套 [操作 skill](skills/pigmee-workstation/SKILL.md) 可复制到个人 skills 目录。

### 客户端辅助菜单

操作者使用遥控器接管猪咪并打开其菜单后，可从客户端入口调用 `pigmee.ui_inspect`，提交 `actor_id`。结果包含当前客户端回执窗口 `client_id`、手动会话 `session_id`、`menu_id`、服务端 `revision`、客户端 `layout_revision`、可见槽位和坐标、搜索框及分页按钮。`screenshot: true` 在实际界面绘制后捕获 PNG，最长边不超过 320、图片不超过 64 KiB；MCP 返回标准 image 内容和结构化界面状态。

`pigmee.ui_action` 使用上述五个身份／版本字段、`actor_id` 和唯一 `request_id`。`kind: click` 指定可见 `slot` 或 GUI 坐标、原生 `button` 和可选 `click_type`；支持 PICKUP、QUICK_MOVE、SWAP、CLONE、THROW，资源与创造权限由服务端验证。`kind: drag` 提交 1–16 个唯一可见槽位和左／右键 0／1，按原生开始、选槽、结束序列操作，每步等待服务端确认，返回实际 `completed_clicks`。`kind: input` 的 `text` 写入搜索框，最多 128 字符；`kind: button` 使用 `previous_page`／`next_page`；`kind: key` 支持 `escape`／`page_up`／`page_down`。

每次动作后读取新版本。分页、搜索或窗口尺寸变化会更新布局版本；菜单重开和游戏连接变化会更换身份。每个菜单回执窗口保留 128 个辅助动作回执，相同请求返回原结果。通过 `ui_receipts_remaining` 查看剩余额度。额度用完且动作全部结束后，下一次 `pigmee.ui_inspect` 会自动更换 `client_id` 并清空旧回执。先核对未确认的点击，再读新窗口。旧 ID 返回 `SOURCE_DISCONNECTED`。接口操作当前猪咪代理菜单，第三方专用 GUI 按钮需要对应适配。服务端入口返回 `CLIENT_REQUIRED`，客户端没有相应遥控菜单时返回 `UI_UNAVAILABLE`。

## 请求与控制

先调用无参数的 `pigmee.capabilities` 读取 `server_id` 与当前可用操作，再调用 `pigmee.list` 和 `pigmee.status`。其余 MCP 工具接收一个 `request` 对象，参数与 HTTP 作业对象相同，工具自动填写 `operation` 和默认 `protocol_version: 1`。

列表及状态提供 `actor_id`、`owner_id`、`name`、固定 `variant`、实际 `game_mode`、生命周期 `state`、控制者与来源、`abilities` 和 `loading`。活动身体读取现场值，停驻身体读取存档并标记 `state_source: saved_body`，查询保留停驻状态。死亡时的 `death` 对象包含同一持久化事件的 `event_id`、维度、精确坐标、原生取整的 `block_position`、原因及游戏时间；`death_message` 提供可读消息。

修改请求需要当前 `server_id` 和唯一 `request_id`。`server_id` 标识服务端启动及该控制者的账本窗口。`pigmee.acquire` 还需要 `actor_id`，成功返回 `session_id`、`generation`、`controller_id` 与 `control_source`；代次是服务端生成的 UUID。其后的修改使用同一代理 ID、会话 ID、代次及获租约的控制来源。例如：

```json
{
  "request": {
    "server_id": "当前服务端启动 UUID",
    "request_id": "本次操作的唯一 ID",
    "actor_id": "猪咪 UUID",
    "session_id": "AI 会话 UUID",
    "generation": "同一 AI 会话 UUID",
    "slot": 2
  }
}
```

上例用于 `pigmee.select_slot`。同一所有者使用同一请求 ID 和相同内容重试会得到原回执；改变内容返回 `REQUEST_CONFLICT`。旧服务端或账本窗口 ID 返回 `STALE_SERVER`。每个控制者有 1024 条普通修改回执，能力查询返回 `receipts_remaining`。额度耗尽时返回 `QUEUE_FULL` 和 `reason: receipt_capacity`。停止、取消和释放控制有预留额度，菜单和状态查询不占回执。客户端退出服务器会回收其窗口，重连后需重新发现能力。可用 `pigmee.new_window` 结束自己的 AI 控制、清理自己的旧回执并取得新窗口 ID，继续后续作业。

MCP 申请或转移租约时可选 `auto_renew_seconds: 0..600`，默认 0。启用时适配器每 3 秒按会话序号续约一次，在指定时限、失败、释放或失去控制时停止，不自动重新申请。到达时限后仍需主动释放租约，或等待租约到期。自动续约期间避免同时手动发送顺序心跳。

直接使用 HTTP 时，`pigmee.heartbeat` 可使用普通 `request_id` 获取回执，也可省略 `request_id`，传入租约内严格递增的整数 `sequence`（1–2147483647）。顺序心跳仍要求 `server_id`、`actor_id`、`session_id` 和 `generation`，不占回执。重复或倒退的序号返回 `STALE_SEQUENCE`。

每只猪咪每 tick 最多执行一个普通作业。AI 租约有效期 200 tick，使用 `pigmee.heartbeat` 续期；手动接管立即撤销 AI。`pigmee.release` 关闭原生菜单、结算光标并释放租约。输入超过 5 tick 未更新清空移动，输入租约超过 40 tick 失效。

切换控制来源时先在新入口查询能力，再调用 `pigmee.transfer_control`，带上旧租约的 `session_id/generation` 和 `previous_controller_id`。成功后使用新入口返回的代次；旧控制来源不能使用新租约，旧任务保留结束状态。已完成请求可以从同一世界账本查询或原样重试，返回原结果；它不会建立新入口的控制租约。`pigmee.new_window` 只结束该控制者的控制并清理其回执。

## 操作参数

| 工具 | 附加参数与结果 |
| --- | --- |
| `pigmee.list` | 可选 `offset`、`limit: 1..16`、`summary: true` 和 `state: ACTIVE/DORMANT/CARRIED/DEAD/QUARANTINED`。先按权限和状态过滤，再分页。按返回的 `next_offset` 翻页，`total` 为匹配数 |
| `pigmee.stop` | 停止移动、挖掘、持续使用和当前原生任务，保留租约 |
| `pigmee.receipt` | `server_id` 与 `original_request_id`；查询原回执 |
| `pigmee.new_window` | 当前 `server_id`；结束自己的 AI 会话并续开账本 |
| `pigmee.observe` | 可选 `radius: 1..8`（默认 3）、`offset`、`entity_offset`；返回独立库存、32 个方块、16 个实体及环境。分别按 `next_offset`、`next_entity_offset` 翻页；实体含 UUID，掉落物含真实物品 |
| `pigmee.inspect` | `dimension`、`kind: block/entity/ae2_part`；方块使用整数 `x/y/z`，实体使用 `entity_id`，AE2 部件另传 `face`（六个世界方向或 `center`）。读取 16 格内已加载目标，返回红石、流体、原生 NBT 或部件网络状态；`nbt_truncated` 标识有界截断 |
| `pigmee.hazards` | Mekanism 环境下用 `actor_id` 查询活动身体。返回环境辐射率 `environment_sv_per_hour`、基线 `baseline_sv_per_hour`、可用时的身体剂量 `dose_sv` 及装备防护率 `equipment_shielding` |
| `pigmee.select_slot` | `slot: 0..8` |
| `pigmee.input` | `flags: 0..127`、`yaw: -360..360`、`pitch: -90..90`；标志位相加，前进 1、后退 2、左移 4、右移 8、跳跃 16、潜行 32、疾跑 64 |
| `pigmee.move_to` | 同维度的 `dimension`、整数 `x/y/z`；64 格内的地面任务，返回 `task_id` |
| `pigmee.task_status` | `task_id`；查询移动、挖掘、持续使用、等待或转移任务；返回状态、耗时、预算与实际结果。每只身体保存最近 8 条任务诊断，全服最多 1024 条 |
| `pigmee.cancel` | 当前任务的 `task_id`；停止原生动作，转移任务按原生关闭流程结算光标，保留实际完成数量 |
| `pigmee.transfer_control` | 从新入口提交旧租约的 `session_id/generation` 与 `previous_controller_id`；验证授权后签发新代次，结束旧动作并保留任务结果 |
| `pigmee.toggle_flight` | 切换身体已有许可的原生飞行或内置相位飞行 |
| `pigmee.interact` | `action`、`yaw`、`pitch`，或使用 `kind: block/ae2_part/entity` 与下述明确目标字段。AE2 部件用 `part_face` 标识部件所在面或 `center`，`face` 表示实际点击面；两者分别验证。原生工具右键支持 `sneaking`；结果包含 `native_result` |
| `pigmee.place` | `dimension`、整数 `x/y/z`、`face`，可选 `hand: main/off`、`sneaking`、`expected_state` 和 `hit_x/hit_y/hit_z: 0..1`。坐标指点击的方块，使用猪咪持有的方块或 AE2 部件，放到所选面旁或原生可替换位置 |
| `pigmee.break` | 同上，使用原生主手工具；持续挖掘返回 `task_id`，可设 `budget_ticks: 1..1200`。`mode: release` 停止当前挖掘并清除延迟完成 |
| `pigmee.interact_entity` | `dimension`、`entity_id`，可选 `mode: use/attack`（默认 use）、`hand`、`sneaking` 与归一化命中点。实际射线必须首先命中该 UUID，攻击使用主手 |
| `pigmee.use_item` | 可选 `hand: main/off`、`mode: start/release`、`budget_ticks: 1..1200`；持续使用返回任务，release 使用原生松手语义，cancel 停止使用 |
| `pigmee.wait` | `ticks: 1..1200`；清空动作输入并等待游戏 tick，返回任务；身体、环境与机器继续原生更新 |
| `pigmee.transfer` | `menu_id`、`window`、`revision`、`source_slot`、`destination_slot`、`amount: 1..64`；光标为空时启动实际槽位转移任务，每 tick 至多一次原生点击。完成后光标为空，余量返回来源；取消与失败报告 `details.transferred_amount` |
| `pigmee.configure` | 提交版本化 `pack`；AE2 当前菜单设置、Mekanism 机器相对侧面均支持 1–8 步原生应用与读回。`configuration.apply` 使用同一配置包协议 |
| `pigmee.menu` | 需要 `actor_id`、`session_id` 和 `generation`，可选 `offset`；最多 256 个槽位，每页 32 个；返回 `inventory_index`、AE2 `semantic`、独立 `menu_id` 和修订号 |
| `pigmee.menu_click` | `menu_id`、`window`、`revision`、`slot`、`button: 0..1`；原生取放 |
| `pigmee.menu_close` | 原生关闭菜单并归还光标 |
| `recipes.query` | 可选 `filter` 与 `offset`；每页 16 条运行时配方 |
| `recipes.inspect` | `recipe_id`；返回输入候选、结果、类型和已知加工时间 |
| `machine.describe` | 持有 AI 租约时指定 `dimension` 与整数 `x/y/z`，读取可交互 Mekanism 机器的朝向、相对面、世界方向及合法配置值 |
| `machine.configure` | 同上，另传 `expected_facing`、`resource`、`side`、`expected_value` 和 `value`。用查询返回的朝向和原值更新一项设置并读回 |
| `ae2.inventory` | 已打开原生存储或合成终端；可选 `filter`、`offset`；每页 32 项及 `key_id` |
| `ae2.transfer` | `direction: deposit/withdraw`、猪咪背包 `slot: 0..35`、`amount: 1..64`；取出另需查询颁发的 `key_id` |
| `ae2.craft_manual` | 已打开合成终端并填入真实材料；`recipe_id`；执行原生 Shift 合成并报告实际新增产物 |
| `ae2.plan_craft` | `key_id`、`amount: 1..4096`；返回异步 `task_id` |
| `ae2.task_status` | `actor_id` 与 `task_id`；区分计算中、计划、缺料、运行中、取消和完成，关闭菜单后仍可查询 |
| `ae2.forget_task` | 清理已结算或无法追踪的 `task_id`，释放任务记录额度。只清理记录，不修改原生 CPU 订单 |
| `ae2.craft` | `task_id`；对已完成的可执行计划提交一次原生 CPU 任务 |
| `ae2.cancel` | `task_id`；取消计算或原生合成链接 |
| `ae2.encode_pattern` | 已打开编码终端，空白样板槽有真实材料；`mode: CRAFTING/PROCESSING`，`inputs` 与 `outputs` 为 `{slot, amount}` 的猪咪库存引用数组；加工模式可用原生烧炼 `recipe_id` 推导输出，省略 `outputs` |
| `ae2.pattern_providers` | 已打开供应器或样板管理终端；可选 `offset`；管理终端返回 `provider_id` |
| `ae2.install_pattern` | 光标持有真实样板；`provider_slot`；管理终端还需发现颁发的 `provider_id` |
| `ae2.remove_pattern` | 光标为空；同上；真实样板返回光标 |
| `configuration.describe` | 可选 `adapter_id: ae2.settings/mekanism.sides/ae2.memory_card`；返回包版本、Mod 版本、机器族、实际设置与模板。AE2 设置使用当前菜单；Mekanism 和记忆卡提供维度、坐标 |
| `configuration.apply` | `pack` 包含 `package_version: 1`、`adapter_id`、`mod_id`、`mod_version`、`machine_family`、1–8 个步骤。AE2 使用 `setting/value/expected_value`；Mekanism 使用 `resource/side/value/expected_value`。保留单项 AE2 设置协议 |

| 动作码 | 原生动作 |
| --- | --- |
| 1 / 2 | 使用主手 / 副手，包括视线中的方块、实体与手中物品 |
| 3 | 结束持续使用 |
| 4 | 攻击视线中的实体 |
| 5 / 6 | 开始 / 停止持续挖掘 |
| 9 | 主副手交换 |
| 10 / 11 | 丢弃主手的一件 / 一组 |

AE2 能力由当前原生菜单、连接、机器状态和猪咪自身库存决定。合成完成通过原生链接与实际网络产物核对；专用 CPU 未提供可跟踪链接时返回 `TRACKING_UNAVAILABLE`。配方来自当前服务端 RecipeManager，特殊机器的能量、流体和结构条件还需实际生产验证。

Mekanism 侧面配置遵循原生安全权限和 NeoForge 交互保护。机器转向或当前配置与预期不符时返回 `STALE_STATE`，重新读取后再提交。运行时配方会用 `output_available` 与 `ingredients_available` 标记可从通用配方接口取得的物品数据。

配置包先验证全部字段、版本、机器族和预期旧值，再逐步执行并读回，返回 `completed_steps`、各步结果和 `target_after`。Mekanism 的 `side` 使用机器相对方向，读回的 `world_side` 按当前朝向映射。发生部分完成时先查回执和实际设置，再为剩余步骤生成新请求。

原生记忆卡使用 `adapter_id: ae2.memory_card`，先查询目标，再连同查询返回的 `package_version/mod_version/machine_family/expected_state` 提交 `mode: capture/apply`、实际点击面和手。AE2 部件另外提供 `kind: ae2_part` 和 `part_face`。捕获与应用使用实际手持卡片和原生交互，返回目标及卡片的读回数据；缺少升级资源时保留已应用结果并报告 `INSUFFICIENT_ITEMS`。

地面寻路逐 tick 最多展开 16 个节点，最多访问 1024 个位置、运行 1200 tick，使用已加载碰撞形状和原生玩家移动，可绕障碍并上下一级台阶。目标或路线变化后停止并保留诊断状态。飞行开启时先切回地面模式再提交寻路；飞行移动继续使用有限输入。移动期间发送心跳，人工接管、释放、停止或有效现场交互会取消旧移动任务。

全服最多同时运行 32 个原生动作任务和 8 个寻路任务，寻路每 tick 总展开量因此最多 128 个节点。API 与遥控入口每 tick 最多让 64 个不同身体执行现场作业；单身体继续遵守原有点击与动作预算，配置包每次最多八步。停止、取消、松手和光标结算保持可用。AE2 计划记录另有 32 项额度。共用请求队列最多 32 项，每 tick 处理八项；容量拒绝发生在新任务执行前。

`pigmee.status` 的 `performance` 返回该身体原生 tick 和寻路耗时、编码同步字节、半径二区块内的已加载数量；`server_performance` 返回身体 tick 总开销、队列处理耗时、队列长度与峰值、活动任务和预算。计时使用最多 256 个样本的滚动窗口，查询时计算均值和 p50／p95。编码字节覆盖遥控状态、菜单及跨维度帧，位于压缩前；真实 TCP 接管还计数整个观察者连接的发送／接收字节，包含本体背景流量。单人内存连接以可用性字段说明 TCP 计数状态。

任务诊断保存状态、实际进度与原控制来源。重启时，保存的未完成任务返回 `INTERRUPTED` 和 `saved_status`；已经结束的任务保留终态，`restored_diagnostic` 标识从磁盘恢复的记录。AE2 任务也可读取保存的诊断；这些记录提供查询信息，重新作业仍需观察现场、取得新租约并创建新请求。原服务端 ID 和旧修改请求保持失效。

`recipes.inspect` 返回当前运行时配方的 `serializer_id`、原生 `recipe_codec`、数量与组件匹配约束、`recipe_hash` 和 `recipe_generation`。哈希包含原生编码与可读取的物品候选，标签成员变化也会改变哈希；`hash_source` 说明来源。原生编码超过 8192 字符、十层或 2048 节点时返回有界摘要并标记 `codec_truncated`。`machine_conditions.declared` 保存已知配方条件，`requires_native_verification` 列出需要现场核对的供能、结构、工具和实际机器接受情况。

使用读取得到的 `expected_recipe_hash` 调用 `ae2.craft_manual` 或带 `recipe_id` 的 `ae2.encode_pattern`，配方或标签变化时在扣料前返回 `TARGET_CHANGED`。数据包重载更新配方代次，使尚未提交的 AE2 计划失效并保存诊断；重新观察后规划新任务。已经提交的订单继续按原链接查询实际结果，重载不会再次提交订单。

## 直接使用 HTTP

下列 Python 示例只使用标准库。第一条列出已授权的猪咪，第二条将申请你指定的空闲猪咪，等待 5 tick，查询任务结果并释放控制。停驻的猪咪会被唤醒。使用客户端入口时加 `--port 8766`。

```powershell
python http_example.py
python http_example.py --actor (Read-Host "输入猪咪 UUID")
```

使用环境变量提供密钥时，也可用 PowerShell 查询能力与列表。请求体需要 `Content-Type: application/json`。HTTP 操作直接提交 JSON 对象，省略 MCP 外层的 `request`。

```powershell
$api = 'http://127.0.0.1:8765/api/v1'
$headers = @{ Authorization = "Bearer $env:PIGMEE_GATEWAY_TOKEN" }
$caps = Invoke-RestMethod -Uri "$api/capabilities" -Headers $headers
Invoke-RestMethod -Uri "$api/actors?summary=true&world_id=$($caps.world_id)" -Headers $headers
```

```bash
curl --noproxy '*' -H "Authorization: Bearer $PIGMEE_GATEWAY_TOKEN" http://127.0.0.1:8765/api/v1/capabilities
```

HTTP 入口除兼容 `POST /v1/command`（MCP 适配器默认使用）外，客户端与服务端网关均提供统一 `/api/v1` REST 路由与可选 SSE 事件流，均绑定回环地址、使用 `Authorization: Bearer ...` 鉴权并拒绝浏览器 `Origin`：

| 方法与路径 | 语义 |
| --- | --- |
| `GET /api/v1/capabilities` | 返回 `entry_type`、`protocol_version`、`server_id`、`world_id`、`client_connected`、`events_supported` 及可用操作（支持 `?offset=N`） |
| `GET /api/v1/actors` 与 `GET /api/v1/actors/{id}` | 查询授权代理列表或指定代理状态、加载状态、能力与死亡记录 |
| `POST /api/v1/actors/{id}/sessions` | 取得或显式转移 AI 控制租约（含 `previous_controller_id` 时走转移） |
| `DELETE /api/v1/sessions/{id}` | 释放指定 AI 租约并清理残留输入（支持请求体或查询参数传 `server_id`、`request_id`） |
| `POST /api/v1/actors/{id}/commands` | 提交指定代理操作；异步受理（`ACCEPTED`／`RUNNING`）返回 HTTP `202` |
| `GET /api/v1/requests/{id}` 与 `GET /api/v1/tasks/{id}` | 查询权威回执或任务进度／终态（支持按授权范围免 `actor_id` 查找） |
| `POST /api/v1/tasks/{id}/cancel` | 请求取消运行中的原生、寻路或 AE2 任务 |
| `GET /api/v1/events` | SSE 事件流，推送受权限过滤的 `lease`、`loading`、`task`、`death`（与广播共享同一 `event_id`）及客户端 `connection` 事件。以 `event_types` 为准，服务端凭据需有 `pigmee.status` 权限才能接收猪咪事件。客户端按当前连接独立编号，`server_event_sequence` 保存对应的服务端序号；支持 `Last-Event-ID` 在最近 256 条窗口内重连补取，过期返回 `resync_required`，每入口最多 8 个并发订阅 |

REST 查询参数或作业 JSON 可选携带 `world_id` 绑定当前世界，不匹配返回 `STALE_SERVER`。客户端游戏包与 MCP 请求限制为 8 KiB；服务端 HTTP 请求上限 32 KiB。每个入口最多排队 32 项，服务端每 tick 处理 8 项。超时返回 `RESPONSE_UNKNOWN`，应查询或重试原请求；已完成的世界操作保留在账本中。

## 故障排查

| 现象 | 处理 |
| --- | --- |
| `CREDENTIAL_REQUIRED` / `UNAUTHORIZED` | 检查密钥长度、入口端口及对应的凭据文件。客户端密钥与服务端凭据分别生效 |
| `RESPONSE_UNKNOWN` | 检查日志中的 `HTTP listening on loopback port`。对已发送的修改请求查原回执，避免重复执行 |
| `NO_CONTROL` / `OWNER_OFFLINE` | 检查当前世界的所有者 UUID、授权的猪咪与操作、在线情况和离线配置 |
| `STALE_SERVER` / `STALE_SESSION` | 重查能力和控制状态。遇到人工接管时停止作业 |
| `QUEUE_FULL` | 有 `receipt_capacity` 原因时先确认历史操作，再用原控制者调用 `pigmee.new_window`。菜单回执满时重新读取菜单。普通队列满时等待后重试 |
| `CLIENT_REQUIRED` / `UI_UNAVAILABLE` | 选择客户端网关，并用遥控器接管对应猪咪、打开菜单 |

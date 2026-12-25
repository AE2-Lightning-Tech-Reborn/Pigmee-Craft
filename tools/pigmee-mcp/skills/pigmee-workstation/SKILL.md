---
name: pigmee-workstation
description: 通过猪咪工作站 MCP 或本地 HTTP/SSE 网关操控 Minecraft 中已授权的猪咪代理，完成环境观察、有界寻路施工、原生容器交互、Mekanism 机器配置与 AE2 样板/自动合成作业，并核对实际结果。
---

# 猪咪工作站作业指南

使用本 skill 前，先按安装包中的 `tools/pigmee-mcp/README.md` 在 `config/pigmeecraft-common.toml` 或 `config/pigmeecraft-client.toml` 的 `[workstation.api]` 启用本机回环入口并准备独立凭据／Token 文件（或通过环境变量／JVM 参数配置），再接入 MCP 适配器。

## 1. 标准作业闭环

1. **发现能力与上下文**：先调用 `pigmee.capabilities`，读取 `server_id`、`world_id`、`entry_type`、`controller_id` 与 `supported_operations`；按 `next_offset` 翻页查看 `operation_descriptions` 的参数、资源、权限及验证字段。
2. **定位目标身体**：用 `{"request":{"summary":true}}` 调用 `pigmee.list`，将 `next_offset` 作为下一页的 `offset`，保持筛选条件不变。用 `pigmee.status` 确认有权控制的 `actor_id`、生命周期 `state`、死亡记录及当前控制来源。需要减少轮询时，HTTP 调用方可订阅 `GET /api/v1/events`（用 `Last-Event-ID` 在有界窗口内补取事件；收到 `resync_required` 时重新查询权威状态）。
3. **获取租约**：调用 `pigmee.acquire` 取得该身体的 `session_id` 和 `generation`；长作业可在 MCP 申请时设置 `auto_renew_seconds`（最多 600 秒），或手动发送 `pigmee.heartbeat`。手动顺序心跳用递增 `sequence` 代替 `request_id`，避免占用回执。续约时限结束后重新核对租约，作业完成立即释放。
4. **先观察再执行**：先通过 `pigmee.observe` / `pigmee.inspect` / `pigmee.menu` / `recipes.inspect` 核对现场与版本，再提交带唯一 `request_id` 的动作或任务；异步任务用 `pigmee.task_status` 跟踪结果。
5. **验收并清理**：完成后复查库存、方块/机器状态与产物，关闭打开的原生菜单并调用 `pigmee.release` 释放 AI 控制；完成阶段作业后可用 `pigmee.new_window` 释放自身 AI 控制并续开账本。

## 2. 租约、幂等与错误恢复

- **请求幂等**：普通世界修改请求携带当前 `server_id` 与唯一 `request_id`，建议同时绑定 `world_id`。相同 `request_id` 与相同参数重试返回原回执；修改同一 `request_id` 的参数会被拒绝。
- **单 tick 预算**：每只身体每 tick 仅一次普通作业预算；所有修改均以服务端权威结果为准。
- **人工优先**：玩家通过遥控器人工接管始终立即抢占 AI 控制；遇人工接管立刻停止提交修改，不得反复抢租。
- **重启诊断**：重启后可查询最近任务诊断；`INTERRUPTED` 保留重启前状态与已完成部分，`restored_diagnostic` 标识恢复记录。先读回现场和资源，再取新租约规划剩余步骤，保留旧请求用于诊断。

| 状态／错误码 | 含义 | 恢复策略 |
| --- | --- | --- |
| `BUSY` | 本身体当前 tick 预算已用完或有冲突动作 | 等待下一 tick 后换新 `request_id` 重试 |
| `RESPONSE_UNKNOWN` | HTTP 响应丢失或超时，服务端结果未知 | **切勿盲目发新点击／新请求**；先用 `pigmee.receipt` 或原样重试确认结果，再查当前库存与光标 |
| `REQUEST_CONFLICT` | 复用旧 `request_id` 但改了请求内容 | 查询原回执确认旧请求状态；如需新动作必须生成新 `request_id` |
| `STALE_SERVER` | 服务端重启、换账本窗口或 `world_id` 不匹配 | 重新调用 `pigmee.capabilities`、`pigmee.status` 与现场观察后再规划 |
| `STALE_SESSION` / `MANUAL_CONTROL` | 租约失效、换代或已被真人玩家接管 | 立即停止提交修改，保留诊断记录；人工接管场景等待真人结束控制 |
| `TARGET_CHANGED` | 目标方块／实体／配方哈希／菜单状态在执行前已变化 | 重新读取配方、菜单或现场目标后再构造新请求 |
| `CLIENT_REQUIRED` / `UI_UNAVAILABLE` | 需要客户端入口或操作者尚未用遥控器打开该猪咪菜单 | 切换到客户端网关（8766），并确认操作者已打开对应猪咪的遥控菜单 |
| `QUEUE_FULL` | 控制者回执或任务队列已满 | `reason: receipt_capacity` 时先核对本控制者的活动任务和回执，再用 `pigmee.new_window` 续开账本。队列忙时等待，UI 回执满时重新检查菜单 |

## 3. 观察、移动与原生现场作业

- **环境观察**：
  - `pigmee.observe` 分页读取附近已加载方块、实体、掉落物、环境与猪咪独立库存；方块与实体使用各自独立分页游标。
  - `pigmee.inspect` 读取具体目标的原生 NBT、红石与流体；AE2 同坐标部件须指定世界方向 `face`（中心线缆用 `center`）。若 `nbt_truncated` 为真，仅以语义字段和实际操作读回作判断。
- **寻路与移动**：
  - 地面施工优先用 `pigmee.move_to` 提交同维度 64 格内目标并轮询 `pigmee.task_status`，需要中止时调用 `pigmee.cancel`。
  - 原生移动可上一级台阶，脚手架参与碰撞与寻路；路径变化时重新观察再规划。飞行身体优先切回地面模式或使用有限飞行输入。
- **放置、挖掘、使用与等待**：
  - 优先使用明确目标的 `pigmee.place`、`pigmee.break`、带 `kind` 的 `pigmee.interact` 或 `pigmee.interact_entity`（提交维度、坐标、世界方向、归一化命中点或观察到的实体 UUID），服务端按原生射线校验遮挡与触及距离。
  - 向机器顶面放置方块或部件时传 `sneaking: true`，并结合眼高与实际点击面定位；原生动作先选格再给有限朝向。
  - 挖掘、持续使用、等待和槽位转移返回 `task_id`，用 `pigmee.task_status` 跟踪并持续续约。`pigmee.use_item` 的 `release` 执行原生松手（如放箭），`cancel` 仅停止使用；等待机器可用 `pigmee.wait`（单任务上限 1200 tick）。

## 4. 容器、运行时配方与多步配置

- **容器与转移**：
  - 先用 `pigmee.menu` 读取独立 `menu_id`、修订号与槽位（`inventory_index` 指向猪咪背包，`semantic` 标识 AE2 空白样板、编码结果等原生槽），再调用 `pigmee.menu_click`；外部库存变动后必须重读。
  - 容器槽位转移（`pigmee.transfer`）前确认光标为空并读取最新修订号；失败或取消后根据实际已转移数量与库存规划剩余部分。关闭菜单或释放控制会自动结算猪咪光标物品。
- **运行时配方校验**：
  - 用 `recipes.inspect` 获取原生编码、实际数量、组件约束、机器验证字段与 `recipe_hash`（标签成员变化也会改变哈希）。
  - 手动合成与带配方 ID 的样板编码务必传入 `expected_recipe_hash`；遇到数据包重载会令未提交的 AE2 计划失效，已提交订单继续按原链接核对产物。
- **多步配置与 Mekanism**：
  - 现场存在 Mekanism 辐射时，先用 `pigmee.hazards` 检查环境辐射与装备防护，抢修后复查环境与身体剂量。
  - 单机侧面配置先用 `machine.describe` 读取朝向与当前侧面，提交旧值与期望值至 `machine.configure` 并核对读回的世界方向。
  - 批量配置先用 `configuration.describe` 选择 `ae2.settings` 或 `mekanism.sides`，填写模板中的 1–8 步并保留包版本、Mod 版本、机器族与每项旧值，再调用 `configuration.apply` 或 `pigmee.configure`；Mekanism 使用机器相对面，部分完成时逐项核对结果再规划剩余步骤。

## 5. AE2 终端、样板与自动合成

- 操作前确保猪咪已打开对应的原生 AE2 终端或样板管理终端菜单。
- **库存与合成**：先查询网络库存和运行时配方；网络物品必须使用查询返回的 `key_id`（保留完整组件身份）。自动合成按 `ae2.plan_craft`（检查缺料与计划）→ 对同一 `task_id` 调用 `ae2.craft` → 查询任务并核对真实产物的顺序执行；下单后可关闭菜单继续查任务，已结束记录可用 `ae2.forget_task` 清理。
- **样板与记忆卡**：
  - 样板编码使用猪咪背包中已有物品的槽位引用，空白样板取自原生终端槽位；加工／烧炼样板可传运行时 `recipe_id` 与已有输入槽引用，由服务端推导输出。样板管理终端通过发现得到的 `provider_id` 安装／取回（转移真实光标物品）。
  - 复制原生设置使用 `ae2.memory_card`：确认猪咪实际持有记忆卡，先 `capture` 再 `apply`，提交目标查询返回的版本、机器族与状态；升级卡仍消耗真实库存。
- **产线试生产验收**：施工完成后先读回机器朝向、物流连接及供能，再做小批量试生产并核对真实原料消耗与回网产物（如沙子烧玻璃核对煤、沙子消耗与玻璃入网）。未公布的机器能力应直接报告具体缺失项，不猜测或伪造结果。

## 6. 客户端辅助界面与跨入口切换

- **客户端辅助菜单**：需要借助客户端界面操作时，先由操作者在当前游戏连接用遥控器打开同一猪咪菜单，再从客户端入口调用 `pigmee.ui_inspect`（按需传 `screenshot: true` 获取有界 PNG 截图），携带返回的 `client_id`、`session_id`、`menu_id`、`revision`、`layout_revision` 与唯一 `request_id` 提交 `pigmee.ui_action`。
  - 点击限于可见原生槽位，拖动最多 16 个目标并逐步等待服务端确认。搜索、分页或窗口尺寸变化后须重新读取布局。检查 `ui_receipts_remaining`，额度用完且请求结算完毕后，重新调用 `pigmee.ui_inspect` 获取新的 `client_id`。
  - 未知第三方 GUI 优先使用其显式适配能力，按已知按钮语义操作。
- **跨入口控制转移**：同一所有者跨入口（如服务端 ↔ 客户端）时不能直接借用另一来源租约。先查询原请求结果，再从新入口携带旧 `session_id`、`generation` 与 `previous_controller_id` 显式调用 `pigmee.transfer_control`，成功后改用新代次。
- **离线策略**：服务端无人在线作业须服务器配置 `workstation.allowOfflineTasks = true` 与该凭据 `allow_offline: true` 同时开启；客户端断线会立即撤销该连接的租约。

## 7. 全服预算与监控指标

- 多身体并发遵守全服上限：**32 个原生任务**、**8 个寻路任务**、**每 tick 64 个作业身体**。
- 按需用 `pigmee.status` 查看任务、队列、区块加载与耗时统计；收到容量拒绝说明任务未启动，等待额度释放后再提交。观察者 TCP 流量包含本体背景通信，排查同步体积时以猪咪编码同步字节为准。

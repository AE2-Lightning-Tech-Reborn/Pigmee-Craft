---
name: pigmee-workstation
description: 通过猪咪工作站 MCP 操作 Minecraft 中已授权的猪咪代理，完成现场观察、原生交互与 AE2 作业，并核对实际结果。
---

# 猪咪工作站作业

先调用 `pigmee.capabilities`，读取当前 `server_id`、`world_id`、`entry_type` 和 `supported_operations`，按 `next_offset` 翻页查看 `operation_descriptions` 中的参数、资源、权限及验证字段，再用 `pigmee.list` 与 `pigmee.status` 确定有权控制的身体、死亡记录及控制来源。需要减少轮询时，HTTP 调用方也可订阅 `GET /api/v1/events`（通过 `Last-Event-ID` 在有界窗口内补取事件；收到 `resync_required` 时重新查询权威状态）。使用本 skill 前按 [接口说明](../../README.md) 配置 MCP 进程与本地 HTTP 凭据。

现场有 Mekanism 辐射时，先用 `pigmee.hazards` 查看环境与装备防护。现场抢修后复查环境辐射和身体剂量。配置机器前用 `machine.describe` 读取朝向和当前侧面设置，把原值与期望值一起提交至 `machine.configure`，最后核对读回的世界方向。

多项配置先用 `configuration.describe` 选择 `ae2.settings` 或 `mekanism.sides`，填写返回模板的 1–8 个步骤，保留包版本、Mod 版本、机器族和每项旧值，再提交 `configuration.apply` 或 `pigmee.configure`。Mekanism 使用机器相对面，实际世界方向从读回结果确认。部分完成后核对各步结果与现场，再规划剩余步骤。复制原生设置使用 `ae2.memory_card`，实际持有记忆卡后先 capture 再 apply，提交目标查询返回的版本、机器族与状态；升级仍消耗真实库存。

通过 `pigmee.acquire` 获得当前身体的 `session_id` 和 `generation`。修改请求保留唯一 `request_id` 和当前账本窗口 ID。每只身体每 tick 只有一次作业预算；`BUSY` 后等待下一 tick 再用新请求继续。重复相同请求返回原回执，修改同 ID 的参数会被拒绝。HTTP 响应未知时保留原请求，通过 `pigmee.receipt` 或相同请求确认结果。完成阶段作业后可用 `pigmee.new_window` 释放自己的 AI 控制并续开账本。服务端或窗口 ID、控制代次改变后，重新观察资源再制定下一步。

能力发现公布具体 `controller_id` 和入口来源。切换入口先查询原请求结果，再从新入口使用旧租约与 `previous_controller_id` 显式调用 `pigmee.transfer_control`，随后使用新代次；凭据或连接共享所有者时也不能直接借用另一来源的租约。服务端离线作业需要服务器策略和凭据均允许，客户端断线会撤销该连接的控制。

重启后可查询最近任务诊断。`INTERRUPTED` 保留重启前状态和完成部分，`restored_diagnostic` 标识恢复记录；结束状态仍保持原结果。先读回现场和资源，再取得新租约规划剩余作业，保留旧请求用于诊断。

用 `pigmee.observe` 分页读取附近已加载方块、实体、掉落物、环境与独立库存；方块和实体分别使用各自的分页游标。用 `pigmee.inspect` 读取具体目标的原生 NBT、红石和流体；AE2 同坐标部件须指定世界方向 `face`，中心线缆用 `center`。`nbt_truncated` 表示只返回了有界摘要，后续判断以语义字段和实际操作读回为依据。原生动作依照服务端视线定位：先选格，再给出有限的朝向和动作参数。放置、挖掘和工具使用由原生服务端规则结算。使用 `pigmee.menu` 获取独立菜单 ID、修订号与槽位，再提交 `pigmee.menu_click`；外部库存改变后先重新读取。关闭菜单与释放控制会结算猪咪的光标物品。

需要客户端辅助时，操作者先在当前游戏连接用遥控器打开同一猪咪菜单。从客户端入口调用 `pigmee.ui_inspect`，按需请求截图；用返回的 `client_id/session_id/menu_id/revision/layout_revision` 和唯一 `request_id` 提交 `pigmee.ui_action`。点击限于可见原生槽位，拖动最多 16 个目标并逐步等待服务端确认；搜索、分页及调整窗口后重新读取布局。辅助回执保留同一请求结果，`RESPONSE_UNKNOWN` 时先查询当前槽位与光标，不重新发起点击。服务端 `CLIENT_REQUIRED` 或当前界面 `UI_UNAVAILABLE` 表明需要实际客户端遥控菜单；未知第三方 GUI 使用其适配能力。

地面施工优先用 `pigmee.move_to` 提交同维度 64 格内的坐标目标，并轮询 `pigmee.task_status`。路径变更后重新观察再规划；用 `pigmee.cancel` 取消当前任务。原生移动可上一级台阶，施工脚手架也参与碰撞与寻路。飞行身体先切回地面模式，或用有限飞行输入。向机器顶面放置时使用 `sneaking: true`；依据身体眼高和实际目标面计算视线。菜单 `inventory_index` 指向猪咪背包，AE2 `semantic` 标识空白样板、编码结果等原生槽。

明确目标作业可直接调用 `pigmee.place`、`pigmee.break` 或带 `kind` 的 `pigmee.interact`，提交维度、坐标、世界方向与需要的归一化命中点；实体使用观察得到的 UUID。服务端按原生射线校验遮挡与触及距离。挖掘、持续使用、等待和槽位转移返回任务 ID，使用 `pigmee.task_status` 核对完成状态并持续续约。`pigmee.use_item` 的 release 会执行弓等物品的原生松手，cancel 只停止使用。容器转移先读取新菜单版本，确保光标为空，再提交实际来源、目标槽位与数量；失败或取消后查看实际已转移数量及库存，再规划剩余操作。等待机器时可用 `pigmee.wait`，每个任务最多 1200 tick。

AE2 操作要求猪咪已打开相应原生终端或供应器菜单。先查询网络库存和运行时配方；网络物品使用查询颁发的 `key_id`，保留组件身份。自动合成先提交 `ae2.plan_craft`，查询缺料和计划，再对同一 `task_id` 调用 `ae2.craft`，最后查任务并核对实际产物。编码使用猪咪库存中已有物品的槽位引用，空白样板来自原生终端槽位。样板管理终端使用发现得到的 `provider_id`；安装与取回均转移真实光标物品。

烧炼加工样板可以提供运行时 `recipe_id` 和已有输入槽引用，让服务端推导实际输出。施工后读回机器朝向、物流连接及供能，再试生产。例如沙子到玻璃流程需要真实炉子、煤、回收物流和已接网的供应器；下单后允许关闭菜单，继续查询同一任务并核对玻璃数量与沙子消费。

配方判断使用 `recipes.inspect` 的原生编码、实际数量、组件约束和机器验证字段。保存 `recipe_hash`，在手动合成或带配方 ID 的样板编码中提供 `expected_recipe_hash`；标签成员也参与物品候选哈希。收到 `TARGET_CHANGED` 后重新读取配方与现场，再创建新请求。数据包重载会使未提交的 AE2 计划失效，已提交订单继续查询原链接和真实产物。

长作业期间定期发送 `pigmee.heartbeat`。人工接管优先，遇到 `MANUAL_CONTROL` 或 `STALE_SESSION` 时停止提交修改，保留诊断记录。完成目标后核对库存、机器状态及产物，再关闭菜单并释放 AI 控制。合成任务关闭菜单后仍可查询，已结束的记录可用 `ae2.forget_task` 清理。未公布的机器操作应报告具体缺失能力；危险现场的验收还需核对实际环境状态。

多身体规划遵守全服 32 个原生任务、8 个寻路任务和每 tick 64 个作业身体的预算。用 `pigmee.status` 按需检查任务、队列、加载与计时指标；等待容量变化后提交新请求，已知的预算拒绝没有启动任务。观察者 TCP 流量包含其本体背景通信，编码同步字节用于比较猪咪的遥控状态和跨维度帧。

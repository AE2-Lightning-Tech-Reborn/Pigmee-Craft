---
name: pigmee-workstation
description: 通过猪咪工作站 MCP 操作 Minecraft 中已授权的猪咪代理，完成现场观察、原生交互与 AE2 作业，并核对实际结果。
---

# 猪咪工作站作业

先调用 `pigmee.capabilities`，读取当前 `server_id` 和 `supported_operations`，再用 `pigmee.list` 与 `pigmee.status` 确定有权控制的身体、死亡记录及控制来源。使用本 skill 前按 [接口说明](../../README.md) 配置 MCP 进程与本地 HTTP 凭据。

通过 `pigmee.acquire` 获得当前身体的 `session_id` 和 `generation`。修改请求保留唯一 `request_id` 和当前账本窗口 ID。每只身体每 tick 只有一次作业预算；`BUSY` 后等待下一 tick 再用新请求继续。重复相同请求返回原回执，修改同 ID 的参数会被拒绝。HTTP 响应未知时保留原请求，通过 `pigmee.receipt` 或相同请求确认结果。完成阶段作业后可用 `pigmee.new_window` 释放自己的 AI 控制并续开账本。服务端或窗口 ID、控制代次改变后，重新观察资源再制定下一步。

用 `pigmee.observe` 分页读取附近已加载方块与独立库存。原生动作依照服务端视线定位：先选格，再给出有限的朝向和动作参数。放置、挖掘和工具使用由原生服务端规则结算。使用 `pigmee.menu` 获取独立菜单 ID、修订号与槽位，再提交 `pigmee.menu_click`；外部库存改变后先重新读取。关闭菜单与释放控制会结算猪咪的光标物品。

AE2 操作要求猪咪已打开相应原生终端或供应器菜单。先查询网络库存和运行时配方；网络物品使用查询颁发的 `key_id`，保留组件身份。自动合成先提交 `ae2.plan_craft`，查询缺料和计划，再对同一 `task_id` 调用 `ae2.craft`，最后查任务并核对实际产物。编码使用猪咪库存中已有物品的槽位引用，空白样板来自原生终端槽位。样板管理终端使用发现得到的 `provider_id`；安装与取回均转移真实光标物品。

长作业期间定期发送 `pigmee.heartbeat`。人工接管优先，遇到 `MANUAL_CONTROL` 或 `STALE_SESSION` 时停止提交修改，保留诊断记录。完成目标后核对库存、机器状态及产物，再关闭菜单并释放 AI 控制。合成任务关闭菜单后仍可查询，已结束的记录可用 `ae2.forget_task` 清理。未公布的机器操作应报告具体缺失能力；危险现场的验收还需核对实际环境状态。

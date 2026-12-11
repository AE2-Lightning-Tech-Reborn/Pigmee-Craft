---
navigation:
  title: 携带袋、停驻与死亡找回
  icon: pigmeecraft:pigmee_carrier
  position: 30
  parent: pigmeecraft:workstation/index.md
item_ids:
  - pigmeecraft:pigmee_carrier
---

# 携带袋、停驻与死亡找回

<ItemImage id="pigmeecraft:pigmee_carrier" scale="3" />

使用 <ItemLink id="pigmeecraft:pigmee_carrier" /> 可以将自己激活的猪咪打包带走并跨维度重新部署；装入猪咪后，携带袋图标会变为探出头的猪咪样式。

<RecipeFor id="pigmeecraft:pigmee_carrier" />

## 打包与跨维度部署

1. **打包回收**：手持空的 <ItemLink id="pigmeecraft:pigmee_carrier" /> 右键附近自己的活动猪咪，立即结束其接管并完整保存 UUID、背包、末影箱、护甲、Curios 饰品与生命状态。
2. **携带与部署**：带着装有猪咪的携带袋前往任意已加载维度（如主世界、下界或末地），对着有足够空间的方块表面右键即可将其部署出来。
3. **继续遥控**：部署后携带袋变空，原先绑定该猪咪的 <ItemLink id="pigmeecraft:pigmee_remote_control" /> 无需重新绑定即可直接接管。每份携带凭据仅生效一次，防止重复复制。

## 自动停驻与数量上限

- **自动停驻**：无人接管的活动猪咪在经过空闲宽限（默认 `workstation.idleGraceTicks = 1200` 刻，约 60 秒）后会自动保存并停驻，释放其区块加载；再次右键遥控器即可原地唤醒。
- **持有上限**：默认每名玩家最多同时拥有 **8 只**未死亡的工作站猪咪，全服最多同时运行 **64 只**（可在 `config/pigmeecraft-common.toml` 调整）。已死亡的记录不占用额度。

## 死亡通知与遗物找回

- **坐标通知**：工作站猪咪死亡后会保留死亡维度、坐标与原因；默认向在线玩家发送可点击复制坐标的消息（可关闭 `workstation.broadcastDeaths`），即便关闭广播，正在手动遥控该猪咪的控制者仍会收到专用死亡通知并安全退控。
- **分批领取遗物**：对死亡猪咪绑定的遥控器**普通右键**可再次查看死亡位置；**潜行右键**可把存档中保留的物品（如开启死亡不掉落的背包与装备、末影箱物品以及 Curios 保留饰品）分批领取到你的主背包。若背包空间不足，腾出空位后继续潜行右键即可。
- **尸体模组兼容**：安装 Corpse 且开启仅所有者可打开时，猪咪所有者可以直接打开其死亡猪咪的遗体拾取掉落物。

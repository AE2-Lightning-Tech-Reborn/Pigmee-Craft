---
navigation:
  title: 猪咪跑步轮
  icon: pigmeecraft:pigmee_running_wheel
  position: 0
  parent: pigmeecraft:integrations/create/index.md
item_ids:
  - pigmeecraft:pigmee_running_wheel
---

# 猪咪跑步轮

<BlockImage id="pigmeecraft:pigmee_running_wheel" scale="3" />

<ItemLink id="pigmeecraft:pigmee_running_wheel" /> 是一种由普通猪咪驱动的旋转动力源。手持普通 <ItemLink id="pigmeecraft:pigmee_fumo" /> 右键放入轮内，再从两侧轴心连接传动轴即可输出应力；空轮不产生动力，放入的猪咪不会被消耗。

<RecipeFor id="pigmeecraft:pigmee_running_wheel" />

## 动力档位与喂食加速

以下为默认配置下的输出规格：

| 运行状态 | 转速 | 总应力容量 | 持续时间 |
| --- | --- | --- | --- |
| 普通跑步 | 32 RPM | 256 SU | 持续 |
| 喂食普通胡萝卜 | 64 RPM | 512 SU | 5 分钟 |
| 喂食 <ItemLink id="pigmeecraft:honey_glazed_carrot" /> | 96 RPM | 1,536 SU | 10 分钟 |
| 喂食金胡萝卜 | 128 RPM | 4,096 SU | 10 分钟 |
| 胡萝卜钓竿诱导 | 128 RPM | 4,096 SU | 30 分钟 |

- 普通跑步与普通胡萝卜档的单位应力跟随 Create 手摇曲柄配置；蜜渍胡萝卜档固定为 **16 SU/RPM**；金胡萝卜与胡萝卜钓竿档固定为 **32 SU/RPM**。
- 再次喂食同类食物会刷新持续时间；更高档食物可覆盖低档食物，反向操作无效且不消耗食物。

## 诱导与罢工机制

- **触发诱导**：手持胡萝卜钓竿右键运行中的跑步轮，每次成功诱导消耗 **1 点耐久**（受耐久附魔影响，创造模式不消耗）。诱导期间不可刷新计时，也不可用食物覆盖。
- **罢工惩罚**：30 分钟诱导结束后，猪咪进入 **10 分钟罢工状态**。罢工期间不仅停止输出动力，还会产生 **32 SU/RPM** 的负面应力负载（例如外部网络以 128 RPM 带动时将消耗 4,096 SU）。
- **解除罢工**：在罢工期间喂食 **1 根普通胡萝卜** 可立即复工并恢复为 32 RPM 普通跑步（无加速）；喂食 **1 根 <ItemLink id="pigmeecraft:honey_glazed_carrot" />** 则可直接复工并立即进入 96 RPM / 10 分钟的蜜渍胡萝卜加速。金胡萝卜与胡萝卜钓竿无法解除罢工。等待 10 分钟自然结束也会恢复普通跑步。

## 取出与计时规则

- **取出方式**：潜行空手右键取出猪咪（背包满则掉落）；拆除跑步轮同样会返还猪咪。
- **状态保存**：普通食物加速在取出后清除，但**胡萝卜钓竿诱导与罢工计时记录在猪咪本体上**，更换跑步轮或将猪咪摆成玩偶均无法重置。
- **计时基准**：按服务器运行刻计时；区块卸载期间继续计时，服务器关闭暂停，睡觉或更改昼夜时间不会跳过等待。

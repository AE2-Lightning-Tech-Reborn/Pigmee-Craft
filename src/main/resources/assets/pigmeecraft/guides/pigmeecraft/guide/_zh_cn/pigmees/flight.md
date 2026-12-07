---
navigation:
  title: 飞天猪咪
  icon: pigmeecraft:flying_pigmee_fumo
  position: 0
  parent: pigmeecraft:pigmees/index.md
item_ids:
  - pigmeecraft:wooden_pigmee_wings
  - pigmeecraft:winged_pigmee_fumo
  - pigmeecraft:flying_pigmee_fumo
---

# 飞天猪咪

<BlockImage id="pigmeecraft:flying_pigmee_fumo" scale="3" />

<ItemLink id="pigmeecraft:flying_pigmee_fumo" /> 佩戴后可提供受限速度的创造模式飞行，适合在建造、布线与探索时稳定悬停。

## 第一步：制作并安装木棍翅膀

先合成 <ItemLink id="pigmeecraft:wooden_pigmee_wings" />：

<Recipe id="pigmeecraft:wooden_pigmee_wings" />

1. 将一只普通 <ItemLink id="pigmeecraft:pigmee_fumo" /> 放置在世界中。
2. 手持 <ItemLink id="pigmeecraft:wooden_pigmee_wings" /> 右键该猪咪，为其装上翅膀，转化为 <ItemLink id="pigmeecraft:winged_pigmee_fumo" />。

> 此时翅膀尚未激活，直接佩戴不会获得飞行能力。

## 第二步：完成高空坠落试炼

1. 破坏并拾取 <ItemLink id="pigmeecraft:winged_pigmee_fumo" />，携带至**当前维度建筑高度上限附近**（`maxBuildHeight - 1` 及以上，例如主世界 `Y ≥ 319`）。
2. 将其作为**单个物品**丢出，令这件掉落物连续下落至当前维度最底层（`minBuildHeight + 1.25` 及以下；在主世界中落到最底层基岩的上表面即可，无需破坏基岩）。
3. 达成条件后，掉落物会在底部立即转化为 <ItemLink id="pigmeecraft:flying_pigmee_fumo" />，并自动返还给丢出者。

### 试炼判定规则

- **单次连续坠落**：途中若触地停下、被实体拾取、跨维度，或被其他手段直接传送/位移，本次试炼立即失效，坠落进度不可分段累计。
- **返还保障**：若丢出者背包已满，激活后的飞天猪咪会直接生成在玩家身旁；若丢出者当时离线，它会原地无敌悬停并等待玩家重新上线且所在区块加载后自动交付。

## 佩戴与飞行参数

将 <ItemLink id="pigmeecraft:flying_pigmee_fumo" /> 放入**原版头盔槽**，双击跳跃即可起飞。放置在快捷栏或背包中不会生效。

| 项目 | 数值 / 说明 |
| --- | --- |
| 水平飞行速度 | 正常创造飞行的 **1/4** |
| 上升与下降速度 | 正常创造飞行的 **1/4** |
| 摘下后的处理 | 仅移除猪咪赋予的飞行能力，不影响其他模组或游戏模式提供的飞行 |

<OptionalSection modId="curios">

- **Curios API 联动**：可放入 Curios 的**功能性头部槽**生效；外观槽仅显示玩偶模型，不授予飞行能力。

</OptionalSection>

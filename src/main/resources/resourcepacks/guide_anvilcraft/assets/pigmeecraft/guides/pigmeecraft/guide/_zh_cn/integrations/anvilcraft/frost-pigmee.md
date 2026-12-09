---
navigation:
  title: 浮霜猪咪
  icon: pigmeecraft:frost_pigmee_fumo
  position: 20
  parent: pigmeecraft:integrations/anvilcraft/index.md
item_ids:
  - pigmeecraft:frost_pigmee_fumo
---

# 浮霜猪咪

<BlockImage id="pigmeecraft:frost_pigmee_fumo" scale="3" />

<ItemLink id="pigmeecraft:frost_pigmee_fumo" /> 提供冻伤免疫、自动熄火，以及随附魔等级增长的空手攻击加成。

## 锻造升级

在锻造台中，以[皇家猪咪](royal-pigmee.md)为基底，配合 <ItemLink id="anvilcraft:frost_metal_upgrade_smithing_template" /> 与 <ItemLink id="anvilcraft:frost_metal_block" /> 升级而成。

<RecipeFor id="pigmeecraft:frost_pigmee_fumo" />

## 效果与机制

- **佩戴**：
  - 免疫所有冻伤，并持续清除结冰进度。
  - 持续扑灭身上的火焰。
  - 可直接在细雪表面行走而不下陷。
- **空手附魔增伤**：可接受任意附魔。**主手空手**近战攻击（非激流冲刺状态）时，背包中所有浮霜猪咪（含浮霜模式下的超限猪咪）的**总附魔等级**每 1 级提供 **+1 点攻击伤害**；主手持有任意物品时该加成不生效。
- **携带副作用**（位于背包、快捷栏或佩戴时均会触发）：在主世界的**降雪群系**中，每秒受到 **1 点魔法伤害** 并获得 **缓慢 I**。
- **摆放**：直接右键方块即可放置。每秒将半径 **3 格** 球形范围内的水冻结为冰，并对范围内可被冻伤且未佩戴浮霜（或浮霜模式超限）猪咪的生物造成 **1 点冻伤**。

<OptionalSection modId="curios">

- **Curios API**：佩戴防护、携带副作用以及空手附魔总等级统计均包含 **Curios 功能性头部槽**（不含外观槽）。

</OptionalSection>

与[余烬猪咪](ember-pigmee.md)共同锻造可获得[超限猪咪](transcendent-pigmee.md)。

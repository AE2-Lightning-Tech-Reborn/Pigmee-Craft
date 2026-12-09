---
navigation:
  title: 皇家猪咪
  icon: pigmeecraft:royal_pigmee_fumo
  position: 0
  parent: pigmeecraft:integrations/anvilcraft/index.md
item_ids:
  - pigmeecraft:royal_pigmee_fumo
---

# 皇家猪咪

<BlockImage id="pigmeecraft:royal_pigmee_fumo" scale="3" />

<ItemLink id="pigmeecraft:royal_pigmee_fumo" /> 是铁砧工艺猪咪进阶线的起点，兼具村民交易优惠、战斗辅助与锻造模板替代功能。

## 合成方式

使用 <ItemLink id="anvilcraft:royal_steel_upgrade_smithing_template" /> 与 <ItemLink id="anvilcraft:royal_steel_block" /> 无序合成。

<RecipeFor id="pigmeecraft:royal_pigmee_fumo" />

## 效果一览

| 触发条件 | 效果 |
| --- | --- |
| 佩戴 | 村民每笔交易的主报价减免 `max(1, 原价 / 5)`（约 20%，至少减 1）。 |
| 佩戴 | 使用激流三叉戟冲刺时，冲刺伤害额外 **+4 点**。 |
| 佩戴 | 使原版头盔槽的护甲耐久损耗归零。 |
| 手持或佩戴 | 吸引 **10 格** 内具备视线接触且未处于交易、睡眠或惊慌状态的村民前来靠近。 |

- 佩戴效果默认作用于原版头盔槽。

<OptionalSection modId="curios">

- **Curios API**：佩戴在 **Curios 功能性头部槽** 同样生效（可借此保护原版头盔槽内的头盔不掉耐久）；外观槽不生效。详见[佩戴与饰品槽](../curios/equipment.md)。

</OptionalSection>

## 锻造模板替代

- 可在锻造台中替代 <ItemLink id="anvilcraft:royal_steel_upgrade_smithing_template" /> 或 <ItemLink id="minecraft:netherite_upgrade_smithing_template" /> 使用。
- 在原版锻造台中使用时会正常消耗，在皇家锻造台等不消耗模板的锻造台中则会保留。

## 后续升级

可在锻造台中进一步升级为[余烬猪咪](ember-pigmee.md)或[浮霜猪咪](frost-pigmee.md)。

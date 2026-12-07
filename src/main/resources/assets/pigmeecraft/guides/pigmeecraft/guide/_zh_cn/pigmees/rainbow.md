---
navigation:
  title: 彩虹猪咪
  icon: pigmeecraft:rainbow_pigmee_fumo
  position: 10
  parent: pigmeecraft:pigmees/index.md
item_ids:
  - pigmeecraft:rainbow_pigmee_fumo
  - pigmeecraft:dye_base
---

# 彩虹猪咪

<BlockImage id="pigmeecraft:rainbow_pigmee_fumo" scale="3" />

<ItemLink id="pigmeecraft:rainbow_pigmee_fumo" /> 是可重复使用的染色催化剂，可用于制作全部 16 色染料、为可染色物品单件循环换色或四件定向染色，以及合成[猪咪建材](../building/materials.md)。参与合成后彩虹猪咪始终保留在原位，且完整保留目标物品的名称、附魔与容器内容。

## 获取方式

1. 将普通 <ItemLink id="pigmeecraft:pigmee_fumo" /> 放入铁砧，命名为 `jeb_`。
2. 在工作台中将命名为 `jeb_` 的猪咪与八种彩虹色染料合成，得到 <ItemLink id="pigmeecraft:rainbow_pigmee_fumo" />。

<RecipeFor id="pigmeecraft:rainbow_pigmee_fumo" />

## 用法一：单件循环换色

在任意合成栏（包括背包 2×2 合成栏）中放入 **1 只彩虹猪咪 + 1 件可染色物品**，每次可将物品切换为色序中的下一种颜色：

> 白 → 橙 → 品红 → 淡蓝 → 黄 → 黄绿 → 粉红 → 灰 → 淡灰 → 青 → 紫 → 蓝 → 棕 → 绿 → 红 → 黑 → 白

- **无色起始**：玻璃、陶瓦、未染色潜影盒等无色物品首次换色会变为白色。
- **不可堆叠物品**：皮革护甲、盾牌等不可堆叠的可染色物品均支持单件循环换色；混合色皮革会从最接近的 16 色基准继续向后循环。

## 用法二：四件定向染色

1. 将 <ItemLink id="pigmeecraft:rainbow_pigmee_fumo" /> 置于工作台正中央。
2. 参照[十六色染料配方](dyes.md)中目标颜色的摆放位置，将配方里的 4 个 <ItemLink id="pigmeecraft:dye_base" /> 替换为 **4 件相同的可染色物品**。
3. 摆放位置须与目标颜色配方严格一致，不会自动旋转或镜像。

> 四件物品必须可堆叠且数据完全一致（包含自定义名称、附魔与容器数据）；不可堆叠物品请使用单件循环换色。

## 用法三：批量制作染料

先合成 <ItemLink id="pigmeecraft:dye_base" />，再与彩虹猪咪按固定位置摆法合成，每次产出 4 份对应颜色染料。完整摆法请参阅[十六色染料配方](dyes.md)。

<Row>
  <RecipesFor id="pigmeecraft:dye_base" />
  <Recipe id="pigmeecraft:rainbow_dye/pink" />
</Row>

## 支持染色的物品范围

- 所有原版 16 色方块与物品、猪咪彩色素板/框板及台阶。
- 任意按物品 ID 规范提供完整 16 色变体的模组物品。
- **无色变体识别**：自动根据当前已加载的染色配方（同种物品 `n` 件 + 染料 → 对应颜色物品 `n` 件，输入输出数量一致）识别可从无色起步的物品；若同一原料存在多种歧义目标则不自动匹配。数据包重载后会自动刷新识别列表。

<OptionalSection modId="ae2">

- **Applied Energistics 2**：支持全部 AE2 彩色线缆，透明线缆首次换色变为白色。

</OptionalSection>

<OptionalSection modId="ae2,ae2lt">

- **AE2 Lightning Tech**：同样支持过载线缆的循环与定向换色。

</OptionalSection>

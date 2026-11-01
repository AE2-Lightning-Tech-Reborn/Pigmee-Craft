---
navigation:
  title: 彩虹猪咪染色
  icon: pigmeecraft:rainbow_pigmee_fumo
  position: 10
  parent: pigmeecraft:pigmees/index.md
item_ids:
  - pigmeecraft:rainbow_pigmee_fumo
  - pigmeecraft:dye_base
---

# 彩虹猪咪染色

彩虹猪咪可以制作染料，也能给已有物品换色。合成后猪咪保留在原位，物品的名称、附魔和储存内容会保留。

## 获取彩虹猪咪

<OptionalSection modId="ae2lt">

将普通猪咪命名为 `jeb_`，再让已放置的猪咪或其掉落物受到雷击，即可转化为彩虹猪咪。

</OptionalSection>

<OptionalSection modId="!ae2lt">

当前环境不提供彩虹猪咪的生存获取途径，可从创造物品栏取得。它的染色功能仍然可用；AE2 Lightning Tech 联动提供雷击获取方式。

</OptionalSection>

## 单件循环换色

在任意合成栏中放入**一只彩虹猪咪 + 一件可染色物品**，每次将一件物品变为下一个颜色，背包的 2×2 合成栏也可使用。

白 → 橙 → 品红 → 淡蓝 → 黄 → 黄绿 → 粉红 → 灰 → 淡灰 → 青 → 紫 → 蓝 → 棕 → 绿 → 红 → 黑 → 白。

无色物品第一次变为白色，例如玻璃、陶瓦和未染色潜影盒。皮革装备、盾牌及不可堆叠的可染色物品也能逐件换色；混合色皮革从最接近的 Minecraft 颜色继续循环。

## 四件指定颜色

将彩虹猪咪放在工作台中央，查看下方所需颜色的染料配方，把其中的**四个染料基底换成四件相同物品**。位置保持一致，不会自动旋转或镜像。

四件物品必须可堆叠且数据一致，包含名称、附魔和保存的数据；不可堆叠的物品请逐件换色。

## 染料

<RecipeFor id="pigmeecraft:dye_base" />

<Recipe id="pigmeecraft:rainbow_dye/pink" />

四个染料基底按对应位置产出四份染料。其他颜色的摆法见[十六色染料配方](dyes.md)。

## 支持范围

支持原版彩色方块、猪咪彩色板材和台阶，以及能按物品 ID 识别完整 16 色变体的模组物品。

<OptionalSection modId="ae2">

支持 AE2 彩色线缆，透明线缆第一次变为白色。

</OptionalSection>

<OptionalSection modId="ae2lt">

同时支持 AE2 Lightning Tech 的过载线缆。

</OptionalSection>

无色版本按当前已加载的染色配方识别：同一种物品 n 件＋染料 → 对应颜色物品 n 件，输入输出数量必须相同。若同一种原料能变成多种不同类型，则不自动选择。数据包重载后会重新识别。

八块圆石围住彩虹猪咪，可制作八块[猪咪建材](../building/materials.md)。

---
navigation:
  title: 余烬猪咪
  icon: pigmeecraft:ember_pigmee_fumo
  position: 10
  parent: pigmeecraft:integrations/anvilcraft/index.md
item_ids:
  - pigmeecraft:ember_pigmee_fumo
---

# 余烬猪咪

<BlockImage id="pigmeecraft:ember_pigmee_fumo" scale="3" />

<ItemLink id="pigmeecraft:ember_pigmee_fumo" /> 蕴含余烬烈焰之力，可用于手持喷火、借火修甲与融化冰雪，但在炎热环境中携带会承受负面代价。

## 锻造升级

在锻造台中，以[皇家猪咪](royal-pigmee.md)为基底，配合 <ItemLink id="anvilcraft:ember_metal_upgrade_smithing_template" /> 与 <ItemLink id="anvilcraft:ember_metal_block" /> 升级而成。

<RecipeFor id="pigmeecraft:ember_pigmee_fumo" />

## 主动使用与摆放

- **喷火**：长按右键向视线方向持续喷射最远 **6 格** 的火焰（遇固体方块或水阻断），点燃沿途生物 **4 秒**。
- **摆放**：**潜行右键** 方块放置。放置后发出 **5 级光照**，并每秒清除半径 **3 格** 球形范围内的雪、雪块与细雪，将冰、浮冰、蓝冰、霜冰融化为水（在超热维度中直接蒸发为空气）。

## 佩戴、携带与猪灵交互

- **佩戴（免损与修甲）**：受到火焰或熔岩伤害时，全身护甲不消耗耐久；实际受到火焰或熔岩伤害后，为全身受损护甲各恢复 **1 点耐久**（冷却 **1 秒**）。
- **携带副作用**（位于背包、快捷栏或佩戴时均会触发）：
  - **下界**：持续着火，且受到的火焰类伤害翻倍（**×2**）。
  - **主世界炎热、干燥或丛林群系**：持续获得 **虚弱 I**。
- **猪灵交互**：丢在地上会吸引未佩戴余烬猪咪的猪灵前来拾取并戴在头上（原有头盔会完整掉落，猪咪死亡必掉）。在下界佩戴余烬猪咪的猪灵同样会持续着火并承受双倍火伤。

<OptionalSection modId="curios">

- **Curios API**：佩戴效果识别 **Curios 功能性头部槽**（不识别外观槽）；携带副作用同样会检查功能性头部槽。

</OptionalSection>

与[浮霜猪咪](frost-pigmee.md)共同锻造可获得[超限猪咪](transcendent-pigmee.md)。

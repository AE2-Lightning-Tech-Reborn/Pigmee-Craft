---
navigation:
  title: 猪咪储罐
  icon: pigmeecraft:pigmee_tank
  position: 20
  parent: pigmeecraft:building/index.md
item_ids:
  - pigmeecraft:pigmee_tank
---

# 猪咪储罐

<BlockImage id="pigmeecraft:pigmee_tank" scale="3" />

<ItemLink id="pigmeecraft:pigmee_tank" /> 是流体版本的猪咪银行，可保管单种流体，最大本金容量为 **8,192 B（8,192,000 mB）**。

## 合成方式

将 **空的** <ItemLink id="pigmeecraft:pigmee_bank" /> 与 **炼药锅** 无序合成即可获得猪咪储罐；仍存有余款的银行不能参与合成。

<ItemGrid>
  <ItemIcon id="pigmeecraft:pigmee_bank" />
  <ItemIcon id="minecraft:cauldron" />
  <ItemIcon id="pigmeecraft:pigmee_tank" />
</ItemGrid>

<OptionalSection modId="ae2">

- **Applied Energistics 2 联动**：也可用空的 AE2 陨石储罐（Sky Stone Tank）替代炼药锅参与合成。

</OptionalSection>

## 托管与返还规则

猪咪储罐与[猪咪银行](bank.md)共用完全一致的费率与结算机制：

- **即时保管费**：存入即收取 **50%**，默认 10 个游戏日达到 80%，随后逐步趋近 95%。
- **容量占用**：容量上限按**剩余本金**计算，因此存满 8,192 B 本金并不等于能够立刻取出满罐流体。
- **拆除结算**：拆除时按当时可取量结算并保留在掉落的储罐中，重放后领取不再收费或计息。

## 流体存取方式

- **交互方式**：支持手持桶右键方块、界面内容器槽位点击、Shift 点击背包流体容器，以及从方块任意一面接入流体管道。
- **整桶与零头**：用空桶取出至少需要 **1,000 mB 可取量**。刚存入 1 桶流体时可取量约 500 mB，暂时无法直接装回一满桶，此时可通过流体管道按整数 mB 提取。
- **清除尾数**：不足 1 mB 的小数本金会保留，可继续注入同种流体累计，或在界面中手动清除尾数以更换流体种类。

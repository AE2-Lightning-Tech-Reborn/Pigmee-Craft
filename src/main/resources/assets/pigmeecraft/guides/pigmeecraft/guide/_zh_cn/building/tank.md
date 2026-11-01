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

单种流体，容量 **8192 B = 8192000 mB**，按剩余本金占用容量。保管费、返还比例、等待和拆除结算规则与[猪咪银行](bank.md)相同：**存入立即收取 50% 保管费**。

## 合成

空猪咪银行与炼药锅无序合成；有余款的银行不能用于合成。

<ItemGrid>
  <ItemIcon id="pigmeecraft:pigmee_bank" />
  <ItemIcon id="minecraft:cauldron" />
  <ItemIcon id="pigmeecraft:pigmee_tank" />
</ItemGrid>

<OptionalSection modId="ae2">

也可用空的 AE2 陨石储罐替代炼药锅。

</OptionalSection>

## 流体交互

支持右键桶、界面容器按钮、Shift 点击背包容器，以及各面的流体管道接口。

一桶需要至少 **1000 mB 可取量**。刚存入一桶后，可取量只有约半桶，暂时无法取出完整一桶；不足一桶的余额可用管道提取。

流体按整数 mB 取出，小数本金保留。可追加同种流体，或手动清除尾数以更换种类。存满本金不等于能立刻取出满罐流体。

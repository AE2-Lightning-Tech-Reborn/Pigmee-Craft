---
navigation:
  title: 猪咪存储
  icon: pigmeecraft:pigmee_storage_cell
  position: 0
  parent: pigmeecraft:integrations/ae2/index.md
item_ids:
  - pigmeecraft:pigmee_item_cell_housing
  - pigmeecraft:pigmee_storage_component
  - pigmeecraft:pigmee_storage_cell
  - pigmeecraft:advanced_pigmee_storage_cell
---

# 猪咪存储

猪咪存储元件用于 AE2 的物品存储，放入 ME 驱动器或 ME 箱即可使用。

| 参数 | 数值 |
| --- | --- |
| 总容量 | 256 B |
| 种类上限 | 16 种物品 |
| 每种类型开销 | 8 B |

字节容量包含种类开销，因此不是固定能装 256 件。物品越杂，留给数量的空间越少。

## 合成

<RecipeFor id="pigmeecraft:pigmee_item_cell_housing" />

<RecipeFor id="pigmeecraft:pigmee_storage_component" />

<RecipeFor id="pigmeecraft:pigmee_storage_cell" />

## 高级猪咪存储元件

高级元件提供 **256 KiB（262,144 字节）、256 种物品**，每种类型占用 512 字节。胡萝卜也占用正常的物品容量和种类。

装入正在运行的 ME 驱动器或 ME 箱后，每累计 20 个运行刻，吃掉**本元件内胡萝卜总量的 1%，向上取整，至少 1 根**。例如 101 根吃 2 根，100 根吃 1 根。没有一组上限，可以储存更多口粮；同一网络的其他元件不会代为供粮。

**吃完最后一根，或扣粮时已经没有胡萝卜，猪咪会死亡，元件和全部物品永久销毁，不会掉落返还。** 金胡萝卜不作为口粮。请先用 ME IO 端口灌入胡萝卜，或在插入前准备好自动供粮。

断电、取出、区块卸载时暂停，不补扣离线时间；已经累计的不足一秒计时随元件保存。使用内部电池供电的 ME 箱也会扣粮。空元件可以按 AE2 的方式拆回合成材料。

<RecipeFor id="pigmeecraft:advanced_pigmee_storage_cell" />

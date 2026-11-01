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

装入正在运行的 ME 驱动器或 ME 箱后，每累计 20 个运行刻，固定吃掉**本元件内的 1 根胡萝卜**。口粮总量只能保持在 **1～64 根**；不同名称的胡萝卜合并计算，同一网络的其他元件不会代为供粮。

**0 根会饿死，超过 64 根会撑死；元件和全部物品永久销毁，不会掉落返还。** 每个运行刻都会先检查口粮，超量不会先扣掉 1 根再放行。吃完最后一根也立即饿死。金胡萝卜不作为口粮。**新合成的元件默认内置 8 根胡萝卜，提供约 8 秒的运行缓冲。** 这些初始口粮也计入 64 根上限。空元件可先用 ME IO 端口装入 1～64 根胡萝卜，再放入运行中的驱动器／箱子；自动供粮必须避免超量。

断电、取出、区块卸载时暂停，不补扣离线时间；已经累计的不足一秒计时随元件保存。使用内部电池供电的 ME 箱也会扣粮。空元件可以按 AE2 的方式拆回合成材料。

<RecipeFor id="pigmeecraft:advanced_pigmee_storage_cell" />

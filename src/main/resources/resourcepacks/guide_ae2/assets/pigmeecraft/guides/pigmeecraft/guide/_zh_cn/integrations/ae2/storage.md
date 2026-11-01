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

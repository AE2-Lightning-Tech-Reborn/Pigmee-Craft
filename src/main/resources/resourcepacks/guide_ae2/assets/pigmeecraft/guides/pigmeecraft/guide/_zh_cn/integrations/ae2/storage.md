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

猪咪存储系列提供两档用于 AE2 ME 驱动器与 ME 箱的物品存储元件，均遵循 AE2 标准的空元件拆解方式。

## 规格对比

| 元件 | 总容量 | 种类上限 | 单种类型开销 | 维护要求 |
| --- | --- | --- | --- | --- |
| <ItemLink id="pigmeecraft:pigmee_storage_cell" /> | **256 B** | **16 种** | 8 B | 无 |
| <ItemLink id="pigmeecraft:advanced_pigmee_storage_cell" /> | **256 KiB** (262,144 B) | **256 种** | 512 B | 需持续维持 1–64 根胡萝卜口粮 |

> 字节容量包含种类开销，物品种类越杂，留给数量的可用字节越少。

## 基础元件合成

<Row>
  <RecipeFor id="pigmeecraft:pigmee_item_cell_housing" />
  <RecipeFor id="pigmeecraft:pigmee_storage_component" />
</Row>

<RecipeFor id="pigmeecraft:pigmee_storage_cell" />

## 高级猪咪存储元件

<RecipeFor id="pigmeecraft:advanced_pigmee_storage_cell" />

<ItemLink id="pigmeecraft:advanced_pigmee_storage_cell" /> 以极低造价提供大容量与高种类上限，但运行期间必须维持稳定的**普通胡萝卜**供应：

- **消耗速率**：装入运行中的 ME 驱动器或 ME 箱后，每累计 **1 秒（20 运行刻）** 固定消耗**本元件内**的 1 根普通胡萝卜。胡萝卜本身也会正常占用元件的字节与种类名额。
- **安全区间（1～64 根）**：仅计算本元件内存储的普通胡萝卜（不同命名合并计数；网络内其他元件不会代为供粮；金胡萝卜无效）。
- **毁灭惩罚**：**0 根会饿死，超过 64 根会撑死**。两种情况都会导致**元件及其中全部物品永久销毁**，不会掉落返还。
  > 判定在每个运行刻扣粮之前执行：存入超过 64 根会立即撑死，不会先吃掉 1 根再放行；吃掉最后一根后也会立即饿死。
- **初始缓冲与装载**：新合成的元件默认内置 **8 根胡萝卜**（约 8 秒缓冲，计入 64 根上限）。若元件已清空，请先通过 **ME IO 端口** 装入 1～64 根胡萝卜再插入运行中的驱动器或 ME 箱；搭建自动供粮时务必严格限制上限。
- **暂停机制**：断电、取出元件或区块卸载时暂停消耗，离线期间不补扣；不足 1 秒的已累计进度会随元件保存。使用内置电池运行的 ME 箱同样会正常扣粮。

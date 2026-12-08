---
navigation:
  title: 猪bee
  icon: minecraft:bee_spawn_egg
  position: 0
  parent: pigmeecraft:integrations/productive-bees/index.md
---

# 猪bee

## 获取与转化

手持 **1 只普通** <ItemLink id="pigmeecraft:pigmee_fumo" /> 喂食给任意**原版蜜蜂**，会消耗该猪咪并将蜜蜂转化为 Productive Bees 的 **猪bee**。创造模式物品栏中提供对应的刷怪蛋与蜜脾。

## 采粉与低产蜜脾

- **繁殖条件**：使用 <ItemLink id="pigmeecraft:honey_glazed_carrot" /> 繁殖。
- **采粉花源**：将 <ItemLink id="pigmeecraft:pigmee_core" /> 放入 Productive Bees 的**喂食台（Feeding Slab）**中。猪bee 会从中采粉且不会消耗核心；普通猪咪仅用于转化，不作为采粉花源。
- **蜂箱产出**：猪bee 在蜂箱中仅以极低基础概率（**2%**）产出**猪bee蜜脾**。
- **离心产物**（每块猪bee蜜脾，另产 **10 mB 蜂蜜**）：
  - **胡萝卜**：1 根（10%）
  - **粉红色羊毛**：1 块（4%）
  - <ItemLink id="pigmeecraft:dye_base" />：1 个（2%）
  - <ItemLink id="pigmeecraft:honey_glazed_carrot" />：1 根（2%）
  - <ItemLink id="pigmeecraft:pigmee_fumo" />：1 只（0.5%，稀有彩蛋）
- **渲染兼容**：本联动不强制依赖 GeckoLib；若环境中已安装 GeckoLib，猪bee 会自动采用对应的模型加载方式，玩法机制保持一致。

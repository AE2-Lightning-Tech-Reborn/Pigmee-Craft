---
navigation:
  title: 自动合成
  icon: pigmeecraft:pigmee_mentalmath_unit
  position: 10
  parent: pigmeecraft:integrations/ae2/index.md
item_ids:
  - pigmeecraft:pigmee_mentalmath_unit
  - pigmeecraft:pigmee_pattern_provider
  - pigmeecraft:pigmee_molecular_assembler
---

# 猪咪自动合成

## 口算单元

提供 **256 B 合成存储与一个基础执行线程**，连接到有供电的 ME 网络后，用于运行小型自动合成任务。

<OptionalSection modId="!ae2lt">

当前使用 AE2 原版合成 CPU 实现。

</OptionalSection>

<OptionalSection modId="ae2lt">

当前使用 AE2 Lightning Tech 的时间轮实现，基础容量与并行度保持上述规格。

</OptionalSection>

<RecipeFor id="pigmeecraft:pigmee_mentalmath_unit" />

## 样板供应器与装配室

将编码好的合成样板放入猪咪样板供应器，紧贴猪咪装配室放置，再接入 ME 网络。由终端发起任务，CPU 调度，供应器送出材料，装配室完成合成。

装配室速度固定，不提供升级卡槽。复杂配方与容量超限的任务需要更大的 AE2 合成系统。

<RecipeFor id="pigmeecraft:pigmee_pattern_provider" />

<RecipeFor id="pigmeecraft:pigmee_molecular_assembler" />

手动使用相邻容器合成，请查看[猪咪合成站](synthesis-station.md)。

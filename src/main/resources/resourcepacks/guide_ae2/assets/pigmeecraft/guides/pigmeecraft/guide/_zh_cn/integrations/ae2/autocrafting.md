---
navigation:
  title: 猪咪自动合成
  icon: pigmeecraft:pigmee_mentalmath_unit
  position: 10
  parent: pigmeecraft:integrations/ae2/index.md
item_ids:
  - pigmeecraft:pigmee_mentalmath_unit
  - pigmeecraft:pigmee_pattern_provider
  - pigmeecraft:pigmee_molecular_assembler
---

# 猪咪自动合成

猪咪自动合成套件提供一整套轻量级 AE2 自动合成设备，适合前期快速搭建小型合成网络。

<GameScene zoom="4" interactive={true}>
  <Block id="pigmeecraft:pigmee_mentalmath_unit" x="0" y="0" z="0" />
  <Block id="pigmeecraft:pigmee_pattern_provider" x="1" y="0" z="0" />
  <Block id="pigmeecraft:pigmee_molecular_assembler" x="2" y="0" z="0" />
  <BlockAnnotation x="0" y="0" z="0" color="#f2afcb">
    猪咪口算单元：提供 256 B 合成存储与 1 个基础线程
  </BlockAnnotation>
  <BlockAnnotation x="1" y="0" z="0" color="#f2afcb">
    猪咪样板供应器：存放编码样板并向相邻装配室发送材料
  </BlockAnnotation>
  <BlockAnnotation x="2" y="0" z="0" color="#f2afcb">
    猪咪装配室：接收材料并执行合成
  </BlockAnnotation>
  <IsometricCamera yaw="215" pitch="25" />
</GameScene>

## 猪咪口算单元

<ItemLink id="pigmeecraft:pigmee_mentalmath_unit" /> 接入供电正常的 ME 网络后，提供 **256 B 合成存储** 与 **1 个基础执行线程**，可用于调度小型自动合成任务。

<OptionalSection modId="!ae2lt">

- 当前环境使用 AE2 原版合成 CPU 机制运行。

</OptionalSection>

<OptionalSection modId="ae2lt">

- 当前环境已安装 AE2 Lightning Tech，口算单元底层采用时间轮调度实现，基础容量与并行规格保持不变。

</OptionalSection>

<RecipeFor id="pigmeecraft:pigmee_mentalmath_unit" />

## 猪咪样板供应器与装配室

将编码好的合成样板放入 <ItemLink id="pigmeecraft:pigmee_pattern_provider" />，并使其紧贴 <ItemLink id="pigmeecraft:pigmee_molecular_assembler" /> 放置后接入 ME 网络。在终端下单时，由合成 CPU 调度，供应器输出材料并交由装配室完成合成。

- **定位限制**：猪咪装配室运行速度固定，不提供升级卡槽。需要高并发或大字节预算的复杂配方，仍建议过渡到标准 AE2 合成系统。

<Row>
  <RecipeFor id="pigmeecraft:pigmee_pattern_provider" />
  <RecipeFor id="pigmeecraft:pigmee_molecular_assembler" />
</Row>

如需不依赖 ME 网络、直接聚合相邻箱子进行手动合成，请参阅[猪咪合成站](synthesis-station.md)。

---
navigation:
  title: 多维猪咪口算单元
  icon: pigmeecraft:big_pigmee_mentalmath_unit
  parent: pigmeecraft:integrations/lightning-tech/index.md
  position: 50
item_ids:
  - pigmeecraft:big_pigmee_mentalmath_unit
---

# 多维猪咪口算单元

<BlockImage id="pigmeecraft:big_pigmee_mentalmath_unit" scale="3" />

## 自动合成

接入供电正常且有空闲频道的 ME 网络，可运行 **1 份 BigInteger 精确订单**。合成存储和批量不限，每刻最多发配 **16,384 次**；加工速度取决于供应器和设备。

## 闭环与库存维持

通过天枢样板终端上传闭环样板并补种。单元提供 **576 个样板位**和独立种子库存，闭环成员样板由网络供应器提供。

右键单元后点击样板可取回背包；在天枢样板终端补种时，多余种子退回 ME 网络。

在天枢合成终端设置库存下限、上限和每次合成量，最多支持 **2,048 条库存维持规则**。

拆除时保留样板、种子和规则，并向 ME 网络退还材料。未退完的材料会在原单元重新放置并接通存储后继续退还。

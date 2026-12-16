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

接入有供电和空闲频道的 ME 网络即可单独工作。合成存储、批量和每刻 16,384 次发配的额度与多维天枢相同，可运行一份 BigInteger 精确订单。实际速度受供应器和加工设备限制。

## 闭环与库存维持

通过天枢样板终端上传闭环样板并补充种子。单元内置 **576 个闭环样板位**和独立的种子库存，成员样板仍需由网络中的供应器提供。

右键单元，点击要取回的闭环样板即可放回背包。之后在天枢样板终端再次补种，多余的种子会退回 ME 网络。

在天枢合成终端打开库存维持，设置物品的下限、上限与每次合成量。单元最多支持 **2,048 条规则**。

拆除后，样板、种子与规则随原单元保留。拆除时尝试退还材料。若网络无法接收，重新放置原单元并接好存储即可继续退款。

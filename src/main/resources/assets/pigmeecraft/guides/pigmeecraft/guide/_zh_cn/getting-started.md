---
navigation:
  title: 第一只猪咪
  icon: pigmeecraft:pigmee_core
  position: 0
  parent: pigmeecraft:index.md
item_ids:
  - pigmeecraft:pigmee_core
  - pigmeecraft:pigmee_fumo
  - pigmeecraft:honey_glazed_carrot
---

# 第一只猪咪

<ItemLink id="pigmeecraft:pigmee_fumo" /> 是整个模组的基础道具，既可作为装饰玩偶摆放或佩戴，也是解锁飞行、染色与各类联动设备的起点。默认配置下，玩家首次进入世界时会自动获赠一只普通猪咪。

## 获取猪咪核心

1. 准备一块 **铁块**，引导一只 **成年猪** 站立在铁块正上方。
2. 在猪的正上方放置 **铁砧**，使其自由下落并砸中成年猪。
3. 转化成功后，猪会消失并掉落一枚 <ItemLink id="pigmeecraft:pigmee_core" />。

> **小技巧**：用 8 瓶蜂蜜围绕 1 根胡萝卜合成 <ItemLink id="pigmeecraft:honey_glazed_carrot" />（返还空瓶）。食用后（满饱食也可吃）可解除中毒并获得 3 分钟 **猪猪之友**：不仅空手或手持任意方块就能吸引猪跟随，骑上有鞍的猪时也不再需要胡萝卜钓竿，可以直接用 WASD、视角与空格像骑马一样操控。

<Recipe id="pigmeecraft:honey_glazed_carrot" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:iron_block" x="0" y="0" z="0" />
  <Entity id="minecraft:pig" x="0.5" y="1" z="0.5" rotationY="180" />
  <Block id="minecraft:anvil" x="0" y="3" z="0" />
  <BlockAnnotation x="0" y="0" z="0" color="#f2afcb">
    成年猪必须站立在铁块上
  </BlockAnnotation>
  <BlockAnnotation x="0" y="3" z="0" color="#f2afcb">
    从上方落下铁砧砸中目标
  </BlockAnnotation>
  <IsometricCamera yaw="215" pitch="25" />
</GameScene>

> **注意事项**：仅将铁砧摆放在猪旁边不会触发转化；幼年猪也无法转化。转化过程不会额外掉落猪排。

## 合成普通猪咪

以 8 块粉红色羊毛围绕 1 枚 <ItemLink id="pigmeecraft:pigmee_core" /> 即可合成普通猪咪。

<Recipe id="pigmeecraft:pigmee_fumo" />

- **可重复使用**：<ItemLink id="pigmeecraft:pigmee_core" /> 属于非消耗型催化剂，合成完成后会保留在合成栏中，无需重复制作。

## 摆放与佩戴

- **世界摆放**：右键地面放置为装饰玩偶，支持含水；空手右键已摆放的猪咪可切换原地旋转状态。
- **头部佩戴**：可放入原版头盔槽佩戴于头顶；头顶旋转默认关闭，可在按键设置中绑定「切换头顶猪咪旋转」快捷键（或在客户端配置中）切换。普通猪咪不提供飞行能力，如需飞行请参阅[飞天猪咪](pigmees/flight.md)。

<OptionalSection modId="curios">

- **Curios API 联动**：可直接佩戴于头部饰品槽。飞行等被动能力仅在**功能槽**中生效，外观槽仅显示玩偶模型，详情见[佩戴与饰品槽](integrations/curios/equipment.md)。

</OptionalSection>

<OptionalSection modId="ae2,ae2lt">

- **AE2 Lightning Tech 联动**：佩戴猪咪时，自然生成的闪电会呈现为粉色，人工闪电保持原色，详情见[闪电感知](integrations/lightning-tech/lightning-and-research.md)。

</OptionalSection>

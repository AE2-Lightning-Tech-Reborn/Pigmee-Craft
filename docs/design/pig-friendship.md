# 猪猪之友

适用于 Minecraft 1.20.1 / Forge。效果 ID 为 `pigmeecraft:pig_friendship`。

## 获得效果

在工作台用 8 瓶蜂蜜围绕 1 根胡萝卜，合成蜜渍胡萝卜并取回 8 个空玻璃瓶。满饱食时仍可食用。食用会解除中毒并获得 3 分钟猪猪之友。有效时长按游戏刻计算，重复施加和喝牛奶清除遵循原版状态效果规则。

服务器管理员也可直接给予或清除效果。

```mcfunction
/effect give @s pigmeecraft:pig_friendship 180 0
/effect clear @s pigmeecraft:pig_friendship
```

## 跟随与骑乘

- 成年猪和幼猪会跟随持有该效果的玩家，双手可持任意物品。原版诱惑目标以 10 格为基础搜索距离，靠近至 2.5 格以内时停下。寻路、可见性、惊慌和繁殖沿用原版规则。
- 骑上有鞍的猪后，可以用前进、后退、左右移动和视角操控方向，按跳跃键起跳。猪可跨上 1 格高的台阶。效果结束后恢复胡萝卜钓竿操控。
- 蜜渍胡萝卜也是猪的诱惑与繁殖食物。数据包可通过 `minecraft:pig_food` 添加其他猪饲料。

## Forge 实现

`PigFriendshipTemptGoalMixin` 扩展原版猪的诱惑候选条件，沿用原版目标选择和寻路。`PigFriendshipRidingMixin` 在有鞍且骑手具有效果时启用步高、骑手移动输入和跳跃。普通骑乘继续使用原版的胡萝卜钓竿逻辑。

`runGameTestServer` 验证蜜渍胡萝卜合成返瓶、解除中毒、猪饲料标签，以及有鞍猪的移动、跳跃和效果结束后的操控。

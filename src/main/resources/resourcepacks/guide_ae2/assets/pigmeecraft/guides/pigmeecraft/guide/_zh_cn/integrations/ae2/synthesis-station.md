---
navigation:
  title: 猪咪合成站
  icon: pigmeecraft:pigmee_synthesis_station
  position: 20
  parent: pigmeecraft:integrations/ae2/index.md
item_ids:
  - pigmeecraft:pigmee_synthesis_station
---

# 猪咪合成站

<BlockImage id="pigmeecraft:pigmee_synthesis_station" scale="3" />

<ItemLink id="pigmeecraft:pigmee_synthesis_station" /> 借用 AE2 的终端界面，将周围相邻容器的物品汇总到同一视图中并附带九格合成栏，无需接入 ME 网络即可使用。

<RecipeFor id="pigmeecraft:pigmee_synthesis_station" />

## 使用方式

将箱子、木桶或其他支持物品存储接口的容器紧贴在合成站的任意一面（六个方向均有效），右键合成站即可集中搜索、存取相邻容器中的物品，并直接从其中调取材料进行合成。

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:chest" x="-1" y="0" z="0" />
  <Block id="pigmeecraft:pigmee_synthesis_station" x="0" y="0" z="0" />
  <Block id="minecraft:barrel" x="1" y="0" z="0" />
  <BlockAnnotation x="0" y="0" z="0" color="#f2afcb">
    汇总六个方向直接相邻的非 ME 容器
  </BlockAnnotation>
  <IsometricCamera yaw="210" pitch="25" />
</GameScene>

### 注意事项

- **仅限直接相邻容器**：合成站只读取与自身六个面直接相邻的普通存储容器；在旁边放置 ME 接口并不会将其变为整个 ME 网络的终端。
- **动态更新**：移除或替换相邻容器后，界面中的物品列表会同步更新。

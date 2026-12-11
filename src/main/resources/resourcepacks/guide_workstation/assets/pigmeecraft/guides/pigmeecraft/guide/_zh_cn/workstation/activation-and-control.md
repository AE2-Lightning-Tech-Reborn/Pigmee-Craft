---
navigation:
  title: 激活与遥控操作
  icon: pigmeecraft:pigmee_remote_control
  position: 10
  parent: pigmeecraft:workstation/index.md
item_ids:
  - pigmeecraft:pigmee_remote_control
---

# 激活与遥控操作

<ItemImage id="pigmeecraft:pigmee_remote_control" scale="3" />

使用 <ItemLink id="pigmeecraft:pigmee_remote_control" /> 绑定并接管你激活的猪咪工作站。绑定成功后，遥控器的屏幕与天线信号会亮起，提示栏会显示已绑定的猪咪短 ID。

<RecipeFor id="pigmeecraft:pigmee_remote_control" />

## 激活与绑定步骤

1. **放置猪咪玩偶**：在世界中放下一只 <ItemLink id="pigmeecraft:pigmee_fumo" />、<ItemLink id="pigmeecraft:hyperdimensional_pigmee_fumo" /> 或 <ItemLink id="pigmeecraft:creative_pigmee_fumo" />。
2. **激活为工作站**：手持 <ItemLink id="pigmeecraft:pigmee_core" /> 右键该玩偶（生存模式消耗 1 个猪咪核心，创造模式免耗；若激活被保护插件拦截则不扣料）。原玩偶会转化为拥有独立身体与存档的猪咪。
3. **绑定遥控器**：手持 <ItemLink id="pigmeecraft:pigmee_remote_control" /> 靠近自己的活动猪咪**潜行右键**绑定，或者**普通右键未绑定的遥控器**打开**工作站总览面板**一键绑定与管理。
4. **进入接管**：**普通右键**已绑定的遥控器即可切入猪咪第一人称视角开始遥控；如果目标猪咪当前已停驻，普通右键会自动唤醒并接管。
5. **手动停驻／唤醒**：**潜行对空右键**已绑定的遥控器，可将活动猪咪保存并停驻（释放区块加载），再次潜行右键则原地唤醒。

## 工作站总览面板

- **打开方式**：**普通右键未绑定的遥控器**，或在控制设置中为 <KeyBind id="key.pigmeecraft.open_workstation_overview" /> 绑定任意按键（默认未绑定）后随时按快捷键打开。
- **支持操作**：集中查看名下全部猪咪的类型、状态（活动中／已停驻／携带袋中／已死亡／AI 控制中）、维度、坐标与生命值；支持一键**接管**、**停驻／唤醒**、**绑定／解绑手持遥控器**、**终止 AI 控制**、**复制坐标**以及**领取死亡存档遗物**。

> **有效范围**：默认开启远端视野时，同维度最远 **1024 格** 且支持**跨维度实时接管**（跨维度显示猪咪周围最多 25 个区块）。关闭 `workstation.remoteView` 时，同维度遥控范围为 32 格。

## 接管键位一览

进入接管后，按 **H** 可随时在屏幕左上角展开或折叠键位卡片：

| 按键 | 操作 |
| --- | --- |
| **W / A / S / D** | 移动 |
| **空格 / 左 Shift / 左 Ctrl** | 跳跃 / 潜行 / 疾跑 |
| **方向键 / 中键拖动** | 旋转视角 |
| **1–9** | 切换猪咪快捷栏槽位 |
| **F** | 交换猪咪主手与副手物品 |
| **Q / Shift + Q** | 丢弃主手 1 件 / 1 组物品 |
| **按住左键** | 持续挖掘方块或攻击生物 |
| **右键 / E / R** | 使用主手 / 副手物品（拉弓、进食、放置方块、打开容器） |
| **I** | 打开猪咪背包 |
| **O** | 打开猪咪的 Curios 饰品菜单（菜单内再按 O 切换外观槽） |
| **C** | 打开创造猪咪的物品目录 |
| **G** | 切换相位飞行或已获得许可的原生飞行（空格上升、Shift 下降） |
| **H** | 展开或折叠左上角操控帮助卡 |
| **Esc** 或 <KeyBind id="key.pigmeecraft.exit_workstation_control" /> | Esc 先关闭当前容器菜单，再按退出接管；独立退出键可一键退出 |

## 代理容器菜单与安全机制

- **原生交互**：右键箱子、工作台、锻造台或机器时，会以猪咪自身身份与背包打开原生菜单，支持搜索筛选、滚轮分页、Shift 快移、数字键换槽与 Q 丢弃；关闭菜单时，光标上未放下的物品会自动归还猪咪背包。
- **本体状态保持**：遥控期间你的本体仍留在原位置经历重力、伤害与环境变化。若本体受伤、着火或生命值降至 6 以下，顶部状态胶囊下方会自动弹出红色本体危险警示条。
- **自动退控**：本体死亡、切换维度、断线、失焦、丢弃绑定遥控器、超出同维度范围，或猪咪死亡／停驻时，都会安全退出接管并归还菜单光标，绝不触发本体假死。

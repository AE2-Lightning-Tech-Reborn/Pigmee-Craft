# Pigmee Craft / 猪咪工艺

面向 **Minecraft 1.20.1 / Forge** 的独立模组（Mod ID：`pigmeecraft`），围绕可摆放、可佩戴且具备多种实用功能的猪咪玩偶展开，涵盖低速创造飞行、全色系染色、连纹建材、物品与流体托管，以及多项主流模组的可选联动。

- **运行环境**  Minecraft `1.20.1`，Forge `47.1.47+`，Java 17
- **独立运行**  本体无任何前置依赖，不强制要求 AE2、AE2 Lightning Tech、Create、Productive Bees、GuideME、Curios 或铁砧工艺。
- **本地化支持**  简体中文（`zh_cn`）、英文（`en_us`）。

## 可选联动一览

安装后按需加载联动内容。

| 联动模组 | 开发依赖版本 | 启用内容 |
| --- | --- | --- |
| **GuideME** | `20.1.15` | 游戏内中英双语《猪咪工艺手册》，随已装模组动态显示联动章节 |
| **Applied Energistics 2** | `15.4.10` | 猪咪存储元件（基础 / 高级）、猪咪口算单元、猪咪样板供应器、猪咪装配室、猪咪合成站、AE2 彩色线缆换色、额外配方（硅制染料基底、空陨石储罐升级猪咪储罐） |
| **AE2 Lightning Tech** | `2.1.5`（搭配 AE2 `15.4.10` 与 Thunderbolt `2.0.5`） | 佩戴猪咪触发粉色自然闪电、猪咪水晶催化器、研究仪式与超维猪咪材料转换、口算单元时间轮调度、创造猪咪扩展转换 |
| **Create** | `6.0.8` | 猪咪跑步轮（应力动力源） |
| **Productive Bees** | `1.20.1-12.6.0` | 猪bee 转化、采粉、蜜脾与离心 |
| **铁砧工艺（AnvilCraft）** | `1.4.0`、`1.4.1+pre-release.2` | 皇家、余烬、浮霜与超限猪咪，支持细雪结晶、锻造模板替代和投掷 |
| **灾变（L_Ender's Cataclysm）** | `3.31`（搭配 Lionfish API `3.0`） | 7 只 Boss 主题灾变猪咪（下界合金巨兽、末影守卫、焰魔、先驱者、远古遗魂、利维坦、咒翼灵骸）及其被动加成、合成配方与宠物饰品渲染 |
| **Mekanism** | `10.4.16.80` | 工作站辐射监测、喷气背包推力与机器侧面配置适配 |
| **Curios API** | `5.14.1+1.20.1` | 头部饰品槽佩戴（功能槽生效被动效果，外观槽仅显示模型） |
| **JEI / EMI / Jade** | — | 配方、信息页与方块 HUD 集成 |

---

## 核心玩法

### 猪咪核心与普通猪咪

- **获取核心**  引导一只**成年猪**站在**铁块**上，使**铁砧**从正上方自由下落砸中它，成年猪会转化为 1 枚 `pigmeecraft:pigmee_core`（幼年猪无效，不额外掉落猪排）。
- **合成猪咪**  在工作台用 8 块粉红色羊毛围绕 1 枚猪咪核心合成普通猪咪（`pigmeecraft:pigmee_fumo`）。猪咪核心为非消耗催化剂，合成后保留在原位。
- **摆放与佩戴**  右键地面摆放为含水装饰玩偶，空手右键可切换旋转状态；可戴在原版头盔槽或 Curios 头部槽。头顶旋转默认关闭，可在按键设置中绑定「切换头顶猪咪旋转」，也可修改 `pigmeecraft-client.toml` 的 `headPigmeeSpin`。默认配置下首次进服会获赠一只普通猪咪（沿用旧存档领取标记，迁移后不重复发放）。

### 飞天猪咪

1. 在工作台用 4 块原版石头上下左右围住 1 根木棍，合成**木棍翅膀**。
2. 手持木棍翅膀右键已放置的普通猪咪，得到**装着木棍翅膀的猪咪**（保留名称、朝向与旋转，此时尚不能飞）。
3. 将其敲下，从当前维度建筑高度上限附近丢出，让该掉落物不中断地一直坠落至世界最底层（主世界对应最低一层基岩上表面，无需破坏基岩）。途中落地、被捡起或传送会使本次尝试失效。
4. 激活成功后变为**飞天猪咪**并返回丢出者（触发隐藏挑战成就「这也能飞？？？」）。背包满则掉落在身边；玩家离线时掉落物会悬停保留，待区块加载且玩家上线后返还。

佩戴在原版头盔槽或 Curios **功能性头部槽**后，双击跳跃即可开启低速创造飞行：水平、上升和下降速度均为正常创造飞行的 **1/4**（不影响创造/旁观模式本身速度）。摘下仅移除猪咪赋予的飞行能力。

### 彩虹猪咪与染色

将普通猪咪在铁砧命名为 `jeb_`，再与八种彩虹色染料合成，即可获得**彩虹猪咪**（`pigmeecraft:rainbow_pigmee_fumo`）。它是不消耗的万能染色催化剂，且换色时完整保留物品名称、附魔与容器内容：

- **单件循环换色**  任意合成栏放入 `1 只彩虹猪咪 + 1 件可染色物品`，按 16 色顺序向后切换；无色变体（如透明玻璃、陶瓦、未染色潜影盒、AE2 透明线缆等）首次换色变为白色，皮革护甲/盾牌等不可堆叠物品同样支持。
- **四件定向染色**  在工作台中央放置彩虹猪咪，按对应颜色的染料配方布局放入 4 件完全相同的可堆叠物品，直接染为指定颜色。
- **批量制作染料**  用黏土球与石英（装有 AE2 时也可用硅）合成**染料基底**（`pigmeecraft:dye_base`），与彩虹猪咪按固定位置摆法每次产出 4 份目标颜色染料。

### 猪咪建材

用 8 块圆石围绕 1 只彩虹猪咪（不消耗）合成 8 块**猪咪基础建材**。放入切石机无需染料即可 1:1 切出全部 **16 色 ×（素板 / 框板）** 及其对应台阶，任意颜色与款式之间也可在切石机 1:1 互转。相邻的同色同款板材会自动连纹（CTM），同样支持用彩虹猪咪直接换色。

在「选项 → 资源包」中启用内置的「猪咪建材：经典纹理」，即可切换到素板、框板及对应台阶的旧版连纹外观。

### 猪咪烟火之星

在工作台无序放入 **1 份火药 + 至少 1 份染料 + 1 只普通猪咪**（消耗猪咪，不可叠加其他图案材料），合成带「猪咪形」爆炸图案的烟火之星。沿用原版烟火规则（支持钻石拖尾、荧石粉闪烁与二次渐变色），爆炸粒子勾勒出猪咪的轮廓与五官。

### 哈基咪

用 **蜜渍胡萝卜 + 普通猪咪** 无序合成**哈基咪**（`pigmeecraft:hakimi_fumo`）。手持右键朝准星发射原版羊驼口水并播放猪灵愤怒音效，命中造成 1 点伤害（半颗心），主副手共用 10 游戏刻（0.5 秒）冷却，无额外消耗。潜行右键可摆放，支持旋转与头部佩戴。

### 创造猪咪

创造模式专属（无生存配方）。在任意合成栏放入 `1 只创造猪咪 + 1 件目标物品`，直接复制产出 **64 件**，完整保留名称、附魔、耐久与容器内容，且不消耗创造猪咪本身（不可复制另一只创造猪咪）。

### 蜜渍胡萝卜与猪猪之友

用 8 瓶蜂蜜围绕 1 根胡萝卜合成蜜渍胡萝卜，返还 8 个空玻璃瓶。满饱食时也可食用，解除中毒并获得 3 分钟「猪猪之友」（`pigmeecraft:pig_friendship`）。成年猪和幼猪会跟随拥有该效果的玩家，基础搜索距离为 10 格，靠近到 2.5 格以内停下。骑上有鞍的猪后，用方向键和视角操控移动，按跳跃键起跳。

指令与骑乘规则见 [猪猪之友](docs/design/pig-friendship.md)。

### 猪咪银行与猪咪储罐

- **猪咪银行**（`pigmeecraft:pigmee_bank`）：单种物品（含一致 NBT）无限容量存储，账本采用大整数。支持 Shift 快捷存取、半组与数字键操作，背包满时不扣款。
- **猪咪储罐**（`pigmeecraft:pigmee_tank`）：单种流体存储，容量 **8,192 B（8,192,000 mB）**，按剩余本金计容。由 **空猪咪银行 + 炼药锅**（安装 AE2 时也接受空陨石储罐）无序合成。支持桶交互、界面容器按钮及六面的 Forge 流体能力。

**收益与本金机制**：
- 存入时立即扣除 **50% 保管费**，初始可返还比例为 50%；后续按曲线 `r(t) = 0.95 - 0.45 / (1 + t / T)` 随服务器游戏刻增长（默认 `T = 120000` 刻，即 **10 个游戏日达 80%**，随后渐近趋于 95%，可在 `pigmeecraft-common.toml` 的 `[pigmeeBank].timeScaleTicks` 调整）。
- 追加存款按剩余本金加权合并返还比例并重置曲线起点；取款按 `取出量 ÷ 当前返还比例` 扣除本金，**不降低当前返还比例，也不重置计息进度**，小数本金继续保留。
- 区块卸载期间照常计时，服务器关闭暂停，睡觉或修改昼夜时间不会跳过等待。拆除时按当时可取量结算并写入掉落方块，重新放置后可直接领取。储罐的液面随可取余额变化，浮圈猪咪会在水面划动。

---

## 猪咪远程工作站

通过绑定猪咪遥控器接管拥有独立库存和生命的猪咪身体，支持移动、主副手使用、持续挖掘、实体交互、原生容器与饰品操作、同维度 1024 格远端视野、跨维度实时接管以及游戏内「工作站总览」集中管理面板（右键未绑定遥控器或绑定快捷键打开）。该模块当前在 `config/pigmeecraft-common.toml` 中默认关闭（`[workstation] enabled = false`），关闭时不注册相关物品、配方、命令与事件监听，也不加载任何工作站 Mixin；开启并重启后即可合成猪咪遥控器与携带袋使用，并自动解锁《猪咪工艺手册》中的工作站章节。启用方式、操作按键和保存规则见 [远程工作站说明](docs/remote-workstation.md)，AI / MCP 接入见 [MCP 网关文档](tools/pigmee-mcp/README.md)。

## 可选模组联动

### GuideME 游戏内手册

安装 GuideME 后，用 **书 + 粉红色染料** 无序合成《猪咪工艺手册》（同时位于猪咪创造栏首位），右键翻阅。将鼠标悬停在本模组物品上并长按 GuideME 指南键（默认 `G`）可直接跳转至对应页面。

目录按当前环境动态加载：仅当安装了对应联动模组时，其章节才会出现在导航、搜索与物品索引中。

### Applied Energistics 2 联动

#### 猪咪存储元件

| 元件 | 总容量 | 种类上限 | 单种开销 | 维护要求 |
| --- | --- | --- | --- | --- |
| **猪咪存储元件** | `256 B` | `16` 种 | `8 B` | 无 |
| **高级猪咪存储元件** | `256 KiB` | `256` 种 | `512 B` | 运行期间须维持 **1～64 根普通胡萝卜** 口粮 |

**高级猪咪存储元件规则**：
- 由猪咪元件外壳、猪咪存储组件与 AE2 256k 存储组件无序合成；空元件可拆回材料。新合成默认内置 **8 根胡萝卜**（约 8 秒缓冲）。
- 装入运行中的 ME 驱动器或 ME 箱后，每 **20 运行刻（1 秒）** 固定消耗**本元件内** 1 根普通胡萝卜（其他元件不代供，金胡萝卜无效，不同命名合并计数）。
- 每个运行刻先判定口粮数量：**0 根饿死，超过 64 根撑死**，吃完最后一根也会立即饿死；两种情况均会**永久销毁元件及其全部内容**。空元件可先通过 ME IO 端口装入 1～64 根口粮再投入使用，自动供粮务必限制上限。
- 断电、取出或区块卸载时暂停消耗，不补扣离线时间，零碎计时保留；依靠内部电量运行的 ME 箱同样计时。

#### 轻量化自动合成与合成站

- **猪咪口算单元**  接入供电 ME 网络后提供 **256 B 合成存储**与 **1 个基础执行线程**（仅装 AE2 时走原版 CPU 实现；同时安装 LT 时采用时间轮调度）。
- **猪咪样板供应器 & 猪咪装配室**  基础自动合成套件；装配室速率固定且无升级槽，适合前期小型自动化。
- **猪咪合成站**  借用 AE2 终端界面与九格合成栏，直接汇总与自身**六个面紧邻的普通容器**中的物品，无需接入 ME 网络（不读取 ME 网络库存）。

### AE2 Lightning Tech 联动

- **闪电感知**  佩戴任意猪咪（原版头盔槽或 Curios 功能性头部槽）时，自然闪电呈现为粉色，人工闪电保持原色。
- **猪咪水晶催化器**  无电简化版水晶催化器，无需 FE、闪电或坍缩矩阵。催化剂槽放入 64 个支持的水晶块或母岩（不消耗），每轮耗时 **5 秒**、消耗 **1,000 mB 水**，稳定产出 1 个（水晶块）或 16 个（母岩）水晶，支持自动输出（不支持特殊流体、粉化与并行升级）。
- **研究仪式与超维猪咪**  在大气电离仪上方按**研究笔记**清单顺序投入 9 件祭品并用雷暴凝核启动，可析出**超维猪咪**（顺序错误可能残留焦黑仪式残片）。超维猪咪可与指定 LT 物品合成执行隐藏的超维转换（完成后变回普通猪咪）；创造猪咪也可无损执行全部转换。悬停超维猪咪按指南键可查阅完整隐藏日志。

> 注：雷暴发生器、可观测黑洞、多维展开三个进度及 Applied Create 玩偶雷击彩蛋由 LT 独立提供，不包含在本模组中。

### Create 联动（猪咪跑步轮）

安装 Create 后注册 `pigmeecraft:pigmee_running_wheel`，由 3 块木板、2 根传动轴、2 块铁锭与 1 个安山合金合成：

```text
板 板 板
轴    轴
铁 合 铁
```

手持**普通猪咪**右键放入轮中即可通过两侧轴心输出动力（不消耗猪咪，潜行空手右键或拆除轮子均可取回并保留物品 NBT）。

| 状态 | 转速 | 单位应力 | 总应力容量（默认） | 持续时间 |
| --- | --- | --- | --- | --- |
| 普通跑步 | `32 RPM` | `8 SU/RPM` | `256 SU` | 持续 |
| 喂食胡萝卜 | `64 RPM` | `8 SU/RPM` | `512 SU` | 5 分钟（`6,000` 刻） |
| 喂食蜜渍胡萝卜 | `96 RPM` | `16 SU/RPM` | `1,536 SU` | 10 分钟（`12,000` 刻） |
| 喂食金胡萝卜 | `128 RPM` | `32 SU/RPM` | `4,096 SU` | 10 分钟（`12,000` 刻） |
| 胡萝卜钓竿诱导 | `128 RPM` | `32 SU/RPM` | `4,096 SU` | 30 分钟（`36,000` 刻） |
| 诱导后的罢工 | 不主动旋转 | 消耗 `32 SU/RPM` | 随外部转速而定 | 10 分钟（`12,000` 刻） |

- **喂食规则**  普通跑步与胡萝卜加成的单位应力跟随 Create 手摇曲柄配置，蜜渍胡萝卜固定为 `16 SU/RPM`，金胡萝卜固定为 `32 SU/RPM`。重复喂食同类食物刷新时长。蜜渍胡萝卜可覆盖普通胡萝卜，金胡萝卜可覆盖前两档。
- **钓竿诱导与罢工**  用胡萝卜钓竿右键有猪咪的轮子，扣 1 点耐久（支持耐久附魔，耗尽直接损坏不返还钓竿），进入 30 分钟高效运转，随后强制罢工 10 分钟。罢工期间轮子不供能并变为 `32 SU/RPM` 负载；喂 1 根普通胡萝卜可恢复基础转速，喂 1 根蜜渍胡萝卜可立即复工并加速 10 分钟。
- **计时与持久性**  使用服务器游戏刻计时（区块卸载继续，关服暂停，睡觉不跳过）。普通食物加成在取出时清除；钓竿诱导与罢工截止时间保存在猪咪物品上，取出、换轮子或摆放再敲下均无法重置。

### 铁砧工艺联动

安装 Minecraft 1.20.1 Forge 版铁砧工艺后，可用皇家钢升级模板与皇家钢块合成皇家猪咪。皇家猪咪可锻造为余烬猪咪，或在细雪炼药锅中经铁砧结晶为浮霜猪咪。余烬和浮霜猪咪与下界之星可无序合成超限猪咪。超限猪咪支持切换余烬与浮霜模式、蓄力投掷和复制锻造模板。

开发环境使用 `-PpigmeeWithAnvilCraft=true` 启用铁砧工艺预发布版，追加 `-PpigmeeAnvilCraftVersion=hCKLtffW` 切换到 1.4.0 正式版。

### Productive Bees 联动（猪bee）

安装 Productive Bees 后，给原版普通蜜蜂喂食 **1 只普通猪咪**（消耗）即可将其转化为自定义蜜蜂 **猪bee**（`pigmeecraft:pig_bee`）。

- **采粉物**  将**猪咪核心**放入 PB 的喂食台（Feeding Slab）即可供猪bee 采粉，核心不消耗（普通猪咪仅用于转化）。
- **蜂箱与离心**  高级蜂箱以 5% 的基础概率产出猪bee蜜脾。每块蜜脾离心可获得 25 mB 蜂蜜，另独立判定胡萝卜（25%）、粉红色羊毛（8%）、染料基底（5%）、蜜渍胡萝卜（5%）和普通猪咪（1%）。

---

## 旧存档迁移（从旧版 AE2 Lightning Tech 升级）

从仍内置猪咪内容的旧版 AE2LT 迁移至拆分版 LT + 本模组时，请**先备份存档**，并**同时安装拆分版 LT 与本模组**；切勿先卸载旧猪咪启动并保存世界后再补装，否则已被游戏清理的旧数据无法恢复。

- **ID 与方块实体别名**  原有 `ae2lt:` 猪咪物品、方块、方块实体、仪式实体、菜单与配方序列化器均通过注册表别名平滑迁移至 `pigmeecraft:`；旧 `ae2lt:fumo` 仅在猪咪方块上迁移为 `pigmeecraft:fumo`，不影响 LT 的其他玩偶。
- **数据与配置**  NBT（含研究笔记清单、种子与完成状态）、编码样板、成就进度均自动兼容合并；首次启动时会将旧 `ae2lt-common.toml` 中的研究权重与首登礼物配置复制到 `pigmeecraft-common.toml`（不覆盖已有配置）。
- 完整迁移映射表见 [src/main/resources/pigmeecraft-migration.json](src/main/resources/pigmeecraft-migration.json)，请勿对整个 `ae2lt:` 命名空间执行全局替换。

---

## 构建与测试

### 开发版下载

推送到 `1.20` 后，GitHub Actions 构建并运行单元测试，成功后更新 [Forge 开发版 Release](https://github.com/AE2-Lightning-Tech-Reborn/Pigmee-Craft/releases/tag/dev-1.20.1)。[固定下载链接](https://github.com/AE2-Lightning-Tech-Reborn/Pigmee-Craft/releases/download/dev-1.20.1/pigmee-craft-dev.jar) 对应这一分支最近成功发布的产物。各次成功构建的 Actions Artifact 保留 14 天。

`dev-1.20.1` 为滚动 Pre-release 标签。版本、源码提交、构建时间及 SHA-256 记录在 Release 和 `build-info.json` 中。CI 使用 Java 17，并下载固定版本的 Forge LT 与 Thunderbolt 发布包，核对 SHA-256 及 Forge 元数据后作为编译 API。更新 `lt_version` 或 `thunderbolt_version` 时，同步更新 `.github/workflows/dev-build.yml` 的 `LIGHTNING_TECH_SHA256` 或 `THUNDERBOLT_SHA256`。

### 本地构建

使用 JDK 17。AE2、LT 与 Thunderbolt 作为编译期 API 依赖，构建前提供对应 jar 或本机 Maven 依赖。本地 LT 和 Thunderbolt JAR 使用 `名称-版本.jar` 格式。开发运行默认只加载本体。使用 `-PpigmeeWithGuideMe=true` 单独加载 GuideME，使用 `-PpigmeeWithAe2=true` 加载 AE2 和 GuideME，使用 `-PpigmeeWithLightningTech=true` 加载 AE2、LT、Thunderbolt 和 GuideME，使用 `-PpigmeeWithCataclysm=true` 加载 L_Ender's Cataclysm 与 Lionfish API，使用 `-PpigmeeWithMekanism=true` 加载 Mekanism，使用 `-PpigmeeWithCurios=true` 单独加载 Curios。`-PpigmeeUiMods=true` 添加 JEI、EMI 与 Curios。

工作站 GameTest 可通过 `scripts/pigmee-workstation-test.init.gradle` 运行（默认验证纯 TOML 配置启用态；追加 `-PpigmeeWorkstationSuite=workstation` 运行工作站功能回归）。

安装包位于 `build/libs/pigmee-craft-forge-1.20.1-<版本>.jar`，内含 MixinExtras。`runGameTestServer` 在 `build/gametest` 下按联动组合隔离银行、数据包、维度和骑乘的测试世界；也可用 `scripts/pigmee-bank-test.init.gradle` 或 `scripts/pigmee-dimension-test.init.gradle` 单独运行。

```sh
./gradlew build -PlightningTechJar=/absolute/path/to/ae2lt-forge-1.20.1-2.1.5.jar \
  -PthunderboltJar=/absolute/path/to/thunderbolt-forge-1.20.1-2.0.5.jar
./gradlew runGameTestServer -PlightningTechJar=/absolute/path/to/ae2lt-forge-1.20.1-2.1.5.jar \
  -PthunderboltJar=/absolute/path/to/thunderbolt-forge-1.20.1-2.0.5.jar
./gradlew runGameTestServer -PpigmeeWithCreate=true \
  -PlightningTechJar=/absolute/path/to/ae2lt-forge-1.20.1-2.1.5.jar \
  -PthunderboltJar=/absolute/path/to/thunderbolt-forge-1.20.1-2.0.5.jar
./gradlew runGameTestServer -PpigmeeWithLightningTech=true -PpigmeeMigrationTest \
  -PlightningTechJar=/absolute/path/to/ae2lt-forge-1.20.1-2.1.5.jar \
  -PthunderboltJar=/absolute/path/to/thunderbolt-forge-1.20.1-2.0.5.jar
```

JDB 编译会自动清理该任务的旧类输出，切换迁移、Create 或专项探针时会按本次源集重新编译。

合成站专项使用 `./gradlew -I scripts/pigmee-station-gametest.init.gradle runGameTestServer -PpigmeeWithAe2=true`。客户端交互与 EMI 填充验证使用 `scripts/pigmee-station-client.init.gradle`，添加 `-PpigmeeWithAe2=true -PpigmeeUiMods=true` 并执行 `runClient`，会在独立目录创建测试世界并写入结果。IPN 验证见 [合成站与 IPN 回归](scripts/pigmee-ipn-client.md)。以上命令使用与本地构建相同的 LT 和 Thunderbolt 编译 API 参数。

Forge 客户端探针使用独立目录。维度探针由 `./gradlew -I scripts/pigmee-dimension-test.init.gradle runClient` 启动两次以验证重启，在 `build/dimension-validation/client/config/pigmeecraft-common.toml` 中将 `pigmeeDimensions.maxOwnedPerPlayer` 设为 3，供测试创建三种维度。银行探针使用 `scripts/pigmee-bank-test.init.gradle`，需要在 `build/bank-validation/client/saves` 中准备可丢弃的 `PigmeeBankReview` 世界。

跑步轮客户端探针使用 `scripts/pigmee-wheel-client-test.init.gradle`，需要在 `build/wheel-client-validation/client/saves` 中准备可丢弃的 `PigmeeWheelReview` 世界。运行 `./gradlew -I scripts/pigmee-wheel-client-test.init.gradle runClient -PpigmeeWithCreate=true`，并提供上面的 LT/Thunderbolt 编译依赖参数。探针会修改测试世界中的方块和玩家物品，并检查真实交互、转速同步和渲染模型。

远程视角客户端探针使用 `./gradlew -I scripts/pigmee-render-client-test.init.gradle runClient`，并提供上面的 LT/Thunderbolt 编译依赖参数。添加 `-PpigmeeRenderWithEmbeddium=true` 可在 Embeddium 0.3.31 环境运行。两种环境分别使用 `build/render-client-validation/vanilla/client` 和 `build/render-client-validation/embeddium/client`，自动创建或复用可丢弃的 `PigmeeRenderReview` 世界，并修改其中的方块和玩家物品。运行时保持游戏窗口处于前台。

探针启用实验性猪咪遥控功能，验证英文模组显示名、遥控器真实交互、远处区块与视角、渲染区块重载及退出后返回本体。结果写入测试目录的 `pigmee-render-result.txt`，重载前后截图保存在 `screenshots` 中；缺少本次运行的通过报告会使 Gradle 任务失败。

使用 `-PpigmeeWithCreate=true` 验证 Create 跑步轮的轴端转速和罢工恢复，使用 `-PpigmeeWithProductiveBees=true` 验证猪bee的蜂箱和离心配方。GuideME 客户端探针使用 `-I scripts/pigmee-guide-client-test.init.gradle runClient -PpigmeeWithGuideMe=true` 检查中英手册的首次加载、导航、搜索和物品索引。

Forge 测试源码位于 `src/jdb`，不会打入发布包。历史 NeoForge 测试与脚本保留在 `src/jdb-neoforge-1.21` 和 `scripts/neoforge-1.21`。

---

## 来源与许可证

初始代码与美术资源提取自 `AE2-Lightning-Tech-Reborn/AE2-Lightning-Tech-Reborn`（提交 `6bc37c51c9f0d8c89c8ffd8e6e16e94fe163bb52`），保留原作者及第三方署名。

本项目采用 **GNU LGPL-3.0** 许可证开源，详见 [LICENSE](LICENSE) 与 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

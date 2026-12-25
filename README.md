# Pigmee Craft / 猪咪工艺

面向 **Minecraft 1.21.1 / NeoForge** 的独立模组（Mod ID：`pigmeecraft`），围绕可摆放、可佩戴且具备多种实用功能的猪咪玩偶展开，涵盖低速创造飞行、全色系染色、连纹建材、物品与流体托管，以及多项主流模组的可选联动。

- **运行环境**：Minecraft `1.21.1`，NeoForge `21.1.220+`
- **独立运行**：本体无任何前置依赖，不强制要求 AE2、AE2 Lightning Tech、Create、Productive Bees、GuideME 或 Curios。
- **本地化支持**：简体中文（`zh_cn`）、英文（`en_us`）。

## 可选联动一览

所有联动均按需加载；未安装对应模组时，相关物品、方块、配方及手册页面不会注册。

| 联动模组 | 支持版本 | 启用内容 |
| --- | --- | --- |
| **GuideME** | `21.1.22` – `21.1.x` | 游戏内中英双语《猪咪工艺手册》，随已装模组动态显示联动章节 |
| **Applied Energistics 2** | `19.2.17` – `19.2.x` | 猪咪存储元件（基础 / 高级）、猪咪口算单元、猪咪样板供应器、猪咪装配室、猪咪合成站、AE2 彩色线缆换色、额外配方（硅制染料基底、空陨石储罐升级猪咪储罐） |
| **AE2 Lightning Tech** | `2.1.4-alpha.2+`（需配齐其依赖的 AE2 与 Thunderbolt） | 佩戴猪咪触发粉色自然闪电、猪咪水晶催化器、研究仪式与超维猪咪材料转换、口算单元时间轮调度、创造猪咪扩展转换（不可与仍内置猪咪的旧版 LT 共存） |
| **Create** | `6.0.1` – `6.0.x` | 猪咪跑步轮（应力动力源） |
| **Productive Bees** | `1.21.1-13.14.0+` | 猪bee 转化与采粉（可选配合 GeckoLib 渲染） |
| **Curios API** | `9.5.1+` | 头部饰品槽佩戴（功能槽生效被动效果，外观槽仅显示模型） |
| **JEI / EMI / Jade** | — | 配方、信息页与方块 HUD 集成 |

---

## 核心内容（本体）

### 猪咪核心与普通猪咪

- **获取核心**：引导一只**成年猪**站在**铁块**上，使**铁砧**从正上方自由下落砸中它，成年猪会转化为 1 枚 `pigmeecraft:pigmee_core`（幼年猪无效，不额外掉落猪排）。
- **合成猪咪**：在工作台用 8 块粉红色羊毛围绕 1 枚猪咪核心合成普通猪咪（`pigmeecraft:pigmee_fumo`）。猪咪核心为非消耗催化剂，合成后保留在原位。
- **摆放与佩戴**：右键地面摆放为含水装饰玩偶，空手右键可切换旋转状态；可戴在原版头盔槽或 Curios 头部槽。默认配置下首次进服会获赠一只普通猪咪（沿用旧存档领取标记，迁移后不重复发放）。

### 飞天猪咪

1. 在工作台用 4 块原版石头上下左右围住 1 根木棍，合成**木棍翅膀**。
2. 手持木棍翅膀右键已放置的普通猪咪，得到**装着木棍翅膀的猪咪**（保留名称、朝向与旋转，此时尚不能飞）。
3. 将其敲下，从当前维度建筑高度上限附近丢出，让该掉落物不中断地一直坠落至世界最底层（主世界对应最低一层基岩上表面，无需破坏基岩）。途中落地、被捡起或传送会使本次尝试失效。
4. 激活成功后变为**飞天猪咪**并返回丢出者（触发隐藏挑战成就「这也能飞？？？」）。背包满则掉落在身边；玩家离线时掉落物会悬停保留，待区块加载且玩家上线后返还。

佩戴在原版头盔槽或 Curios **功能性头部槽**后，双击跳跃即可开启低速创造飞行：水平、上升和下降速度均为正常创造飞行的 **1/4**（不影响创造/旁观模式本身速度）。摘下仅移除猪咪赋予的飞行能力。

### 彩虹猪咪与染色

将普通猪咪在铁砧命名为 `jeb_`，再与八种彩虹色染料合成，即可获得**彩虹猪咪**（`pigmeecraft:rainbow_pigmee_fumo`）。它是不消耗的万能染色催化剂，且换色时完整保留物品名称、附魔与容器内容：

- **单件循环换色**：任意合成栏放入 `1 只彩虹猪咪 + 1 件可染色物品`，按 16 色顺序向后切换；无色变体（如透明玻璃、陶瓦、未染色潜影盒、AE2 透明线缆等）首次换色变为白色，皮革护甲/盾牌等不可堆叠物品同样支持。
- **四件定向染色**：在工作台中央放置彩虹猪咪，按对应颜色的染料配方布局放入 4 件完全相同的可堆叠物品，直接染为指定颜色。
- **批量制作染料**：用黏土球与石英（装有 AE2 时也可用硅）合成**染料基底**（`pigmeecraft:dye_base`），与彩虹猪咪按固定位置摆法每次产出 4 份目标颜色染料。

### 猪咪建材

用 8 块圆石围绕 1 只彩虹猪咪（不消耗）合成 8 块**猪咪基础建材**。放入切石机无需染料即可 1:1 切出全部 **16 色 ×（素板 / 框板）** 及其对应台阶，任意颜色与款式之间也可在切石机 1:1 互转。相邻的同色同款板材会自动连纹（CTM），同样支持用彩虹猪咪直接换色。

在「选项 → 资源包」中启用内置的「猪咪建材：经典纹理」，即可切换到素板、框板及对应台阶的旧版连纹外观。

### 猪咪烟火之星

在工作台无序放入 **1 份火药 + 至少 1 份染料 + 1 只普通猪咪**（消耗猪咪，不可叠加其他图案材料），合成带「猪咪形」爆炸图案的烟火之星。沿用原版烟火规则（支持钻石拖尾、荧石粉闪烁与二次渐变色），爆炸粒子勾勒出猪咪的轮廓与五官。

### 哈基咪

使用 **蜂蜜瓶 + 普通猪咪** 无序合成**哈基咪**（`pigmeecraft:hakimi_fumo`，返还玻璃瓶）。手持右键朝准星发射原版羊驼口水并播放猪灵愤怒音效，命中造成 1 点伤害（半颗心），主副手共用 10 游戏刻（0.5 秒）冷却，无额外消耗。潜行右键可摆放，支持旋转与头部佩戴。

### 创造猪咪

创造模式专属（无生存配方）。在任意合成栏放入 `1 只创造猪咪 + 1 件目标物品`，直接复制产出 **64 件**，完整保留名称、附魔、耐久与容器内容，且不消耗创造猪咪本身（不可复制另一只创造猪咪）。

### 猪猪之友（状态效果）

有益状态效果 `pigmeecraft:pig_friendship`：获得该效果的玩家空手即可像手持胡萝卜一样吸引附近原版成年猪与幼猪跟随（基础搜索距离 10 格，靠近至 2.5 格停下，惊慌与繁殖优先）。当前不添加酿造药水，可通过指令或外部内容赋予：

```mcfunction
/effect give @s pigmeecraft:pig_friendship 180 0
```

详细机制见 [docs/design/pig-friendship.md](docs/design/pig-friendship.md)。

### 猪咪银行与猪咪储罐

- **猪咪银行**（`pigmeecraft:pigmee_bank`）：单种物品（含一致组件）无限容量存储，账本采用大整数。支持 Shift 快捷存取、半组与数字键操作，背包满时不扣款。
- **猪咪储罐**（`pigmeecraft:pigmee_tank`）：单种流体存储，容量 **8,192 B（8,192,000 mB）**，按剩余本金计容。由 **空猪咪银行 + 炼药锅**（安装 AE2 时也接受空陨石储罐）无序合成。支持桶交互、界面容器按钮及六面 NeoForge 流体接口。

**收益与本金机制**：
- 存入时立即扣除 **50% 保管费**，初始可返还比例为 50%；后续按曲线 `r(t) = 0.95 - 0.45 / (1 + t / T)` 随服务器游戏刻增长（默认 `T = 120000` 刻，即 **10 个游戏日达 80%**，随后渐近趋于 95%，可在 `pigmeecraft-common.toml` 的 `[pigmeeBank].timeScaleTicks` 调整）。
- 追加存款按剩余本金加权合并返还比例并重置曲线起点；取款按 `取出量 ÷ 当前返还比例` 扣除本金，**不降低当前返还比例，也不重置计息进度**，小数本金继续保留。
- 区块卸载期间照常计时，服务器关闭暂停，睡觉或改时间不跳过等待。拆除时按当时可取量结算并写入掉落方块，重新放置后可直接领取，不再扣费或重新计息。

---

## 猪咪远程工作站

工作站默认开启。放置猪咪玩偶，用猪咪核心右键激活，再右键未绑定的猪咪遥控器打开「工作站总览」。选中猪咪即可绑定、接管或停驻。每只猪咪都有独立的背包、装备和生命值，可在同维度 1024 格内或跨维度接管。安装 GuideME 后可在《猪咪工艺手册》中查看配方和操作说明。

AI 网关默认关闭。启用后可通过 HTTP 或 MCP 查询、操作自己的猪咪。使用 Python 3.10+，在 `tools/pigmee-mcp` 运行 `python setup_mcp.py` 安装，运行 `python setup_mcp.py --check` 检查连接。使用客户端网关时两条命令都加 `--client`。构建生成的独立适配器位于 `build/distributions/`。

详见[工作站操作与配置](docs/remote-workstation.md)、[AI 与 MCP 接入](tools/pigmee-mcp/README.md)和[验证记录](docs/workstation-validation.md)。

## 可选模组联动

### GuideME：《猪咪工艺手册》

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

- **猪咪口算单元**：接入供电 ME 网络后提供 **256 B 合成存储**与 **1 个基础执行线程**（仅装 AE2 时走原版 CPU 实现；同时安装 LT 时采用时间轮调度）。
- **猪咪样板供应器 & 猪咪装配室**：基础自动合成套件；装配室速率固定且无升级槽，适合前期小型自动化。
- **猪咪合成站**：借用 AE2 终端界面与九格合成栏，直接汇总与自身**六个面紧邻的普通容器**中的物品，无需接入 ME 网络（不读取 ME 网络库存）。

### AE2 Lightning Tech 联动

- **闪电感知**：佩戴任意猪咪（原版头盔槽或 Curios 功能性头部槽）时，自然闪电呈现为粉色，人工闪电保持原色。
- **猪咪水晶催化器**：无电简化版水晶催化器，无需 FE、闪电或坍缩矩阵。催化剂槽放入 64 个支持的水晶块或母岩（不消耗），每轮耗时 **5 秒**、消耗 **1,000 mB 水**，稳定产出 1 个（水晶块）或 16 个（母岩）水晶，支持自动输出（不支持特殊流体、粉化与并行升级）。
- **研究仪式与超维猪咪**：在大气电离仪上方按**研究笔记**清单顺序投入 9 件祭品并用雷暴凝核启动，可析出**超维猪咪**（顺序错误可能残留焦黑仪式残片）。超维猪咪可与指定 LT 物品合成执行隐藏的超维转换（完成后变回普通猪咪）；创造猪咪也可无损执行全部转换。悬停超维猪咪按指南键可查阅完整隐藏日志。

> 注：雷暴发生器、可观测黑洞、多维展开三个进度及 Applied Create 玩偶雷击彩蛋由 LT 独立提供，不包含在本模组中。

### Create 联动：猪咪跑步轮

安装 Create 后注册 `pigmeecraft:pigmee_running_wheel`，由 3 块木板、2 根传动轴、2 块铁锭与 1 个安山合金合成：

```text
板 板 板
轴    轴
铁 合 铁
```

手持**普通猪咪**右键放入轮中即可通过两侧轴心输出动力（不消耗猪咪，潜行空手右键或拆除轮子均可取回并保留物品组件）。

| 状态 | 转速 | 单位应力 | 总应力容量（默认） | 持续时间 |
| --- | --- | --- | --- | --- |
| 普通跑步 | `32 RPM` | `8 SU/RPM` | `256 SU` | 持续 |
| 喂食胡萝卜 | `64 RPM` | `8 SU/RPM` | `512 SU` | 5 分钟（`6,000` 刻） |
| 喂食金胡萝卜 | `128 RPM` | `32 SU/RPM` | `4,096 SU` | 10 分钟（`12,000` 刻） |
| 胡萝卜钓竿诱导 | `128 RPM` | `32 SU/RPM` | `4,096 SU` | 30 分钟（`36,000` 刻） |
| 诱导后的罢工 | 不主动旋转 | 消耗 `32 SU/RPM` | 随外部转速而定 | 10 分钟（`12,000` 刻） |

- **喂食规则**：普通跑步与胡萝卜加成的单位应力跟随 Create 手摇曲柄配置，金胡萝卜固定为 `32 SU/RPM`。重复喂食同类食物仅刷新时长；金胡萝卜可覆盖普通胡萝卜，反之无效且不消耗。
- **钓竿诱导与罢工**：用胡萝卜钓竿右键有猪咪的轮子，扣 1 点耐久（支持耐久附魔，耗尽直接损坏不返还钓竿），进入 30 分钟高效运转，随后强制罢工 10 分钟。罢工期间轮子不供能并变为 `32 SU/RPM` 负载；喂食 1 根**普通胡萝卜**可立即复工恢复普通跑步（不附加加速），金胡萝卜与钓竿无法解除罢工。
- **计时与持久性**：使用服务器游戏刻计时（区块卸载继续，关服暂停，睡觉不跳过）。普通食物加成在取出时清除；钓竿诱导与罢工截止时间保存在猪咪物品上，取出、换轮子或摆放再敲下均无法重置。

### Productive Bees 联动：猪bee

安装 Productive Bees 后，给原版普通蜜蜂喂食 **1 只普通猪咪**（消耗）即可将其转化为自定义蜜蜂 **猪bee**（`pigmeecraft:pig_bee`）。

- **采粉物**：将**猪咪核心**放入 PB 的喂食台（Feeding Slab）即可供猪bee 采粉，核心不消耗（普通猪咪仅用于转化）。
- **产物与渲染**：当前版本暂未定义猪bee 蜜脾或蜂箱资源产出；未装 GeckoLib 时使用原生模型，装有 GeckoLib 时自动采用 Gecko 模型加载。

---

## 旧存档迁移（从旧版 AE2 Lightning Tech 升级）

从仍内置猪咪内容的旧版 AE2LT 迁移至拆分版 LT + 本模组时，请**先备份存档**，并**同时安装拆分版 LT 与本模组**；切勿先卸载旧猪咪启动并保存世界后再补装，否则已被游戏清理的旧数据无法恢复。

- **ID 与方块实体别名**：原有 `ae2lt:` 猪咪物品、方块、方块实体、仪式实体、菜单与配方序列化器均通过注册表别名平滑迁移至 `pigmeecraft:`；旧 `ae2lt:fumo` 仅在猪咪方块上迁移为 `pigmeecraft:fumo`，不影响 LT 的其他玩偶。
- **数据与配置**：NBT / 自定义组件（含研究笔记清单、种子与完成状态）、编码样板、成就进度均自动兼容合并；首次启动时会将旧 `ae2lt-common.toml` 中的研究权重与首登礼物配置复制到 `pigmeecraft-common.toml`（不覆盖已有配置）。
- 完整迁移映射表见 [src/main/resources/pigmeecraft-migration.json](src/main/resources/pigmeecraft-migration.json)，请勿对整个 `ae2lt:` 命名空间执行全局替换。

---

## 开发版下载

推送到 `alpha` 分支后，GitHub Actions 会自动编译并运行单元测试，通过后更新滚动标签 [dev Pre-release](https://github.com/AE2-Lightning-Tech-Reborn/Pigmee-Craft/releases/tag/dev)（固定下载链接：[pigmee-craft-dev.jar](https://github.com/AE2-Lightning-Tech-Reborn/Pigmee-Craft/releases/download/dev/pigmee-craft-dev.jar)）。每次构建的版本、源码提交与 SHA-256 记录在 Release 说明及 `build-info.json` 中，Actions Artifact 保留 14 天。

---

## 正式发布

正式发布使用 GitHub Release：从对应分支构建正式 JAR（`-Pmod_version=<版本>`），再创建独立标签 `v<版本>+mc1.21.1-neoforge` 或 `v<版本>+mc1.20.1-forge`。发布前在草稿中附上 `pigmee-craft-<版本>+mc<游戏版本>-<加载器>.jar` 和单行 `SHA256SUMS`（64 位小写 SHA-256、两个空格、JAR 文件名）。`Release` 工作流会核对附件、版本和目标环境，不会重新构建 JAR，也不会改动滚动开发版。

若需复核已发布的附件，可在 GitHub Actions 中手动运行 `Release` 并填写对应标签。工作流只读取 GitHub Release，不会上传到其他平台。

## 本地构建与开发测试

构建环境需要 **JDK 21**。AE2、LT、Thunderbolt、Create、Productive Bees 与 GuideME 均作为编译期可选 API 依赖；本地构建时需通过 `-PlightningTechJar`（或本机 Maven 仓库）提供对应版本的 LT 依赖，必要时用 `-PthunderboltJar` 指定 Thunderbolt。

```sh
# 仅构建发布包
./gradlew build -PlightningTechJar=/absolute/path/to/ae2lt-2.1.4-alpha.2.jar

# 运行单元测试
./gradlew test -PlightningTechJar=/absolute/path/to/ae2lt-2.1.4-alpha.2.jar
```

### 运行时可选联动开关

开发客户端/服务端默认仅加载本体，可按需组合以下 Gradle 属性：

| 属性 | 说明 |
| --- | --- |
| `-PpigmeeWithAe2=true` | 加载 AE2（自动启用 GuideME） |
| `-PpigmeeWithLightningTech=true` | 加载 AE2 + LT + Thunderbolt（自动启用 GuideME） |
| `-PpigmeeWithGuideMe=true` | 仅加载 GuideME |
| `-PpigmeeWithCreate=true` | 加载 Create（可用 `-PpigmeeCreateJar=/path/to/create.jar` 指定版本） |
| `-PpigmeeWithProductiveBees=true` | 加载 Productive Bees（可用 `-PproductiveBeesJar` / `-PpigBeeGeckoJar` 指定版本） |
| `-PpigmeeUiMods=true` | 加载 JEI 与 Curios |
| `-PpigmeeWithCurios=true` | 独立加载 Curios |

### GameTest 与隔离探针

各模块与联动场景的专项 GameTest 及客户端探针脚本位于 `scripts/*.init.gradle`（测试源码位于 `src/jdb`，不会打入发布 jar）。常用入口示例：

```sh
# 仅本体 / AE2 / AE2+LT 可选联动验证
./gradlew -I scripts/pigmee-optional-ae2-test.init.gradle runGameTestServer -PlightningTechJar=/path/to/ae2lt.jar

# 高级猪咪存储元件（AE2）
./gradlew -I scripts/advanced-pigmee-cell-test.init.gradle runGameTestServer -PpigmeeWithAe2=true -PlightningTechJar=/path/to/ae2lt.jar

# 猪咪跑步轮（Create）
./gradlew -I scripts/pigmee-wheel-test.init.gradle runGameTestServer -PpigmeeWithCreate=true -PlightningTechJar=/path/to/ae2lt.jar

# GuideME 手册编译与条件目录验证
./gradlew -I scripts/pigmee-guide-test.init.gradle runGameTestServer -PpigmeeWithGuideMe=true -PlightningTechJar=/path/to/ae2lt.jar

# 猪bee（Productive Bees）
./gradlew -I scripts/pig-bee-test.init.gradle runGameTestServer -PpigmeeWithProductiveBees=true -PlightningTechJar=/path/to/ae2lt.jar
```

> 资源生成脚本：`scripts/generate_running_wheel_models.py` 用于生成跑步轮模型；`scripts/generate_pig_bee.py` 用于基于猪咪与原版蜜蜂资源生成猪bee 模型与贴图（需要 Python Pillow 及本地 Minecraft 客户端资源/源码 jar）。

---

## 来源与许可证

初始代码与美术资源提取自 `AE2-Lightning-Tech-Reborn/AE2-Lightning-Tech-Reborn`（提交 `6bc37c51c9f0d8c89c8ffd8e6e16e94fe163bb52`），保留原作者及第三方署名。

本项目采用 **GNU LGPL-3.0** 许可证开源，详见 [LICENSE](LICENSE) 与 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

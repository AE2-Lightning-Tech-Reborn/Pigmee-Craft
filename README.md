# Pigmee Craft / 猪咪工艺

Minecraft 1.20.1 / Forge 47.1.47, Java 17 独立模组，mod ID：`pigmeecraft`。本体不强制依赖 AE2、Lightning Tech 或 Thunderbolt。

当前 `1.20` 分支是 Forge 移植版。历史 NeoForge 1.21 测试源码、结构模板和初始化脚本分别归档在 `src/jdb-neoforge-1.21` 与 `scripts/neoforge-1.21`，供历史版本参考。本文中引用这些脚本的测试描述均属于 NeoForge 1.21 历史记录，不能用于本分支的 Forge 测试；本分支测试入口见“本地构建”。

AE2 和 Lightning Tech 均为可选联动。安装 AE2 时，支持 **AE2 15.4.10**；安装 LT 联动时，使用完成猪咪迁出的 **LT 2.1.4 或更高版本**及其需要的 AE2 和 Thunderbolt，不能与仍注册猪咪内容的旧 LT 版本同时使用。

| 内容 | 仅本体 | 安装 AE2 | 安装 AE2 + LT |
| --- | --- | --- | --- |
| 普通、装翅膀、飞天、彩虹、创造及超维猪咪，建筑、银行、储罐 | 注册并可使用 | 注册并可使用 | 注册并可使用 |
| 元件外壳、存储组件、普通及高级存储元件、口算单元、样板供应器、装配室、合成站 | 不注册 | 注册 | 注册 |
| 口算单元实现 | 无 | AE2 原版 CPU，256 B、基础单线程 | LT 时间轮实现 |
| 猪咪水晶催化器、研究笔记、焦黑仪式残片 | 不注册 | 不注册 | 注册 |
| 猪咪核心获取 | 成年猪站在铁块上受到下落铁砧伤害 | 同左 | 同左 |
| 创造猪咪 | 复制物品并保留数据与猪咪 | 同左 | 额外支持 LT 物品转换 |
| 佩戴猪咪将自然闪电显示为粉色 | 不启用 | 不启用 | 启用 LT 联动 |
| 彩虹猪咪雷击获取、研究仪式 | 不启用 LT 途径 | 不启用 LT 途径 | 启用 LT 联动 |

未加载 Create 时，不计组件及命名变体，三种环境分别注册 78、85、88 种物品（包含方块物品）。合成站继续使用 AE2 的终端实现，仅安装 AE2 时提供。日语翻译暂不提供，当前维护简体中文与英文。

独立配方使用原版材料：染料基底由黏土球与石英制作；猪咪储罐由空猪咪银行与炼药锅制作。安装 AE2 时额外保留硅制作染料基底、空陨石储罐升级猪咪储罐的配方。

超维猪咪由本体注册，可从创造栏获取、摆放和佩戴；研究仪式获取与超维材料转换仅在安装 LT 时启用，无 LT 时不新增生存获取配方。

猪咪的飞行、染色和物品复制属于本体能力。闪电感知、指定材料转换及彩虹猪咪雷击获取属于 LT 联动，每种猪咪保留一套固定物品提示，不额外追加联动文案；猪咪核心统一通过铁块上的成年猪受到下落铁砧伤害获取。

雷暴发生器、可观测黑洞、多维展开三个进度及其触发逻辑归 LT，由 LT 独立提供；开发阶段不迁移这些进度的旧存档记录。

Applied Create 玩偶的雷击彩蛋由 LT 提供，猪咪工艺不再包含这套触发逻辑、网络包和界面资源。Curios 佩戴检测，以及 JEI、EMI、Jade 对 LT 的适配通过独立桥接按需加载。

猪咪使用独立贴图、玩偶渲染、连接纹理和成就页。首次进服赠送沿用旧领取标记，迁移后不会重复发放。

## 猪咪工艺手册（GuideME）

可选安装 **GuideME 20.1.15–20.1.x**，用 **书 + 粉红色染料** 无序合成《猪咪工艺手册》，右键打开。手册也放在猪咪创造栏首位。将鼠标停在猪咪工艺物品上，长按 GuideME 的物品指南键（默认 G），可跳转到对应页面。

手册独立于 AE2/LT 的指南，维护简体中文与英文。左侧目录分为「入门」「猪咪玩法」「建造与储存」「联动」。展开「联动」后，Applied Energistics 2、AE2 Lightning Tech、Create、Productive Bees、Curios API 各自拥有可折叠的目录，再展开模组名称查看具体页面：AE2 存储、自动合成、合成站，LT 闪电与研究、水晶催化器，Create 跑步轮，PB 猪bee，Curios 佩戴说明。对应模组未安装时，整个目录及其页面不进入导航、搜索与物品索引。

彩虹猪咪来源、口算实现等说明随当前环境显示，搜索也只索引条件段落中实际显示的文字。超维猪咪研究日志继续通过物品指南键访问，不进入普通目录。普通合成图读取当前配方；染色布局、飞行激活、复制和仪式按实际步骤说明。

开发时添加 `-PpigmeeWithGuideMe=true` 可只加载 GuideME。`scripts/neoforge-1.21/pigmee-guide-test.init.gradle` 提供隔离的 `runGameTestServer` 和 `runClient`；客户端探针须先在对应 `build/guide-*/client/saves/PigmeeGuideReview` 准备可丢弃的测试存档。探针检查中英文全部页面编译、书本配方与打开、条件目录/搜索、物品索引和实际截图，不进入发布包。

## 猪咪跑步轮（Create 联动）

安装 Create 6.0.1–6.0.x 后提供 `pigmeecraft:pigmee_running_wheel`，不需要 LT。未安装 Create 时不注册跑步轮及其配方，其余猪咪内容仍可使用。

手持**普通猪咪**右键跑步轮放入一只，轮子两侧的轴心可以连接 Create 传动轴。空轮不产生动力，放入猪咪后持续提供一只手摇曲柄的动力；猪咪不会被消耗。跑动动画随实际网络转速变化，过载停转时也停止跑动。

| 状态 | 转速 | 单位应力 | 总应力容量（默认配置） | 持续时间 |
| --- | --- | --- | --- | --- |
| 普通跑步 | 32 RPM | 8 SU/RPM | 256 SU | 持续 |
| 喂食胡萝卜 | 64 RPM | 8 SU/RPM | 512 SU | 5 分钟（6000 游戏刻） |
| 喂食金胡萝卜 | 128 RPM | 32 SU/RPM | 4096 SU | 10 分钟（12000 游戏刻） |
| 胡萝卜钓竿诱导 | 128 RPM | 32 SU/RPM | 4096 SU | 30 分钟（36000 游戏刻） |
| 钓竿诱导后的罢工 | 不主动旋转 | 消耗 32 SU/RPM | 由外部转速决定 | 10 分钟（12000 游戏刻） |

普通跑步及胡萝卜加成的单位应力跟随 Create 的手摇曲柄容量配置；金胡萝卜固定为 **32 SU/RPM**。再次喂食相同食物刷新时长，不叠加倍数；金胡萝卜可覆盖普通胡萝卜，金胡萝卜生效期间喂普通胡萝卜不会消耗食物或覆盖加成。到期恢复普通跑步。使用服务器游戏刻计时，区块卸载期间继续计时，服务器关闭时暂停，睡觉或修改昼夜时间不会跳过等待。

手持**胡萝卜钓竿**右键有猪咪的轮子，会以金胡萝卜档运行 30 分钟，随后罢工 10 分钟。每次成功诱导只扣 **1 点耐久**，走原版扣耐久逻辑，支持耐久附魔；创造模式不扣耐久，耐久耗尽后直接损坏消失，不返还普通钓竿。诱导期间不能刷新计时或用食物覆盖。罢工期间喂一根**普通胡萝卜**会消耗它并立即恢复普通跑步，清除罢工周期；这根胡萝卜只用于复工，**不提供加速或 5 分钟加成**。金胡萝卜和胡萝卜钓竿不能解除罢工，无效操作不消耗物品或耐久。罢工时猪咪停止跑动，头顶每秒冒出两枚原版生气粒子；轮子不提供容量，并成为 **32 SU/RPM 的负载**：若外部网络以 128 RPM 带动它，会消耗 4096 SU；若没有其他动力，则停转。罢工结束后恢复普通跑步。

潜行空手右键取出猪咪，背包满时掉落在玩家附近；取出会清除普通食物加成，但钓竿诱导和罢工截止时间保存在猪咪物品上。取出、换轮子、拆轮子，或把猪咪摆成玩偶再敲下，均不能重置该周期。拆除轮子也会返还猪咪，保留名称等物品组件。轮缘与轴承使用 Create 的安山合金材质，木框与踏板使用深色橡木，传动轴沿用 Create 的轴材质。轮子使用三块木板、两根 Create 传动轴、两块铁锭和一个安山合金合成：

```text
板板板
轴  轴
铁合铁
```

NeoForge 1.21 历史验证入口：`./gradlew -I scripts/neoforge-1.21/pigmee-wheel-test.init.gradle runGameTestServer -PpigmeeWithCreate=true`；省略 `-PpigmeeWithCreate=true` 验证 Create 缺席时的启动与注册。可用 `-PpigmeeCreateJar=/path/to/create.jar` 验证其他 6.0.x 发布包。历史测试包含真实动力网络、喂食倍率/期限、刷新与降级规则、取出/拆除返还、组件存档及合成；客户端探针另验实际交互包、转速同步和模型。模型由 `scripts/generate_running_wheel_models.py` 生成，猪咪部件沿用既有模型与贴图署名。

此前通过 40 项单元测试、Create 6.0.10 下的 20 项跑步轮 GameTest、无 Create 的 1 项注册/启动 GameTest，以及有、无 Create 的真实客户端探针。20 项跑步轮测试还在仅有 Create、无 AE2/无 LT 的环境通过。客户端实际验证了钓竿扣耐久、工作/罢工/恢复同步、禁止重复诱导、金胡萝卜不能解除罢工、取出重放后继续罢工。本次复工更新通过 36 项单元测试、Create 6.0.10 + AE2 环境的 21 项 GameTest 和真实客户端探针；验证一根胡萝卜恢复基础转速、没有加速计时、解除实际网络过载，以及存读档和取出重放后保持复工。四台机械动力冲压机的实测覆盖了“普通胡萝卜仍然过载、金胡萝卜提高单位容量后恢复运转”。钓竿测试覆盖耐久附魔、主手/副手最后一次耐久损坏消失、创造模式、实际网络的供给转负载及过载恢复、存档和玩偶掉落的周期保留。计时验证检查配置刻数、存档截止刻和加速到期边界，未额外等待完整 5/10/30 分钟；本轮运行环境未加载 LT，不代表任意整合包兼容性验证。

## 猪咪烟火之星

像原版苦力怕图案一样，在工作台无序放入 **1 份火药 + 至少 1 份染料 + 1 只普通猪咪**，得到带「猪咪形」图案的烟火之星。普通猪咪会被消耗；不能同时加入另一种图案材料或第二只猪咪。

沿用原版烟火规则：合成时可加钻石获得拖尾、荧石粉获得闪烁；成品可再加染料设置渐变色，再与纸、火药合成烟花火箭。爆炸粒子描出猪咪的方形身体、短脚、眼睛和猪鼻。创造栏提供粉色猪咪烟火之星。

验证：`./gradlew -I scripts/neoforge-1.21/pigmee-firework-test.init.gradle runGameTestServer`；同一脚本的 `runClient` 验证粒子工厂与本地化。测试探针不进入发布 jar。

## 哈基咪

蜂蜜瓶 + 普通猪咪无序合成一个「哈基咪」（`pigmeecraft:hakimi_fumo`），返还玻璃瓶。手持右键朝准星方向吐出原版羊驼口水，同时播放原版猪灵愤怒音效（`minecraft:entity.piglin.angry`），命中造成 1 点伤害（半颗心），冷却 10 游戏刻（正常 TPS 下半秒），不消耗哈基咪或额外蜂蜜。主手、副手共用冷却；潜行右键方块可摆放，摆放后沿用猪咪的右键旋转，也支持头盔槽和 Curios 头部槽。

哈基咪验证：`./gradlew -I scripts/neoforge-1.21/hakimi-test.init.gradle runGameTestServer`（编译依赖 jar 参数同下文）。六项 GameTest 覆盖无序合成返瓶、主副手冷却、重复使用、潜行摆放及掉落、真实命中和墙体碰撞。`HakimiClientProbe` 在隔离的 `HakimiReview` 世界中检查客户端模型、实际发射/摆放数据包、猪灵愤怒音效的实际采样和播放次数；测试代码不会进入发布 jar。

## 猪猪之友

`pigmeecraft:pig_friendship` 是有益状态效果。获得效果的玩家可以空出双手，让附近的原版成年猪和幼猪像被胡萝卜吸引一样靠近并跟随。沿用原版诱惑 AI：基础搜索距离 10 格，靠近至 2.5 格以内停下，惊慌逃跑与繁殖优先。

当前通过指令或其他内容施加效果，不添加药水或酿造配方。例如，给予自己 3 分钟效果：

```mcfunction
/effect give @s pigmeecraft:pig_friendship 180 0
```

设计与交互规则见 [猪猪之友设计](docs/design/pig-friendship.md)。NeoForge 1.21 历史验证入口：`./gradlew -I scripts/neoforge-1.21/pig-friendship-test.init.gradle runGameTestServer`。

## 飞天猪咪

1. 在工作台用四块原版石头围住一根木棍，合成「木棍翅膀」：

   ```text
     石
   石棍石
     石
   ```

2. 手持翅膀右键已放置的普通猪咪，得到「装着木棍翅膀的猪咪」。朝向、自定义名称和旋转状态保留；此时佩戴还不能飞。
3. 将它敲下，从当前维度建筑高度上限附近丢出，让同一个掉落物一直落到世界最底层。主世界对应最高建筑层附近到最低一层基岩的上表面；不需要破坏最底层基岩。途中落地、被捡起、同维度传送或跨维度都会使本次尝试失效，不能分段累计。
4. 成功后变成「飞天猪咪」，返回丢出者，并弹出隐藏挑战成就「这也能飞？？？」。背包已满则落在丢出者身边；玩家离线时，已激活的掉落物会悬停并保留，等其所在区块加载且玩家上线后再返回。

飞天猪咪可放在原版头盔槽或 Curios 的功能性头部槽，双击跳跃起飞。水平、上升和下降的飞行速度都是正常创造飞行的 **1/4**；普通创造/旁观模式的速度不变。摘下只移除猪咪提供的飞行，保留其他来源的能力。背包、手持或外观槽不生效；不安装 Curios 也能使用原版头盔槽。

创造栏同时提供木棍翅膀、未激活猪咪和已激活飞天猪咪。新内容只使用 `pigmeecraft:` ID，旧 LT 内容的迁移映射保持不变。

NeoForge 1.21 历史飞行和激活测试：`./gradlew -I scripts/neoforge-1.21/flying-pigmee-test.init.gradle runGameTestServer -PlightningTechJar=/absolute/path/to/ae2lt-2.1.4.jar`；加 `-PpigmeeFlightWithCurios=false` 验证无 Curios 环境。历史客户端探针位于 `src/jdb-neoforge-1.21`。

## 猪bee（Productive Bees 联动）

安装可选前置 **Productive Bees 1.20.1-12.6.x**后，给普通原版蜜蜂喂食 **1 个普通猪咪**即可转化为「猪bee」。猪咪消耗，蜜蜂替换为 PB 的自定义蜜蜂 `pigmeecraft:pig_bee`；创造栏也提供对应刷怪蛋。

**猪咪核心是采粉物**：将核心放入 PB 的喂食台（Feeding Slab），猪bee 会从中采粉，核心不消耗。普通猪咪仅用于转化，不作为花。资源产物暂未决定，本版本不添加猪bee 蜜脾、蜂箱资源产出或离心配方。

外观从已有普通猪咪模型裁剪：保留原脸、鼻子和四条短腿，将主体从 13 单位深缩为 10 单位；粉色头部占前 5 单位，完整保留两侧耳朵的原始像素。后腹、翅膀、尾针与扇翅动作取自 Minecraft 1.20.1 原版蜜蜂。猪咪脸部像素直接复用，蜂身条纹与翅膀像素直接裁自原版贴图。未装 GeckoLib 时使用原生模型；装有 GeckoLib 时使用 PB 的 Gecko 模型加载方式，GeckoLib 并非必需。不安装 PB 时不加载联动代码或转化配方，原有猪咪内容照常使用。

NeoForge 1.21 历史验证入口为 `scripts/neoforge-1.21/pig-bee-test.init.gradle`，以 `-PpigmeeWithProductiveBees=true` 开启联动运行环境；`-PproductiveBeesJar=/path/to/productivebees.jar` 可指定测试版本，`-PpigBeeGeckoJar=/path/to/geckolib.jar` 可验证 Gecko 渲染。历史测试覆盖喂食转化、实际飞行采粉且核心保留、蜜蜂存读档、暂不产资源，以及无 PB 的服务端与客户端启动。历史客户端探针位于 `src/jdb-neoforge-1.21`。`scripts/generate_pig_bee.py` 读取仓库内的原猪咪模型/贴图和本地原版蜜蜂资源，生成一致的原生/Gecko 模型及四种状态贴图。重新生成需要 Python Pillow，并传入 `--minecraft-jar /path/to/client-resources.jar --minecraft-sources /path/to/mapped-sources.jar`；后者须含 `net/minecraft/client/model/BeeModel.java`，可使用 Forge 开发构建生成的 sources jar。

客户端探针会改造测试世界，须先在对应 `build/pig-bee-native/client/saves/PigBeeReview`、`build/pig-bee-gecko/client/saves/PigBeeReview` 或 `build/pig-bee-absent/client/saves/PigBeeReview` 准备可丢弃的隔离存档。当前验证版本为 PB 目标版本为 `1.20.1-12.6.x`；当前 Forge 移植尚未完成 PB 客户端运行验证。

## 猪咪银行与猪咪储罐

- **猪咪银行** `pigmeecraft:pigmee_bank`：只存一种物品，组件也必须相同，不设容量上限；账本使用大整数。界面里 Shift 点击背包直接存入，Shift 点击左侧输出槽直接取出；普通点击、右键半组和数字键取出也可用。背包满时不扣款。
- **猪咪储罐** `pigmeecraft:pigmee_tank`：单种流体，容量 **8192 B = 8192000 mB**，按剩余本金占用容量。由 **空猪咪银行 + 炼药锅** 无序合成；安装 AE2 时也接受空陨石储罐（`ae2:sky_stone_tank`）；有余款的银行不能用于合成。支持右键桶、界面容器按钮、Shift 点击背包容器及各面的 Forge 流体能力。桶取出须有1000 mB可取量，较小余额可通过管道提取。

存入立即收取 **50% 保管费**。新款以50%的返还比例按本金加权并入，所以已有存款的整体比例会下降。取出只扣除 `取出量 ÷ 当前返还比例` 的本金，**返还比例及后续计息进度不变**；本金中的小数会保留。例如存100件，在50%时取25件，剩50件本金，随后仍可增长到接近47.5件的返还量。

不追加时，初始曲线为 `r(t) = 0.95 - 0.45 / (1 + t / T)`，默认 `T = 120000` 游戏刻（5个游戏日），因此 **10个游戏日达到80%**，之后越来越慢地趋近但不超过95%。追加存款后从新的加权比例继续同一条曲线；增长速度与总数量无关。界面实时显示剩余本金、含小数的预计返还量、实际可取量和返还百分比，超长数量可悬停查看完整值。

物品以整件、流体以整mB取出，小数本金继续留存；永远不足1件/1mB的尾数可以手动清除，以更换种类，也可继续追加同种资源累计。拆除按当时可取量结算，结算余款保存在掉落的银行/储罐方块中，重新放置后领取，不会再次扣保管费或计息，也不会产生海量掉落物。旧版银行的存款和待存槽可迁移，待存物品优先原样取回。

服务器停止时不计息，区块卸载不影响累计；使用服务器游戏刻，睡觉和改昼夜时间不会跳过等待。`pigmeecraft-common.toml` 的 `[pigmeeBank].timeScaleTicks` 控制新账户的曲线时间尺度；旧试用配置若为24000，可改成120000使用10日80%的速度。每次追加以新的加权比例更新起点，取出不更新起点。

测试脚本：`scripts/pigmee-bank-test.init.gradle`，使用独立的 `build/bank-validation` 输出目录。覆盖账本数学、不限量存储、部分取款、存档/旧数据迁移、方块拆除重放、流体模拟及桶交互，并提供真实客户端存取和界面探针。探针不进入发布jar。

## 旧存档迁移

升级时一起安装拆分版 LT 与本附属，先备份存档。不要先移除旧版猪咪内容、单独启动并保存世界，再补装本附属：已经被游戏删除的数据无法由 ID 迁移恢复。

- 迁出内容使用 `pigmeecraft:`；旧 `ae2lt:` 物品、方块、方块实体、仪式实体、菜单和配方序列化器 ID 通过注册表别名读取。普通猪咪迁为 `pigmeecraft:pigmee_fumo`；旧 `ae2lt:fumo` 方块实体仅在猪咪方块上迁为 `pigmeecraft:fumo`，不改 LT 的其他作者玩偶。
- 原有 NBT / 自定义组件字段保持兼容。研究笔记的材料顺序、种子、完成标记和旧材料 ID 保留并迁移。
- 旧配方 ID 可继续用于配方书和已有编码样板。成就进度在读取时合并到新 ID，保存后使用新命名空间。
- 首次启动时，旧 `ae2lt-common.toml` 中的研究权重和首登礼物设置复制到 `pigmeecraft-common.toml`；已有附属配置不会被覆盖。
- 精确迁移清单见 [pigmeecraft-migration.json](src/main/resources/pigmeecraft-migration.json)。不要对整个 `ae2lt:` 命名空间做全局替换。

## 构建与测试

### Forge 1.20.1 开发版

推送到 `1.20` 后，GitHub Actions 构建并运行单元测试，成功后更新 [Forge 开发版 Release](https://github.com/AE2-Lightning-Tech-Reborn/Pigmee-Craft/releases/tag/dev-1.20.1)。[固定下载链接](https://github.com/AE2-Lightning-Tech-Reborn/Pigmee-Craft/releases/download/dev-1.20.1/pigmee-craft-dev.jar) 对应这一分支最近成功发布的产物。各次成功构建的 Actions Artifact 保留 14 天。

`dev-1.20.1` 为滚动 Pre-release 标签。版本、源码提交、构建时间及 SHA-256 记录在 Release 和 `build-info.json` 中。CI 使用 Java 17，并下载固定版本的 Forge LT 与 Thunderbolt 发布包，核对 SHA-256 及 Forge 元数据后作为编译 API。更新 `lt_version` 或 `thunderbolt_version` 时，同步更新 `.github/workflows/dev-build.yml` 的 `LIGHTNING_TECH_SHA256` 或 `THUNDERBOLT_SHA256`。

### 本地构建

使用 JDK 17。AE2、LT 与 Thunderbolt 作为编译期 API 依赖，构建前提供对应 jar 或本机 Maven 依赖。本地 LT 和 Thunderbolt JAR 使用 `名称-版本.jar` 格式。开发运行默认只加载本体；添加 `-PpigmeeWithAe2=true` 加载 AE2，添加 `-PpigmeeWithLightningTech=true` 加载 AE2、LT 和 Thunderbolt。`-PpigmeeUiMods=true` 添加 JEI、EMI 与 Curios。

安装时使用 `build/libs/pigmee-craft-forge-1.20.1-<版本>.jar`（内含 MixinExtras），不要使用 `-slim.jar`。`runGameTestServer` 在 `build/gametest` 下按联动组合隔离银行、数据包和维度回归的测试世界；也可用 `scripts/pigmee-bank-test.init.gradle` 或 `scripts/pigmee-dimension-test.init.gradle` 单独运行。

```sh
./gradlew build -PlightningTechJar=/absolute/path/to/ae2lt-2.1.4.jar \
  -PthunderboltJar=/absolute/path/to/thunderbolt-2.0.5.jar
./gradlew runGameTestServer -PlightningTechJar=/absolute/path/to/ae2lt-2.1.4.jar \
  -PthunderboltJar=/absolute/path/to/thunderbolt-2.0.5.jar
./gradlew runGameTestServer -PpigmeeWithCreate=true \
  -PlightningTechJar=/absolute/path/to/ae2lt-2.1.4.jar \
  -PthunderboltJar=/absolute/path/to/thunderbolt-2.0.5.jar
./gradlew runGameTestServer -PpigmeeWithLightningTech=true -PpigmeeMigrationTest \
  -PlightningTechJar=/absolute/path/to/ae2lt-2.1.4.jar \
  -PthunderboltJar=/absolute/path/to/thunderbolt-2.0.5.jar
```

JDB 编译会自动清理该任务的旧类输出，切换迁移、Create 或专项探针时会按本次源集重新编译。

合成站专项使用 `./gradlew -I scripts/pigmee-station-gametest.init.gradle runGameTestServer -PpigmeeWithAe2=true`。客户端交互与 EMI 填充验证使用 `scripts/pigmee-station-client.init.gradle`，添加 `-PpigmeeWithAe2=true -PpigmeeUiMods=true` 并执行 `runClient`，会在独立目录创建测试世界并写入结果。IPN 验证见 [合成站与 IPN 回归](scripts/pigmee-ipn-client.md)。以上命令使用与本地构建相同的 LT 和 Thunderbolt 编译 API 参数。

Forge 客户端探针使用独立目录。维度探针由 `./gradlew -I scripts/pigmee-dimension-test.init.gradle runClient` 启动两次以验证重启，在 `build/dimension-validation/client/config/pigmeecraft-common.toml` 中将 `pigmeeDimensions.maxOwnedPerPlayer` 设为 3，供测试创建三种维度。银行探针使用 `scripts/pigmee-bank-test.init.gradle`，需要在 `build/bank-validation/client/saves` 中准备可丢弃的 `PigmeeBankReview` 世界。

跑步轮客户端探针使用 `scripts/pigmee-wheel-client-test.init.gradle`，需要在 `build/wheel-client-validation/client/saves` 中准备可丢弃的 `PigmeeWheelReview` 世界。运行 `./gradlew -I scripts/pigmee-wheel-client-test.init.gradle runClient -PpigmeeWithCreate=true`，并提供上面的 LT/Thunderbolt 编译依赖参数。探针会修改测试世界中的方块和玩家物品，并检查真实交互、转速同步和渲染模型。

远程视角客户端探针使用 `./gradlew -I scripts/pigmee-render-client-test.init.gradle runClient`，并提供上面的 LT/Thunderbolt 编译依赖参数。添加 `-PpigmeeRenderWithEmbeddium=true` 可在 Embeddium 0.3.31 环境运行。两种环境分别使用 `build/render-client-validation/vanilla/client` 和 `build/render-client-validation/embeddium/client`，自动创建或复用可丢弃的 `PigmeeRenderReview` 世界，并修改其中的方块和玩家物品。运行时保持游戏窗口处于前台。

探针启用实验性猪咪遥控功能，验证英文模组显示名、遥控器真实交互、远处区块与视角、渲染区块重载及退出后返回本体。结果写入测试目录的 `pigmee-render-result.txt`，重载前后截图保存在 `screenshots` 中；缺少本次运行的通过报告会使 Gradle 任务失败。

### NeoForge 1.21 历史验证记录

`scripts/neoforge-1.21/pigmee-optional-ae2-test.init.gradle` 使用 `build/optional-ae2-core`、`build/optional-ae2-ae2`、`build/optional-ae2-lt` 分别验证无联动、AE2、AE2 + LT 环境；测试覆盖条件注册、配方、进度、原版材料获取、银行储罐及飞行，AE2 环境追加自动合成与合成站测试。

旧的 `scripts/neoforge-1.21/pigmee-independence-test.init.gradle` 在额外指定 `-PpigmeeWithAe2=true` 时，分别使用 `build/standalone-validation` 和 `build/with-lt-validation`，验证两种环境的注册、合成 CPU 实际执行、普通猪咪迁移、首登赠送、复制、银行储罐和真实客户端显示。`-PpigmeeUiMods=true` 同时加载 JEI、EMI、Jade、Curios；`-PpigmeeCuttingBoardJar=/path/to/FarmersDelight.jar` 加入相邻储存完整回归。

可选联动与固定提示验证：36 项本体单元测试通过；仅本体 35 项、AE2 环境 41 项、AE2 + LT 环境 46 项、仅 Create（无 AE2）环境 46 项 GameTest 通过，包含各环境固定物品提示、Curios 功能槽与外观槽、跑步轮与烟火之星回归。雷击彩蛋的 4 项显示状态、范围与网络包测试随实现保留在 LT。真实客户端分别验证了仅本体、仅本体 + JEI/EMI/Jade/Curios、AE2 环境的银行储罐交互及全部已注册模型，AE2 客户端另验证合成站界面；LT 客户端验证了自然闪电标记同步、佩戴时的粉色闪电及人工闪电保持原色。JEI 与 EMI 同装时存在重复配方 ID 日志，未影响上述操作。

此前 AE2 必需版本的验证记录：40 项单元测试、41 项无 LT GameTest、120 项有 LT GameTest 全部通过。两种环境的真实客户端都验证了银行、储罐的存取和计数同步、合成站界面以及已注册方块/物品的模型；另分别加载 JEI、EMI、Jade、Curios 验证客户端启动与这些操作。以上不代表任意整合包中的所有交互均已覆盖。

`scripts/neoforge-1.21/pigmee-doll-world-test.init.gradle` 使用旧 Pigmee `1.0.0-alpha.2` + LT `2.1.4-alpha.1` 生成隔离存档；新版本在有、无 LT 两种环境中各加载并保存两次，五种猪咪的物品名称、已放置方块朝向、名称和旋转状态均保留。五种为普通、彩虹、创造、装翅膀和飞天猪咪。此前 81 种物品、74 种方块的全面迁移结果属于最初拆分版本，并未在本轮重新生成全套旧世界。此探针通过 `-PpigmeeFixtureBuild=build/独立目录` 隔离构建及世界，旧版本使用 `-PpigmeeWorldMode=create -PpigmeeProbeRoot=/path/to/new/Pigmee-Craft`，新版本使用默认 `verify` 模式。

历史 GameTest、客户端探针和世界迁移探针位于 `src/jdb-neoforge-1.21`。Forge 1.20 GameTest 位于 `src/jdb`，测试源码均不进入发布 jar。重载掉落表测试需要独立世界，不能与其他催化器测试同时执行。

## 来源与许可证

初始代码与资源提取自 `AE2-Lightning-Tech-Reborn/AE2-Lightning-Tech-Reborn`，提交 `6bc37c51c9f0d8c89c8ffd8e6e16e94fe163bb52`。保留原作者信息及第三方资源声明。许可证为 LGPL-3.0，见 [LICENSE](LICENSE) 和 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 高级猪咪存储元件（AE2 联动）

容量 256 KiB、256 种物品，每种类型占用 512 字节。由猪咪元件外壳、猪咪存储组件和 AE2 256k 存储组件无序合成；空元件可拆回材料。仅在运行中的 ME 驱动器／ME 箱内，每 20 个运行刻固定吃掉自身的 1 根胡萝卜，口粮总量只能为 1～64 根，其他元件不代供。每个运行刻先检查口粮：0 根饿死，超过 64 根撑死；吃完最后一根也立即饿死。两者都会永久销毁元件与全部内容，不会只截断或吞掉多余胡萝卜。不同名称的胡萝卜合并计数。新合成的元件默认内置 8 根胡萝卜，提供约 8 秒运行缓冲；空元件可先用 ME IO 端口装入 1～64 根口粮再投入运行。自动供粮须控制上限。断电、取出和卸载时暂停，不补扣离线时间，零碎计时保留；有内部电量的 ME 箱也计时。金胡萝卜不是口粮。

高级元件专用验证：`scripts/neoforge-1.21/advanced-pigmee-cell-test.init.gradle`，使用 `-PpigmeeWithAe2=true` 运行 AE2 场景；不带该属性验证无 AE2 的注册与启动边界。开发测试和客户端探针不进入发布 jar。

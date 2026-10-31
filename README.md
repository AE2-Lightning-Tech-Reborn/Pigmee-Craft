# Pigmee Tech / 猪咪科技

Minecraft 1.21.1 / NeoForge 附属，mod ID：`pigmeetech`。

从 **AE2 Lightning Tech Reborn** 的 `alpha` 分支拆出猪咪设备、猪咪变体、建材、存储元件、彩虹染色、研究笔记、仪式和彩蛋演出。闪电本体保留普通 `ae2lt:pigmee_fumo`、过载 TNT 爆炸触发和神秘元件抽取机制；未安装本附属时不会抽出研究笔记。

需要匹配的拆分版 LT **2.1.4-alpha.1 或更高版本**、AE2 19.2.17 和 Thunderbolt Core Reborn 2.0.3。首次拆分发布对应 LT 分支 `refactor/pigmee-tech-extraction-alpha-20261031`。不能与仍自带完整猪咪内容的 LT 2.1.3 同时使用。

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

创造栏同时提供木棍翅膀、未激活猪咪和已激活飞天猪咪。新内容只使用 `pigmeetech:` ID，旧 LT 内容的迁移映射保持不变。

飞行和激活测试：`./gradlew -I scripts/flying-pigmee-test.init.gradle runGameTestServer -PlightningTechJar=/absolute/path/to/ae2lt-2.1.4-alpha.1.jar`；加 `-PpigmeeFlightWithCurios=false` 验证无 Curios 环境。真实客户端探针位于 `src/jdb`，不会进入发布 jar。

## 猪咪银行与猪咪储罐

- **猪咪银行** `pigmeetech:pigmee_bank`：只存一种物品，组件也必须相同，不设容量上限；账本使用大整数。界面里 Shift 点击背包直接存入，Shift 点击左侧输出槽直接取出；普通点击、右键半组和数字键取出也可用。背包满时不扣款。
- **猪咪储罐** `pigmeetech:pigmee_tank`：单种流体，容量 **8192 B = 8192000 mB**，按剩余本金占用容量。由 **空猪咪银行 + 空陨石储罐（`ae2:sky_stone_tank`）** 无序合成；有余款的银行不能用于合成。支持右键桶、界面容器按钮、Shift 点击背包容器及各面的 NeoForge 流体接口。桶取出须有1000 mB可取量，较小余额可通过管道提取。

存入立即收取 **50% 保管费**。新款以50%的返还比例按本金加权并入，所以已有存款的整体比例会下降。取出只扣除 `取出量 ÷ 当前返还比例` 的本金，**返还比例及后续计息进度不变**；本金中的小数会保留。例如存100件，在50%时取25件，剩50件本金，随后仍可增长到接近47.5件的返还量。

不追加时，初始曲线为 `r(t) = 0.95 - 0.45 / (1 + t / T)`，默认 `T = 120000` 游戏刻（5个游戏日），因此 **10个游戏日达到80%**，之后越来越慢地趋近但不超过95%。追加存款后从新的加权比例继续同一条曲线；增长速度与总数量无关。界面实时显示剩余本金、含小数的预计返还量、实际可取量和返还百分比，超长数量可悬停查看完整值。

物品以整件、流体以整mB取出，小数本金继续留存；永远不足1件/1mB的尾数可以手动清除，以更换种类，也可继续追加同种资源累计。拆除按当时可取量结算，结算余款保存在掉落的银行/储罐方块中，重新放置后领取，不会再次扣保管费或计息，也不会产生海量掉落物。旧版银行的存款和待存槽可迁移，待存物品优先原样取回。

服务器停止时不计息，区块卸载不影响累计；使用服务器游戏刻，睡觉和改昼夜时间不会跳过等待。`pigmeetech-common.toml` 的 `[pigmeeBank].timeScaleTicks` 控制新账户的曲线时间尺度；旧试用配置若为24000，可改成120000使用10日80%的速度。每次追加以新的加权比例更新起点，取出不更新起点。

测试脚本：`scripts/pigmee-bank-test.init.gradle`，使用独立的 `build/bank-validation` 输出目录。覆盖账本数学、不限量存储、部分取款、存档/旧数据迁移、方块拆除重放、流体模拟及桶交互，并提供真实客户端存取和界面探针。探针不进入发布jar。

## 旧存档迁移

升级时一起安装拆分版 LT 与本附属，先备份存档。不要先移除旧版猪咪内容、单独启动并保存世界，再补装本附属：已经被游戏删除的数据无法由 ID 迁移恢复。

- 迁出内容使用 `pigmeetech:`；旧 `ae2lt:` 物品、方块、方块实体、仪式实体、菜单和配方序列化器 ID 通过注册表别名读取。普通猪咪 ID 不变。
- 原有 NBT / 自定义组件字段保持兼容。研究笔记的材料顺序、种子、完成标记和旧材料 ID 保留并迁移。
- 旧配方 ID 可继续用于配方书和已有编码样板。成就进度在读取时合并到新 ID，保存后使用新命名空间。
- 首次启动时，旧 `ae2lt-common.toml` 中的研究权重和首登礼物设置复制到 `pigmeetech-common.toml`；已有附属配置不会被覆盖。
- 精确迁移清单见 [pigmeetech-migration.json](src/main/resources/pigmeetech-migration.json)。不要对整个 `ae2lt:` 命名空间做全局替换。

## 构建与测试

使用 JDK 21。先构建匹配的 LT 分支及 Thunderbolt 依赖，或将它们发布到本机 Maven 仓库。

```sh
./gradlew build -PlightningTechJar=/absolute/path/to/ae2lt-2.1.4-alpha.1.jar
./gradlew runGameTestServer -PpigmeeMigrationTest -PlightningTechJar=/absolute/path/to/ae2lt-2.1.4-alpha.1.jar
./gradlew -I scripts/regression-test.init.gradle runGameTestServer \
  -PpigmeeCuttingBoardJar=/absolute/path/to/FarmersDelight-1.21.1.jar \
  -PlightningTechJar=/absolute/path/to/ae2lt-2.1.4-alpha.1.jar
./gradlew -I scripts/regression-test.init.gradle runGameTestServer -PpigmeeHarvestReload \
  -PlightningTechJar=/absolute/path/to/ae2lt-2.1.4-alpha.1.jar
```

另有真实旧版世界升级测试，已验证 81 种物品、74 种方块及元件内容在迁移加载和保存重启后保持；迁移脚本为 `scripts/world-migration-test.init.gradle`。

GameTest、客户端探针和世界迁移探针位于 `src/jdb`，不会进入发布 jar。重载掉落表测试需要独立世界，不能与其他催化器测试同时执行。

## 来源与许可证

初始代码与资源提取自 `AE2-Lightning-Tech-Reborn/AE2-Lightning-Tech-Reborn`，提交 `6bc37c51c9f0d8c89c8ffd8e6e16e94fe163bb52`。保留原作者信息及第三方资源声明。许可证为 LGPL-3.0，见 [LICENSE](LICENSE) 和 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

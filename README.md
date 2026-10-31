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

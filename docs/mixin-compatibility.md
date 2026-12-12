# Mixin 分类与兼容性（Forge 1.20.1）

Minecraft 1.20.1 / Forge 的 Mixin 入口通过 JAR 清单 `MixinConfigs` 与 `build.gradle` 注册，并同步声明在 `META-INF/mods.toml`。由于 Forge 1.20.1 不支持 `requiredMods`，可选联动配置统一由 `PigmeeOptionalMixinPlugin` 在 Mixin 解析目标类前按 `LoadingModList` 门控；客户端注入位于对应 JSON 的 `client` 列表。

| 配置 | 作用和兼容性边界 |
| --- | --- |
| `pigmeecraft.mixins.json` | `core` 下按原版铁砧猪咪行为、猪之友谊、配方、飞行、旧数据迁移和维度分组，不包含工作站和可选模组注入。 |
| `pigmeecraft.workstation.mixins.json` | 工作站独立配置（`mixin.workstation` 及 `client`），由 `PigmeeWorkstationMixinPlugin` 按 `[workstation] enabled` 门控。工作站默认开启，装有 Sodium 或 Embeddium 时跳过原版区段原点注入；在 `config/pigmeecraft-common.toml` 设置 `[workstation] enabled = false` 并重启后停用全部工作站 Mixin。 |
| `pigmeecraft.workstation.corpse.mixins.json` | 安装 Corpse 且启用工作站时，允许所有者打开已确认死亡代理的尸体容器。兼容 dev (`interact`) 与生产 SRG (`m_6096_`) 并保留 `require = 0`。 |
| `pigmeecraft.ae2.mixins.json` | AE2 15.x 的进阶存储元件类型上限、合成站供电与配方填充、拆解与菜单构造器访问器。上限注入限定在 `BasicCellInventory` 构造器的两处 `63` 常量。 |
| `pigmeecraft.anvilcraft.mixins.json` | AnvilCraft 1.4.x 的锻造菜单集成注入。 |
| `pigmeecraft.cataclysm.mixins.json` | Cataclysm 3.x（1.20.1）的战斗、弹射物、地形保护、跟踪箭 tick 与两个宠物模型访问器。宠物渲染层通过 Forge `EntityRenderersEvent.AddLayers` 注册。 |
| `pigmeecraft.ipn.mixins.json` | AE2 与 Inventory Profiles Next 同时安装时，拦截合成站虚拟库存格的划动副操作。 |
| `pigmeecraft.lt.mixins.json` | AE2 与 AE2 Lightning Tech 同时安装时，根据自然雷来源和佩戴状态调整原版闪电渲染颜色。 |

## 保留与精简的注入

- 烟火星的原版配方同时负责形状、染料和重复材料规则。Pigmee 形状通过 `FireworkStarRecipeMixin` 的 `@WrapOperation` 仅扩展形状判定和查表结果，不再修改原版静态字段。
- 旧进度在 `Streams.parse` 之后、原版消费进度前通过 `LegacyAdvancementProgressMixin` 迁移，且仅在存在旧键时深拷贝 JSON。
- AE2 进阶存储元件类型上限通过 `@ModifyExpressionValue` 仅作用于 `BasicCellInventory` 构造器。

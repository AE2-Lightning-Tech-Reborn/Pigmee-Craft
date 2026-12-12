# Mixin 分类与兼容性

Minecraft 1.21.1 / NeoForge 的 Mixin 入口在 `neoforge.mods.toml`。可选联动通过 `requiredMods` 在加载器注册配置前检查依赖，客户端注入在对应 JSON 的 `client` 列表中。工作站模块拆分为独立配置 `pigmeecraft.workstation.mixins.json` 与 `pigmeecraft.workstation.corpse.mixins.json`，均由 `PigmeeWorkstationMixinPlugin` 控制加载。工作站默认开启，装有 Sodium 或 Embeddium 时会跳过原版区段原点注入。在 `config/pigmeecraft-common.toml` 中设置 `[workstation] enabled = false` 并重启后，所有工作站 Mixin 都会停用。

| 配置 | 作用和兼容性边界 |
| --- | --- |
| `pigmeecraft.mixins.json` | `core` 下按原版铁砧猪咪行为、猪之友谊、配方、飞行、旧数据迁移和维度分组，不包含工作站注入。原版铁砧猪咪行为在单独安装 Pigmee Craft 时也可用。 |
| `pigmeecraft.workstation.mixins.json` | 工作站独立配置（`mixin.workstation` 及 `client`），涵盖代理死亡消息抑制、原生动作/菜单保护、宿主崩溃恢复、睡眠人数过滤、实体配对与远距区块/实体/声音同步，以及客户端远程视角渲染与音频隔离。装有 Sodium 或 Embeddium 时通过插件跳过 `PigmeeRenderOriginMixin`。 |
| `pigmeecraft.workstation.corpse.mixins.json` | 安装 Corpse 模组时，允许工作站所有者打开其已确认死亡代理留下的尸体容器。依赖 `CorpseEntity#interact` 中的 UUID 比较调用，并保留 `require = 0`。 |
| `pigmeecraft.ae2.mixins.json` | AE2 的进阶存储元件类型上限和合成站配方填充。上限注入依赖库存构造器中的两处限制值，配方填充依赖共享网络包里初始化后的两个局部变量。 |
| `pigmeecraft.anvilcraft.mixins.json` | AnvilCraft 的锻造菜单、落砧配方和铁砧炮。主要依赖 AnvilCraft 的菜单与配方方法及其调用点，跨版本需核对这些目标。 |
| `pigmeecraft.cataclysm.mixins.json` | Cataclysm 的战斗、弹射物、地形保护和两个宠物模型访问器。宠物渲染层通过 NeoForge 事件注册。两个模型的挂点使用私有字段，Boss 判定和技能调用点也依赖 Cataclysm 内部实现。 |
| `pigmeecraft.ipn.mixins.json` | AE2 与 Inventory Profiles Next 同时安装时，拦截合成站虚拟库存格的划动副操作。此处依赖 IPN 的点击器和原始槽位记录。 |
| `pigmeecraft.lt.mixins.json` | AE2 与 AE2 Lightning Tech 同时安装时，根据自然雷来源和佩戴状态调整原版闪电渲染颜色。此处依赖闪电渲染器的顶点生成调用。 |

## 保留与精简的注入

- 烟火星的原版配方同时负责形状、染料和重复材料规则。Pigmee 形状只扩展形状判定和查表结果，继续使用原版配方 ID 与序列化器。彩虹染色从当前配方推导染色系列，需要覆盖服务端重载和客户端替换配方集合。
- 旧进度在 JSON 解析后、原版消费进度前迁移。旧配方 ID 要兼容通过 `byKey` 查找的配方书和 AE2 样板。Fumo 方块实体需要在按 ID 创建实例前，结合方块类型决定是否迁移。
- 猪之友谊改变猪的引诱目标与骑乘输入。飞行试炼要在直接移动掉落实体时立即中断。霜猪咪能戴在头部或饰品栏，NeoForge 的细雪行走扩展由脚部物品提供，因此保留针对细雪行走判定的注入。
- 工作站代理丢弃保护直接通过 `PigmeeServerPlayer#drop(boolean)` 覆写实现，不再注入 `ServerPlayer#drop(Z)Z` 或依赖其局部变量索引；原 `GameRenderer#pick` 视线与交互距离包装已合并至 `PigmeeViewEffectsMixin`，减少重复目标类声明。
- 工作站菜单覆写保护（`PigmeeMenuActionGuardMixin`）、远距区块追踪判定（`PigmeeRemoteChunkTrackingMixin`）与客户端远距区块回退/计数（`PigmeeClientChunkCacheMixin`）统一使用 MixinExtras `@ModifyReturnValue` 串联返回值；`PigmeeSleepStatusMixin` 在无工作站代理的维度中直接返回原列表零分配。
- 工作站远程视角同时依赖区块缓存、追踪与渲染位置。工作站代理的资料包须先于生成包，NeoForge 的实体 pairing 回调在生成包之后追加数据。动态维度创建还需要服务端当前的存档会话和执行器。[NeoForge 实体同步文档](https://docs.neoforged.net/docs/1.21.1/networking/entities/)
- Cataclysm 的技能修正发生在伤害、位移、冷却和地形操作的具体调用点。能继续执行原操作的路径调用 `Operation.call`，允许其他包装器串联。穿戴对应猪咪时绕过 Boss 内部伤害上限的逻辑仍在 `hurt` 内处理，因为远距判定可在 NeoForge 伤害事件发生前结束伤害流程。[MixinExtras WrapOperation 文档](https://github.com/LlamaLad7/MixinExtras/wiki/WrapOperation)

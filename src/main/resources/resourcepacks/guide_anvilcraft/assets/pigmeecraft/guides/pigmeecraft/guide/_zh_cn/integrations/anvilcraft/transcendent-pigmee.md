---
navigation:
  title: 超限猪咪
  icon: pigmeecraft:transcendent_pigmee_fumo
  position: 30
  parent: pigmeecraft:integrations/anvilcraft/index.md
item_ids:
  - pigmeecraft:transcendent_pigmee_fumo
  - pigmeecraft:enchanted_golden_carrot
---

# 超限猪咪

<BlockImage id="pigmeecraft:transcendent_pigmee_fumo" scale="3" />

<ItemLink id="pigmeecraft:transcendent_pigmee_fumo" /> 是铁砧工艺猪咪进阶线的终极形态，默认自带**永恒**属性，可在浮霜与余烬模式间自由切换，既可蓄力投掷或作为铁砧发射器弹药，也可充当可复用的万能锻造模板。

## 获取方式

- **余烬锻造台（二合一锻造）**：使用 <ItemLink id="anvilcraft:two_to_one_smithing_template" /> + <ItemLink id="anvilcraft:multiphase_transcendium" />，合并[余烬猪咪](ember-pigmee.md)与[浮霜猪咪](frost-pigmee.md)锻造而成。

<OptionalSection modId="anvilcraft_pigsplus">

- **铁砧碰撞（AnvilCraft: PigsPlus 联动）**：让 <ItemLink id="anvilcraft_pigsplus:pig_anvil" /> 以至少 **32** 的速度撞击 <ItemLink id="anvilcraft:transcendium_block" />，消耗两者后直接掉落 1 只超限猪咪。

</OptionalSection>

## 双模式切换

超限猪咪初始为**浮霜模式**。另一只手未持有效模板时，**潜行对空右键**即可在**浮霜模式**与**余烬模式**间切换；**潜行右键方块**放置到世界。

- **浮霜模式**：具备[浮霜猪咪](frost-pigmee.md)的全部佩戴防护、空手附魔增伤、区域结冰冻伤与降雪群系携带惩罚。
- **余烬模式**：具备[余烬猪咪](ember-pigmee.md)的喷火、火焰护甲保护/修甲、5 级光照、融雪化冰以及下界与炎热群系携带惩罚（猪灵不会主动拾取超限猪咪）。
- 摆放、拆除、投掷或经铁砧发射器发射后，均会完整保留当前模式、自定义名称、已复制模板与喂食次数。

## 蓄力投掷与铁砧发射器

- **蓄力投掷**：长按右键蓄力至少 **1 秒（20 刻）** 后松开即可投出，具备与超限铁砧同等的弹药伤害倍率（处于余烬模式时蓄力期间会同步喷火）。
- **铁砧发射器弹药**：可直接装入 <ItemLink id="anvilcraft:anvil_railgun" /> 作为弹药发射。
- **命中附加效果**：命中生物时，余烬模式点燃目标 **4 秒**；浮霜模式使目标直接达到完全结冰并施加 **3 秒缓慢 I**（免疫冰冻或佩戴浮霜/浮霜模式超限猪咪的目标不受影响）。
- 回收弹体时完整保留全部数据；创造模式下投掷或发射的弹体为幽灵弹，不会重复返还物品。

## 万能锻造模板

- **默认替代**：未复制模板时，可在锻造台中替代皇家钢、余烬金属、浮霜金属与下界合金升级模板；在余烬锻造台的多合一配方中默认视为 <ItemLink id="anvilcraft:two_to_one_smithing_template" />。
- **复制模板**：另一只手持任意有效锻造模板（升级模板、盔甲纹饰、铁砧工艺模板或其他模组锻造模板，不含铁砧猪咪本身），**潜行对空右键**即可绑定复制且不消耗原模板。
- **适配锻造台**：支持原版锻造台（含盔甲纹饰）、皇家锻造台、余烬锻造台（二合一/四合一/八合一）、浮霜锻造台（变体/置换）及超限锻造台（需实体放入模板槽，不可被吸收至模板库）。

### 消耗概率与附魔金胡萝卜

- **铁砧工艺配方**：用于铁砧工艺（含 PigsPlus 及本模组铁砧联动）的锻造配方时**永不消耗**。
- **其他配方**：用于原版或其他模组锻造配方时，初始有 **50%** 概率被消耗。
- 使用金胡萝卜与 <ItemLink id="anvilcraft:enchanted_gold_ingot" /> 无序合成 <ItemLink id="pigmeecraft:enchanted_golden_carrot" />（也可直接食用，属性同金胡萝卜），再与超限猪咪在工作台合成即可每次降低 **20%** 消耗概率，最多喂食 **3 次**（**50% → 30% → 10% → 0%**），且保留全部数据。

<RecipeFor id="pigmeecraft:enchanted_golden_carrot" />

## 超限合金材料替代

超限猪咪还可在工作台拆解为 9 个 <ItemLink id="anvilcraft:transcendium_ingot" />，或替代超限合金块用于合成超限装饰方块：

<Row>
  <Recipe id="pigmeecraft:anvilcraft/transcendium_ingots_from_pigmee" />
  <Recipe id="pigmeecraft:anvilcraft/transcendence_deco_block" />
  <Recipe id="pigmeecraft:anvilcraft/transcendence_deco_outline" />
</Row>

---
navigation:
  title: Frost Pigmee
  icon: pigmeecraft:frost_pigmee_fumo
  position: 20
  parent: pigmeecraft:integrations/anvilcraft/index.md
item_ids:
  - pigmeecraft:frost_pigmee_fumo
---

# Frost Pigmee

<BlockImage id="pigmeecraft:frost_pigmee_fumo" scale="3" />

The <ItemLink id="pigmeecraft:frost_pigmee_fumo" /> grants cold immunity, flame suppression, and enchantment-scaled unarmed combat power.

## Upgrading

Upgrade a [Royal Pigmee](royal-pigmee.md) in a Smithing Table with a <ItemLink id="anvilcraft:frost_metal_upgrade_smithing_template" /> and a <ItemLink id="anvilcraft:frost_metal_block" />.

<RecipeFor id="pigmeecraft:frost_pigmee_fumo" />

## Effects

- **Worn**:
  - Negates all freezing damage and clears freezing buildup.
  - Continuously extinguishes fire on the wearer.
  - Allows walking on powder snow without sinking.
- **Unarmed Attack Bonus**: Can be enchanted with any enchantment. While attacking **empty-handed** (outside a Riptide spin attack), every enchantment level across all Frost Pigmees (and Frost-mode Transcendent Pigmees) in your inventory adds **+1 melee damage**. Holding any item in your main hand disables the bonus.
- **Carried Penalty** *(checked anywhere in inventory or worn)*: In Overworld biomes with **snow precipitation**, deals **1 magic damage** and applies **Slowness I** every second.
- **Placed**: Right-click a block to place. Once per second within a **3-block sphere**, freezes water into ice and deals **1 freezing damage** to nearby freezable entities not wearing a Frost (or Frost-mode Transcendent) Pigmee.

<OptionalSection modId="curios">

- **Curios API**: Worn protections, carrying penalties, and the unarmed enchantment-level sum all include the **Curios functional head slot** (not cosmetic slots).

</OptionalSection>

Combine with an [Ember Pigmee](ember-pigmee.md) to forge the [Transcendent Pigmee](transcendent-pigmee.md).

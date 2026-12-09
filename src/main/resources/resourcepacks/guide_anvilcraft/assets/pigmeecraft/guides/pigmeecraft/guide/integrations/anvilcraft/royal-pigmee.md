---
navigation:
  title: Royal Pigmee
  icon: pigmeecraft:royal_pigmee_fumo
  position: 0
  parent: pigmeecraft:integrations/anvilcraft/index.md
item_ids:
  - pigmeecraft:royal_pigmee_fumo
---

# Royal Pigmee

<BlockImage id="pigmeecraft:royal_pigmee_fumo" scale="3" />

The <ItemLink id="pigmeecraft:royal_pigmee_fumo" /> is the starting tier of the AnvilCraft Pigmee line, combining villager trade perks, combat utility, and smithing template substitution.

## Crafting

Shapelessly combine a <ItemLink id="anvilcraft:royal_steel_upgrade_smithing_template" /> and a <ItemLink id="anvilcraft:royal_steel_block" />.

<RecipeFor id="pigmeecraft:royal_pigmee_fumo" />

## Effects

| Trigger | Behavior |
| --- | --- |
| Worn | Reduces the primary cost of every villager trade by `max(1, base / 5)` (roughly 20%, at least 1). |
| Worn | Adds **+4 damage** to Riptide trident spin attacks. |
| Worn | Prevents durability loss on the vanilla helmet slot. |
| Held or Worn | Attracts villagers within **10 blocks** that have line of sight and are not trading, sleeping, or panicking. |

- Wearing effects apply in the vanilla helmet slot.

<OptionalSection modId="curios">

- **Curios API**: Also active in the **Curios functional head slot** (allowing it to protect a real helmet in your vanilla helmet slot), but inactive in cosmetic slots. See [Wearing Pigmees](../curios/equipment.md).

</OptionalSection>

## Smithing Template Substitution

- Can replace either a <ItemLink id="anvilcraft:royal_steel_upgrade_smithing_template" /> or a <ItemLink id="minecraft:netherite_upgrade_smithing_template" /> in smithing tables.
- Consumed normally in a vanilla Smithing Table, and preserved in tables that do not consume templates (such as the Royal Smithing Table).

## Further Upgrades

Upgrade the Royal Pigmee in a Smithing Table into an [Ember Pigmee](ember-pigmee.md) or a [Frost Pigmee](frost-pigmee.md).

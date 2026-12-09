---
navigation:
  title: Transcendent Pigmee
  icon: pigmeecraft:transcendent_pigmee_fumo
  position: 30
  parent: pigmeecraft:integrations/anvilcraft/index.md
item_ids:
  - pigmeecraft:transcendent_pigmee_fumo
  - pigmeecraft:enchanted_golden_carrot
---

# Transcendent Pigmee

<BlockImage id="pigmeecraft:transcendent_pigmee_fumo" scale="3" />

The <ItemLink id="pigmeecraft:transcendent_pigmee_fumo" /> is the pinnacle of the AnvilCraft Pigmee line. It carries the **Eternal** component by default, switches freely between Frost and Ember modes, serves as throwable and railgun ammunition, and acts as a reusable smithing template.

## Obtaining

- **Ember Smithing Table (Two-to-One)**: Combine <ItemLink id="anvilcraft:two_to_one_smithing_template" /> + <ItemLink id="anvilcraft:multiphase_transcendium" /> with an [Ember Pigmee](ember-pigmee.md) and a [Frost Pigmee](frost-pigmee.md).

<OptionalSection modId="anvilcraft_pigsplus">

- **Anvil Collision (AnvilCraft: PigsPlus)**: Launch a <ItemLink id="anvilcraft_pigsplus:pig_anvil" /> into a <ItemLink id="anvilcraft:transcendium_block" /> at a speed of at least **32**. Both blocks are consumed to drop one Transcendent Pigmee.

</OptionalSection>

## Dual Modes

The Transcendent Pigmee starts in **Frost Mode**. **Sneak + right-click in the air** (when the other hand does not hold a valid smithing template) to toggle between **Frost Mode** and **Ember Mode**; **sneak + right-click a block** to place it.

- **Frost Mode**: Grants all [Frost Pigmee](frost-pigmee.md) worn protections, enchantment-scaled unarmed damage, area freezing, and snowy-biome carrying penalty.
- **Ember Mode**: Grants all [Ember Pigmee](ember-pigmee.md) fire breath, fire armor protection/repair, light level 5, snow/ice melting, and Nether/hot-biome carrying penalties (Piglins do not pick up Transcendent Pigmees).
- Mode, custom name, copied template, and feeding progress are preserved across placing, breaking, throwing, and railgun firing.

## Throwing & Anvil Railgun

- **Charged Throw**: Hold right-click for at least **1 second (20 ticks)** and release to hurl the Pigmee forward with Transcendence Anvil damage scaling (in Ember Mode, charging also breathes fire).
- **Railgun Ammo**: Accepted directly as ammunition by the <ItemLink id="anvilcraft:anvil_railgun" />.
- **On-Hit Effect**: Hitting a living entity ignites it for **4 seconds** in Ember Mode, or instantly freezes it and applies **Slowness I for 3 seconds** in Frost Mode (ignored by freeze-immune targets or Frost wearers).
- Recovering the projectile preserves all item data. In Creative mode, thrown or fired shots are ghost projectiles and do not duplicate the item.

## Universal Smithing Template

- **Default Substitution**: Without a copied template, it substitutes for Royal Steel, Ember Metal, Frost Metal, and Netherite upgrade templates in smithing tables, and defaults to the <ItemLink id="anvilcraft:two_to_one_smithing_template" /> in the Ember Smithing Table.
- **Copying a Template**: Hold any valid smithing template (upgrade, armor trim, AnvilCraft template, or modded smithing template—excluding Anvil Pigmees) in your other hand and **sneak + right-click in the air** to bind a copy without consuming the original.
- **Supported Tables**: Works in the vanilla Smithing Table (upgrades and armor trims), Royal Smithing Table, Ember Smithing Table (2/4/8-to-1), Frost Smithing Table (deformation and permutation), and Transcendence Smithing Table (placed physically in the template slot; it cannot be absorbed into the table's stored template library).

### Consumption Chance & Enchanted Golden Carrot

- **AnvilCraft Recipes**: Never consumed in AnvilCraft (including PigsPlus and Pigmee Craft's AnvilCraft integration) smithing recipes.
- **Other Recipes**: Starts with a **50%** chance to be consumed when crafting non-AnvilCraft smithing recipes.
- Craft an <ItemLink id="pigmeecraft:enchanted_golden_carrot" /> (also edible with Golden Carrot stats) from a Golden Carrot and an <ItemLink id="anvilcraft:enchanted_gold_ingot" />, then combine it with the Transcendent Pigmee in a crafting grid to reduce consumption chance by **20%** per feeding, up to **3 times** (**50% → 30% → 10% → 0%**), preserving all data.

<RecipeFor id="pigmeecraft:enchanted_golden_carrot" />

## Transcendium Material Recipes

The Transcendent Pigmee can also be crafted directly into 9 <ItemLink id="anvilcraft:transcendium_ingot" /> or substitute for a Transcendium Block when crafting Transcendence decorative blocks:

<Row>
  <Recipe id="pigmeecraft:anvilcraft/transcendium_ingots_from_pigmee" />
  <Recipe id="pigmeecraft:anvilcraft/transcendence_deco_block" />
  <Recipe id="pigmeecraft:anvilcraft/transcendence_deco_outline" />
</Row>

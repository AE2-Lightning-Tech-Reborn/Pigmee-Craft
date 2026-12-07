---
navigation:
  title: Rainbow Pigmee
  icon: pigmeecraft:rainbow_pigmee_fumo
  position: 10
  parent: pigmeecraft:pigmees/index.md
item_ids:
  - pigmeecraft:rainbow_pigmee_fumo
  - pigmeecraft:dye_base
---

# Rainbow Pigmee

<BlockImage id="pigmeecraft:rainbow_pigmee_fumo" scale="3" />

The <ItemLink id="pigmeecraft:rainbow_pigmee_fumo" /> is a reusable dyeing catalyst. It crafts all 16 dyes, cycles or batch-recolors dyeable items while preserving names, enchantments, and stored contents, and crafts [Pigmee Building Materials](../building/materials.md). It is never consumed during crafting.

## Obtaining

1. Rename a standard <ItemLink id="pigmeecraft:pigmee_fumo" /> to `jeb_` in an Anvil.
2. Surround the renamed Pigmee with eight rainbow dyes on a Crafting Table.

<RecipeFor id="pigmeecraft:rainbow_pigmee_fumo" />

## Single-Item Color Cycling

Combine **1 Rainbow Pigmee + 1 dyeable item** in any crafting grid (including the 2×2 inventory grid) to advance the item to the next color in sequence:

> White → Orange → Magenta → Light Blue → Yellow → Lime → Pink → Gray → Light Gray → Cyan → Purple → Blue → Brown → Green → Red → Black → White

- **Uncolored Items**: Glass, terracotta, undyed shulker boxes, and similar uncolored items transition to White on their first cycle.
- **Non-Stackable Items**: Leather armor, shields, and other non-stackable dyeables can be cycled one at a time. Custom-blended leather continues from the nearest Minecraft dye color.

## 4-Item Targeted Dyeing

1. Place the <ItemLink id="pigmeecraft:rainbow_pigmee_fumo" /> in the center of a Crafting Table.
2. Check the pattern for your target color in [16-Color Dye Patterns](dyes.md) and replace the four <ItemLink id="pigmeecraft:dye_base" /> slots with **four identical dyeable items**.
3. Slot positions must match the target pattern exactly (no automatic rotation or mirroring).

> All four items must be stackable and share identical data (custom name, enchantments, and container contents). For non-stackable items, use single-item cycling instead.

## Crafting Dyes

Craft <ItemLink id="pigmeecraft:dye_base" /> and arrange four of them around a Rainbow Pigmee to produce four matching dyes. See [16-Color Dye Patterns](dyes.md) for every layout.

<Row>
  <RecipesFor id="pigmeecraft:dye_base" />
  <Recipe id="pigmeecraft:rainbow_dye/pink" />
</Row>

## Supported Items

- All vanilla 16-color blocks and items, plus Pigmee colored panels and slabs.
- Any modded item family with a complete 16-color set identifiable by item ID.
- **Uncolored Detection**: Uncolored base items are discovered automatically from active dyeing recipes (`n` items + dye → `n` colored items with matching counts). Ambiguous inputs with multiple distinct targets are skipped. Detection refreshes on datapack reload.

<OptionalSection modId="ae2">

- **Applied Energistics 2**: Supports AE2 colored cables; Fluix (clear) cables start by switching to White.

</OptionalSection>

<OptionalSection modId="ae2,ae2lt">

- **AE2 Lightning Tech**: Also supports cycling and batch-recoloring overloaded cables.

</OptionalSection>

---
navigation:
  title: Rainbow Recoloring
  icon: pigmeecraft:rainbow_pigmee_fumo
  position: 10
  parent: pigmeecraft:pigmees/index.md
item_ids:
  - pigmeecraft:rainbow_pigmee_fumo
  - pigmeecraft:dye_base
---

# Rainbow Recoloring

Rainbow Pigmee makes dyes and recolors existing items. The Pigmee stays in the grid, and names, enchantments and stored contents are preserved.

## Obtain a Rainbow Pigmee

<OptionalSection modId="ae2lt">

Name a regular Pigmee `jeb_`, then strike either the placed doll or its dropped item with lightning to transform it.

</OptionalSection>

<OptionalSection modId="!ae2lt">

This game has no survival acquisition route for Rainbow Pigmee; obtain it from the creative inventory. Recoloring still works. AE2 Lightning Tech adds its lightning transformation route.

</OptionalSection>

## Cycle one item

Put **one Rainbow Pigmee + one recolorable item** in any crafting grid, including the inventory grid. Each craft advances one item to the next color:

White → orange → magenta → light blue → yellow → lime → pink → gray → light gray → cyan → purple → blue → brown → green → red → black → white.

An uncolored item starts at white, including glass, terracotta and uncolored shulker boxes. Leather equipment, shields and unstackable recolorable items can be recolored individually; mixed leather colors advance from the closest Minecraft color.

## Choose a color for four items

Place Rainbow Pigmee at the center of a crafting table. Find the desired dye recipe below and replace its **four Dye Bases with four identical items**, keeping their exact positions. The arrangement is not rotated or mirrored automatically.

The four items must be stackable and have matching data, including names, enchantments and stored contents. Recolor unstackable items one at a time.

## Make dyes

<RecipeFor id="pigmeecraft:dye_base" />

<Recipe id="pigmeecraft:rainbow_dye/pink" />

Four Dye Bases in the matching arrangement make four dyes. See [all sixteen dye layouts](dyes.md) for the other arrangements.

## Supported items

Vanilla colored blocks, Pigmee panels and slabs, and modded items with a complete set of sixteen recognizable color IDs are supported.

<OptionalSection modId="ae2">

AE2 colored cables are supported. Transparent cables start at white.

</OptionalSection>

<OptionalSection modId="ae2lt">

AE2 Lightning Tech overload cables are supported too.

</OptionalSection>

Uncolored variants are recognized from loaded dye recipes: n copies of one item + dye → n copies of its colored variant, with equal input and output counts. Ambiguous results are not selected automatically. Data pack reloads refresh this recognition.

Surround Rainbow Pigmee with eight cobblestone to make eight [Pigmee Building Blocks](../building/materials.md).

---
navigation:
  title: Your First Pigmee
  icon: pigmeecraft:pigmee_core
  position: 0
  parent: pigmeecraft:index.md
item_ids:
  - pigmeecraft:pigmee_core
  - pigmeecraft:pigmee_fumo
  - pigmeecraft:honey_glazed_carrot
---

# Your First Pigmee

The <ItemLink id="pigmeecraft:pigmee_fumo" /> is the foundation of the mod. It can be placed as a plushie, worn on your head, and upgraded into specialized variants or integration machines. Under default settings, each player also receives one standard Pigmee upon joining a world for the first time.

## Obtaining a Pigmee Core

1. Place a **Block of Iron** and lead an **adult pig** onto it.
2. Drop an **Anvil** from above so that the falling anvil strikes the pig.
3. Upon impact, the pig vanishes and drops a single <ItemLink id="pigmeecraft:pigmee_core" />.

> **Tip**: Craft a <ItemLink id="pigmeecraft:honey_glazed_carrot" /> by surrounding 1 Carrot with 8 Honey Bottles (empty bottles are returned). Eating it—even when full—cures Poison and grants 3 minutes of **Pig Friendship**: pigs follow you even while empty-handed or holding building blocks, and saddled pigs can be ridden like a horse with WASD, look steering, and jump without a Carrot on a Stick.

<Recipe id="pigmeecraft:honey_glazed_carrot" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:iron_block" x="0" y="0" z="0" />
  <Entity id="minecraft:pig" x="0.5" y="1" z="0.5" rotationY="180" />
  <Block id="minecraft:anvil" x="0" y="3" z="0" />
  <BlockAnnotation x="0" y="0" z="0" color="#f2afcb">
    The adult pig must stand on an Iron Block
  </BlockAnnotation>
  <BlockAnnotation x="0" y="3" z="0" color="#f2afcb">
    Drop an Anvil from above onto the pig
  </BlockAnnotation>
  <IsometricCamera yaw="215" pitch="25" />
</GameScene>

> **Notes**: Placing an anvil next to a pig does not trigger conversion, and baby pigs cannot be converted. A successful conversion drops only the core and no porkchops.

## Crafting a Pigmee

Surround one <ItemLink id="pigmeecraft:pigmee_core" /> with eight Pink Wool to craft a standard Pigmee.

<Recipe id="pigmeecraft:pigmee_fumo" />

- **Reusable Catalyst**: The <ItemLink id="pigmeecraft:pigmee_core" /> is not consumed and remains in the crafting grid after crafting.

## Placing & Wearing

- **Placement**: Right-click a surface to place the Pigmee as a waterloggable plushie. Right-click a placed Pigmee with an empty hand to toggle spinning.
- **Wearing**: Equip it in the vanilla helmet slot. Head spinning is off by default and can be toggled via the unbound **Toggle Head Pigmee Spin** keybind (or client config). A standard Pigmee does not grant flight; see [Flying Pigmee](pigmees/flight.md) to unlock flight.

<OptionalSection modId="curios">

- **Curios API**: Pigmees can also be equipped in the Curios head slot. Passive abilities require the **functional** slot; cosmetic slots only render the plushie. See [Wearing Pigmees](integrations/curios/equipment.md).

</OptionalSection>

<OptionalSection modId="ae2,ae2lt">

- **AE2 Lightning Tech**: While wearing a Pigmee, natural lightning appears pink while artificial lightning retains its normal color. See [Lightning Perception](integrations/lightning-tech/lightning-and-research.md).

</OptionalSection>

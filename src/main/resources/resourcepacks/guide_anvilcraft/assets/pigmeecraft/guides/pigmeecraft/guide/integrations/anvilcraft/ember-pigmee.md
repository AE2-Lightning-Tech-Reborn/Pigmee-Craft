---
navigation:
  title: Ember Pigmee
  icon: pigmeecraft:ember_pigmee_fumo
  position: 10
  parent: pigmeecraft:integrations/anvilcraft/index.md
item_ids:
  - pigmeecraft:ember_pigmee_fumo
---

# Ember Pigmee

<BlockImage id="pigmeecraft:ember_pigmee_fumo" scale="3" />

The <ItemLink id="pigmeecraft:ember_pigmee_fumo" /> channels fire and heat for flame breath, armor repair, and melting ice, at the cost of harsh penalties in hot environments.

## Upgrading

Upgrade a [Royal Pigmee](royal-pigmee.md) in a Smithing Table with an <ItemLink id="anvilcraft:ember_metal_upgrade_smithing_template" /> and an <ItemLink id="anvilcraft:ember_metal_block" />.

<RecipeFor id="pigmeecraft:ember_pigmee_fumo" />

## Active Use & Placement

- **Fire Breath**: Hold right-click to project a stream of flame particles up to **6 blocks** (blocked by solid blocks and water), igniting entities in its path for **4 seconds**.
- **Placement**: **Sneak + right-click** a block to place. Emits **light level 5** and, once per second within a **3-block sphere**, clears snow, snow blocks, and powder snow while melting ice, packed ice, blue ice, and frosted ice into water (or air in ultrawarm dimensions).

## Wearing, Carrying & Piglins

- **Worn (Armor Protection & Repair)**: Taking fire or lava damage causes zero durability loss on worn armor. When taking actual fire or lava damage, each damaged armor piece recovers **1 durability** (1-second cooldown).
- **Carried Penalties** *(checked anywhere in inventory or worn)*:
  - **The Nether**: Continuously sets you on fire and **doubles** incoming fire damage.
  - **Hot, Dry, or Jungle Overworld Biomes**: Continuously applies **Weakness I**.
- **Piglin Interaction**: Dropped Ember Pigmees attract Piglins that are not already wearing one; they pick it up and equip it on their head (dropping any previous helmet, and guaranteeing the Pigmee drops on death). Piglins wearing one in the Nether also burn and take double fire damage.

<OptionalSection modId="curios">

- **Curios API**: Worn effects work in the **Curios functional head slot** (not cosmetic slots); carrying penalties also check the functional head slot.

</OptionalSection>

Combine with a [Frost Pigmee](frost-pigmee.md) to forge the [Transcendent Pigmee](transcendent-pigmee.md).

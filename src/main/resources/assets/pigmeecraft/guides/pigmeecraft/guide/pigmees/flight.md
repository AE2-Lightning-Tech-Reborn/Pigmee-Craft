---
navigation:
  title: Flying Pigmee
  icon: pigmeecraft:flying_pigmee_fumo
  position: 0
  parent: pigmeecraft:pigmees/index.md
item_ids:
  - pigmeecraft:wooden_pigmee_wings
  - pigmeecraft:winged_pigmee_fumo
  - pigmeecraft:flying_pigmee_fumo
---

# Flying Pigmee

<BlockImage id="pigmeecraft:flying_pigmee_fumo" scale="3" />

Wearing a <ItemLink id="pigmeecraft:flying_pigmee_fumo" /> grants controlled, reduced-speed creative flight—ideal for building, cabling, and steady hovering.

## Step 1: Craft & Attach Wooden Wings

First, craft <ItemLink id="pigmeecraft:wooden_pigmee_wings" />:

<Recipe id="pigmeecraft:wooden_pigmee_wings" />

1. Place a standard <ItemLink id="pigmeecraft:pigmee_fumo" /> in the world.
2. Right-click it while holding <ItemLink id="pigmeecraft:wooden_pigmee_wings" /> to convert it into a <ItemLink id="pigmeecraft:winged_pigmee_fumo" />.

> The wings are inactive at this stage and do not grant flight when worn.

## Step 2: Complete the Fall Trial

1. Break and pick up the <ItemLink id="pigmeecraft:winged_pigmee_fumo" />, then travel to the **build height limit** of your current dimension (`maxBuildHeight - 1` or higher; e.g. `Y ≥ 319` in the Overworld).
2. Toss it as a **single dropped item** so that it falls continuously all the way to the bottom of the world (`minBuildHeight + 1.25` or lower; in the Overworld, landing on the top of the lowest bedrock layer is sufficient—no bedrock breaking required).
3. Once it reaches the bottom, it activates into a <ItemLink id="pigmeecraft:flying_pigmee_fumo" /> and automatically returns to the player who tossed it.

### Trial Rules

- **Continuous Fall Required**: Landing early, being picked up, changing dimensions, or being teleported/repositioned cancels the trial. Fall distance cannot be banked across attempts.
- **Safe Return**: If your inventory is full, the activated Pigmee spawns beside you. If you are offline when it finishes, it hovers safely as an invulnerable item until you return and its chunk is loaded.

## Flight Specifications

Equip the <ItemLink id="pigmeecraft:flying_pigmee_fumo" /> in the **vanilla helmet slot** and double-tap Jump to fly. Holding it or keeping it in your inventory has no effect.

| Property | Value / Behavior |
| --- | --- |
| Horizontal Speed | **1/4** of normal creative flight |
| Ascent & Descent Speed | **1/4** of normal creative flight |
| Unequipping | Removes only the Pigmee's flight; flight from other sources remains intact |

<OptionalSection modId="curios">

- **Curios API**: Equipping it in a **functional head Curios slot** also enables flight. Cosmetic slots only display the plushie.

</OptionalSection>

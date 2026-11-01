---
navigation:
  title: Pigmee Tank
  icon: pigmeecraft:pigmee_tank
  position: 20
  parent: pigmeecraft:building/index.md
item_ids:
  - pigmeecraft:pigmee_tank
---

# Pigmee Tank

<BlockImage id="pigmeecraft:pigmee_tank" scale="3" />

Holds one fluid, with **8192 B = 8192000 mB** of capacity measured against remaining principal. Fees, return rates, time and breaking settlement follow the [Pigmee Bank](bank.md): **deposits immediately incur a 50% holding fee**.

## Crafting

Craft an empty Pigmee Bank with a cauldron. Banks with a remaining balance cannot be used.

<ItemGrid>
  <ItemIcon id="pigmeecraft:pigmee_bank" />
  <ItemIcon id="minecraft:cauldron" />
  <ItemIcon id="pigmeecraft:pigmee_tank" />
</ItemGrid>

<OptionalSection modId="ae2">

An empty AE2 Sky Stone Tank can replace the cauldron.

</OptionalSection>

## Moving fluids

Use buckets on the block, the screen's container button, Shift-clicked inventory containers, or fluid pipes on any face.

Taking a bucket requires at least **1000 mB available**. A newly deposited bucket leaves only about half a bucket available, so it cannot immediately fill a bucket. Pipes can extract smaller balances.

Fluid is withdrawn in whole mB, while fractional principal remains. Add the same fluid or clear the remainder manually to change type. A full principal balance does not mean a full tank is immediately available to withdraw.

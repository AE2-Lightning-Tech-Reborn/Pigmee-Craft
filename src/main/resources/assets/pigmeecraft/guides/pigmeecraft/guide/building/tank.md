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

The <ItemLink id="pigmeecraft:pigmee_tank" /> is the fluid counterpart to the Pigmee Bank, holding a single fluid type up to **8,192 B (8,192,000 mB)** of principal capacity.

## Crafting

Shapelessly combine an **empty** <ItemLink id="pigmeecraft:pigmee_bank" /> with a **Cauldron**. A bank containing any remaining balance cannot be used.

<ItemGrid>
  <ItemIcon id="pigmeecraft:pigmee_bank" />
  <ItemIcon id="minecraft:cauldron" />
  <ItemIcon id="pigmeecraft:pigmee_tank" />
</ItemGrid>

<OptionalSection modId="ae2">

- **Applied Energistics 2**: An empty AE2 Sky Stone Tank can be used in place of the Cauldron.

</OptionalSection>

## Custody & Return Rules

The Pigmee Tank shares the exact fee, accrual, and breaking rules of the [Pigmee Bank](bank.md):

- **Custody Fee**: **50%** is charged immediately on deposit; default accrual reaches 80% after 10 in-game days and approaches 95%.
- **Capacity Accounting**: The 8,192 B limit counts **remaining principal**, so a full principal deposit does not mean a full 8,192 B is immediately withdrawable.
- **Breaking**: Settles at the withdrawable fluid amount and preserves it inside the dropped tank with no further fee or interest once replaced.

## Fluid Interaction

- **Transfer Methods**: Supports right-clicking with buckets, clicking container buttons in the UI, Shift-clicking fluid containers from your inventory, and connecting fluid pipes to any side.
- **Buckets vs. Pipes**: Filling a bucket requires at least **1,000 mB** withdrawable. Immediately after depositing one bucket, only ~500 mB is available; sub-bucket amounts can be extracted via fluid pipes in whole mB increments.
- **Discarding Dust**: Fractional remainders below 1 mB are retained and can either be topped up with the same fluid or manually cleared to switch fluids.

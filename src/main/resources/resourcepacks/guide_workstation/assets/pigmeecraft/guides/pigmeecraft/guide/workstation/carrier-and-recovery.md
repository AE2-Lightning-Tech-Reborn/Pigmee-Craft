---
navigation:
  title: Carrier, Parking & Recovery
  icon: pigmeecraft:pigmee_carrier
  position: 30
  parent: pigmeecraft:workstation/index.md
item_ids:
  - pigmeecraft:pigmee_carrier
---

# Carrier, Parking & Recovery

<ItemImage id="pigmeecraft:pigmee_carrier" scale="3" />

Use a <ItemLink id="pigmeecraft:pigmee_carrier" /> to pack up your active Pigmee and redeploy it in another location or dimension. While carrying a Pigmee, the pouch sprite shows a Pigmee peeking out the top.

<RecipeFor id="pigmeecraft:pigmee_carrier" />

## Packing & Cross-Dimension Deployment

1. **Pack**: Right-click your nearby active Pigmee with an empty <ItemLink id="pigmeecraft:pigmee_carrier" />. Control ends cleanly and the Pigmee's UUID, inventory, ender chest, armor, Curios, and health are saved in world storage.
2. **Redeploy**: Travel to any loaded dimension (Overworld, Nether, End, etc.) and right-click a block face with open space to deploy the Pigmee.
3. **Keep Your Binding**: After deployment, the carrier empties and your existing <ItemLink id="pigmeecraft:pigmee_remote_control" /> continues to control the same Pigmee without rebinding. Each carrier token is single-use to prevent duplication.

## Idle Parking & Quotas

- **Auto-Parking**: Uncontrolled active Pigmees automatically save and park after `workstation.idleGraceTicks` (default `1200` ticks / 60 seconds), releasing chunk loading. Right-click the bound remote anytime to wake them back up.
- **Limits**: By default, each player can own up to **8** living workstation Pigmees and a server can run up to **64** concurrently (configurable in `config/pigmeecraft-common.toml`). Confirmed deaths do not count against your quota.

## Death Notice & Item Recovery

- **Death Coordinates**: Confirmed Pigmee deaths record dimension, coordinates, and cause. By default, a click-to-copy coordinate message is broadcast (`workstation.broadcastDeaths`); even when global broadcast is disabled, an active manual controller still receives a private death notice and exits cleanly.
- **Claiming Retained Items**: **Right-click** the bound remote to inspect the death location; **sneak-right-click** to claim retained archive items (such as `keepInventory` gear, ender chest contents, and retained Curios) into your main inventory in batches.
- **Corpse Compatibility**: With the Corpse mod installed (even with owner-only access enabled), the Pigmee's owner can open their dead Pigmee's corpse directly.

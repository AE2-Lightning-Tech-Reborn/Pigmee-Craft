---
navigation:
  title: Activation & Control
  icon: pigmeecraft:pigmee_remote_control
  position: 10
  parent: pigmeecraft:workstation/index.md
item_ids:
  - pigmeecraft:pigmee_remote_control
---

# Activation & Control

<ItemImage id="pigmeecraft:pigmee_remote_control" scale="3" />

Use a <ItemLink id="pigmeecraft:pigmee_remote_control" /> to bind and operate your activated Pigmee workstations. Once bound, its screen and antenna signal light up, and the tooltip shows the bound Pigmee's short ID.

<RecipeFor id="pigmeecraft:pigmee_remote_control" />

## Activating & Binding

1. **Place a Plushie**: Place a <ItemLink id="pigmeecraft:pigmee_fumo" />, <ItemLink id="pigmeecraft:hyperdimensional_pigmee_fumo" />, or <ItemLink id="pigmeecraft:creative_pigmee_fumo" /> with two clear blocks above it.
2. **Activate It**: Right-click the placed plushie with a <ItemLink id="pigmeecraft:pigmee_core" /> (consumes 1 core in survival; free in creative; refunded if blocked by claim protection). The plushie becomes a live Pigmee body with its own saved identity.
3. **Bind the Remote**: Stand near your active Pigmee and **sneak-right-click** it with the <ItemLink id="pigmeecraft:pigmee_remote_control" />, or **right-click an unbound remote** to open the **Workstation Overview** panel and bind from the list.
4. **Take Over**: **Right-click** the bound remote to enter first-person control. If the Pigmee is currently parked, right-clicking wakes it up automatically.
5. **Park / Wake Manually**: **Sneak-right-click in the air** with the bound remote to save and park an active Pigmee (releasing its chunk loading), or wake a parked one in place.

## Workstation Overview Panel

- **How to Open**: **Right-click an unbound remote**, or assign any key to <KeyBind id="key.pigmeecraft.open_workstation_overview" /> (unbound by default) in Controls to open the overview anytime.
- **What You Can Do**: View all of your owned Pigmees—variant, status (Active, Parked, In Carrier, Dead, AI Controlled), dimension, coordinates, and health—plus one-click **Take Over**, **Park / Wake**, **Bind / Unbind**, **Stop AI**, **Copy Coords**, and **Claim Items** for archived death recovery. To claim items, hold a remote bound to the deceased Pigmee.

> **Range**: With `workstation.remoteView` enabled (default when the module is on), same-dimension control reaches **1,024 blocks** and supports **cross-dimension takeover** (up to 25 chunks around the Pigmee). With `remoteView = false`, same-dimension range is 32 blocks.

## Controls Reference

Press **H** while controlling a Pigmee to toggle the compact help card in the top-left corner:

| Input | Action |
| --- | --- |
| **W / A / S / D** | Move |
| **Space / Left Shift / Left Ctrl** | Jump / Sneak / Sprint |
| **Arrow Keys / Middle-Drag** | Look around |
| **1–9** | Select Pigmee hotbar slot |
| **F** | Swap Pigmee main hand and offhand |
| **Q / Shift + Q** | Drop 1 item / full stack from main hand |
| **Hold Left-Click** | Mine targeted block or attack entity |
| **Right-Click / E / R** | Use main hand / offhand (bow, food, place block, open container) |
| **I** | Open Pigmee inventory |
| **O** | Open Pigmee Curios menu (press O again inside to toggle cosmetic slots) |
| **C** | Open Creative Catalog (Creative Pigmee only) |
| **G** | Toggle Phase Flight or permitted native flight (Space up, Shift down) |
| **H** | Expand or collapse the controls card |
| **Esc** or <KeyBind id="key.pigmeecraft.exit_workstation_control" /> | Esc closes open menus first, then exits control; the dedicated key exits immediately |

## Proxy Menus & Safety

- **Native Containers**: Right-clicking chests, crafting tables, smithing tables, or modded machines opens the menu using the Pigmee's own inventory. Supports slot search, scroll paging, Shift-transfer, number-key swaps, and Q drops; closing returns any cursor item to the Pigmee.
- **Operator Awareness**: Your own body remains active in its original spot and still experiences gravity and damage. If you take damage, catch fire, or drop to ≤ 6 health, a red danger banner appears beneath the top status pill.
- **Automatic Release**: Operator death, dimension travel, disconnect, focus loss, losing the bound remote, leaving range, or Pigmee death/parking cleanly ends control and settles cursor items.

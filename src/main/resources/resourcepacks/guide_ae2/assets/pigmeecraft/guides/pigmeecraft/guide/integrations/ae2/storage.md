---
navigation:
  title: Pigmee Storage
  icon: pigmeecraft:pigmee_storage_cell
  position: 0
  parent: pigmeecraft:integrations/ae2/index.md
item_ids:
  - pigmeecraft:pigmee_item_cell_housing
  - pigmeecraft:pigmee_storage_component
  - pigmeecraft:pigmee_storage_cell
  - pigmeecraft:advanced_pigmee_storage_cell
---

# Pigmee Storage

Pigmee Storage Cells hold items in AE2. Put one in an ME Drive or ME Chest.

| Property | Value |
| --- | --- |
| Total capacity | 256 bytes |
| Type limit | 16 item types |
| Overhead per type | 8 bytes |

The byte capacity includes type overhead; it is not a fixed limit of 256 items. More item types leave less room for quantities.

## Crafting

<RecipeFor id="pigmeecraft:pigmee_item_cell_housing" />

<RecipeFor id="pigmeecraft:pigmee_storage_component" />

<RecipeFor id="pigmeecraft:pigmee_storage_cell" />

## Advanced Pigmee Storage Cell

The advanced cell provides **256 KiB (262,144 bytes) and 256 item types**, with 512 bytes of overhead per type. Carrots use normal storage capacity and item types.

In a running ME Drive or ME Chest, every 20 active ticks it eats **1% of the carrots inside that individual cell, rounded up, with a minimum of one**. For example, 101 carrots cost 2; 100 cost 1. There is no stack-sized food cap. Other cells on the same network cannot feed it.

**Eating the last carrot, or reaching a meal with no carrots, permanently destroys the cell and all its contents. Nothing drops.** Golden carrots are not food for this cell. Load carrots with an ME IO Port first, or prepare automatic feeding before inserting the cell.

Power loss, removal and chunk unloading pause feeding without offline catch-up. Partial seconds stay with the cell. An ME Chest running on its internal battery also feeds its cell. Empty cells can be disassembled into their crafting ingredients using AE2's usual cell disassembly.

<RecipeFor id="pigmeecraft:advanced_pigmee_storage_cell" />

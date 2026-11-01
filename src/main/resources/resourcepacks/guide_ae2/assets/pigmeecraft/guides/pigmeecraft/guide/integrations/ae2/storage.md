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

In a running ME Drive or ME Chest, every 20 active ticks it eats **exactly one carrot from that individual cell**. Keep its total food between **1 and 64 carrots**. Named carrot variants count toward the same total. Other cells on the same network cannot feed it.

**Zero carrots causes starvation; more than 64 causes death from overfeeding. Both permanently destroy the cell and all its contents, without drops.** Food is checked every active tick before eating, so 65 carrots cannot become a safe 64 by paying a meal. Eating the last carrot also kills it immediately. Golden carrots are not food for this cell. **Newly crafted cells start with 8 carrots, giving about 8 seconds of active operation to arrange feeding.** These starter carrots count toward the 64-carrot limit. For an empty cell, use an ME IO Port to load 1–64 carrots before inserting it into a running drive/chest. Keep automatic feeding below the limit.

Power loss, removal and chunk unloading pause feeding without offline catch-up. Partial seconds stay with the cell. An ME Chest running on its internal battery also feeds its cell. Empty cells can be disassembled into their crafting ingredients using AE2's usual cell disassembly.

<RecipeFor id="pigmeecraft:advanced_pigmee_storage_cell" />

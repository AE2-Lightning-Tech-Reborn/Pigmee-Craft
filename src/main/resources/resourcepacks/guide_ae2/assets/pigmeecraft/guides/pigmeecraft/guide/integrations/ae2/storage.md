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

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

Pigmee Storage provides two tiers of AE2 item storage cells compatible with ME Drives and ME Chests. Both support standard AE2 disassembly when empty.

## Specifications

| Cell | Capacity | Type Limit | Bytes per Type | Maintenance |
| --- | --- | --- | --- | --- |
| <ItemLink id="pigmeecraft:pigmee_storage_cell" /> | **256 B** | **16 types** | 8 B | None |
| <ItemLink id="pigmeecraft:advanced_pigmee_storage_cell" /> | **256 KiB** (262,144 B) | **256 types** | 512 B | Requires 1–64 Carrots inside the cell |

> Byte capacity includes per-type overhead, so storing more distinct item types reduces the remaining space for item counts.

## Basic Cell Crafting

<Row>
  <RecipeFor id="pigmeecraft:pigmee_item_cell_housing" />
  <RecipeFor id="pigmeecraft:pigmee_storage_component" />
</Row>

<RecipeFor id="pigmeecraft:pigmee_storage_cell" />

## Advanced Pigmee Storage Cell

<RecipeFor id="pigmeecraft:advanced_pigmee_storage_cell" />

The <ItemLink id="pigmeecraft:advanced_pigmee_storage_cell" /> offers massive capacity and 256 types at low cost, provided you maintain a strict supply of **regular Carrots** inside it:

- **Consumption**: While inside a powered ME Drive or ME Chest, it consumes **1 Carrot per second (20 active ticks)** from **its own storage**. Carrots occupy normal byte and type space.
- **Safe Range (1–64 Carrots)**: Counts only regular Carrots inside this specific cell (renamed Carrots combine; other cells on the network do not feed it; Golden Carrots do not count).
- **Permanent Loss**: **0 Carrots causes starvation; more than 64 causes overfeeding.** Either condition **permanently destroys the cell and all stored items** with no drops.
  > Ration checks run before consumption on every active tick: inserting more than 64 Carrots destroys the cell immediately, and eating the last Carrot also causes immediate starvation.
- **Initial Buffer & Loading**: Newly crafted cells start with **8 Carrots** (~8 seconds of buffer, counted toward the 64 limit). If empty, preload 1–64 Carrots using an **ME IO Port** before placing the cell into an active Drive or Chest, and ensure any automated feeder cannot exceed 64.
- **Pausing**: Consumption pauses when unpowered, removed, or unloaded, with no offline catch-up; partial-second progress is saved on the cell. An ME Chest running on its internal battery still consumes rations.

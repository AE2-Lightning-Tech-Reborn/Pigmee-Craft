---
navigation:
  title: Pigmee Crystal Catalyzer
  icon: pigmeecraft:pigmee_crystal_catalyzer
  position: 10
  parent: pigmeecraft:integrations/lightning-tech/index.md
item_ids:
  - pigmeecraft:pigmee_crystal_catalyzer
---

# Pigmee Crystal Catalyzer

<BlockImage id="pigmeecraft:pigmee_crystal_catalyzer" scale="3" />

The <ItemLink id="pigmeecraft:pigmee_crystal_catalyzer" /> is a power-free variant of the AE2 Lightning Tech Crystal Catalyzer. It requires no FE, lightning, ME network, or Lightning Collapse Matrix—only a steady supply of water.

<RecipeFor id="pigmeecraft:pigmee_crystal_catalyzer" />

## Operating Specifications

| Property | Value / Behavior |
| --- | --- |
| Catalyst Requirement | **64** supported crystal blocks or budding blocks in the catalyst slot (not consumed) |
| Fluid Cost | **1,000 mB of Water** per cycle |
| Cycle Time | **5 seconds** |
| Base Yield | **1 crystal** per cycle for standard crystal blocks; **16 crystals** for budding blocks |
| Slot Capacity | Up to 64 items each for the catalyst slot and output slot |

## Restrictions & Automation

- **Recipe Scope**: Shares water-based recipes with the standard AE2 Lightning Tech Crystal Catalyzer (energy and parallelism values shown in recipe viewers apply only to the standard machine).
- **Unsupported Features**: Special-fluid recipes, pulverizing mode, parallel upgrades, and Lightning Collapse Matrix bonuses are not supported.
- **Auto-Output**: Supports automatic output ejection and pauses automatically when output space is full.

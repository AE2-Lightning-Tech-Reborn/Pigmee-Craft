---
navigation:
  title: Pigmee Synthesis Station
  icon: pigmeecraft:pigmee_synthesis_station
  position: 20
  parent: pigmeecraft:integrations/ae2/index.md
item_ids:
  - pigmeecraft:pigmee_synthesis_station
---

# Pigmee Synthesis Station

<BlockImage id="pigmeecraft:pigmee_synthesis_station" scale="3" />

The <ItemLink id="pigmeecraft:pigmee_synthesis_station" /> uses AE2's terminal interface to aggregate adjacent inventories alongside a 3×3 crafting grid, working without an ME network.

<RecipeFor id="pigmeecraft:pigmee_synthesis_station" />

## Usage

Place chests, barrels, or other standard item storage blocks directly against any of the station's six faces. Right-clicking the station lets you search, insert, extract, and craft directly from all adjacent inventories in one screen.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:chest" x="-1" y="0" z="0" />
  <Block id="pigmeecraft:pigmee_synthesis_station" x="0" y="0" z="0" />
  <Block id="minecraft:barrel" x="1" y="0" z="0" />
  <BlockAnnotation x="0" y="0" z="0" color="#f2afcb">
    Aggregates non-ME inventories directly adjacent on all six sides
  </BlockAnnotation>
  <IsometricCamera yaw="210" pitch="25" />
</GameScene>

### Notes

- **Adjacent Storage Only**: Only directly adjacent non-ME containers are exposed; placing an ME Interface next to it does not turn the station into a full ME network terminal.
- **Live Updates**: Removing an adjacent container immediately removes its contents from the interface.

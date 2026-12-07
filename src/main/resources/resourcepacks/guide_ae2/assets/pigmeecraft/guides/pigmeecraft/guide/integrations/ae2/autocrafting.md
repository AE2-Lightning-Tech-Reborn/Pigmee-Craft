---
navigation:
  title: Pigmee Autocrafting
  icon: pigmeecraft:pigmee_mentalmath_unit
  position: 10
  parent: pigmeecraft:integrations/ae2/index.md
item_ids:
  - pigmeecraft:pigmee_mentalmath_unit
  - pigmeecraft:pigmee_pattern_provider
  - pigmeecraft:pigmee_molecular_assembler
---

# Pigmee Autocrafting

The Pigmee Autocrafting suite provides a lightweight set of AE2 autocrafting blocks suited for early-game, small-scale crafting jobs.

<GameScene zoom="4" interactive={true}>
  <Block id="pigmeecraft:pigmee_mentalmath_unit" x="0" y="0" z="0" />
  <Block id="pigmeecraft:pigmee_pattern_provider" x="1" y="0" z="0" />
  <Block id="pigmeecraft:pigmee_molecular_assembler" x="2" y="0" z="0" />
  <BlockAnnotation x="0" y="0" z="0" color="#f2afcb">
    Pigmee Mentalmath Unit: 256 B crafting storage and 1 execution thread
  </BlockAnnotation>
  <BlockAnnotation x="1" y="0" z="0" color="#f2afcb">
    Pigmee Pattern Provider: holds encoded patterns and pushes ingredients
  </BlockAnnotation>
  <BlockAnnotation x="2" y="0" z="0" color="#f2afcb">
    Pigmee Molecular Assembler: performs crafting from pushed ingredients
  </BlockAnnotation>
  <IsometricCamera yaw="215" pitch="25" />
</GameScene>

## Pigmee Mentalmath Unit

Connected to a powered ME network, the <ItemLink id="pigmeecraft:pigmee_mentalmath_unit" /> provides **256 B of crafting storage** and **1 execution thread** for small autocrafting tasks.

<OptionalSection modId="!ae2lt">

- In this environment, it operates using standard AE2 Crafting CPU mechanics.

</OptionalSection>

<OptionalSection modId="ae2lt">

- With AE2 Lightning Tech installed, it runs on the Lightning Tech time-wheel backend while keeping the same base capacity and parallelism.

</OptionalSection>

<RecipeFor id="pigmeecraft:pigmee_mentalmath_unit" />

## Pattern Provider & Molecular Assembler

Load encoded crafting patterns into a <ItemLink id="pigmeecraft:pigmee_pattern_provider" /> placed adjacent to a <ItemLink id="pigmeecraft:pigmee_molecular_assembler" /> and connect them to your ME network. Ordering from a terminal schedules the job via a CPU, pushing ingredients into the assembler to complete the craft.

- **Scope**: The Pigmee Molecular Assembler runs at a fixed speed and has no upgrade card slots. Larger or high-throughput jobs should graduate to a full AE2 crafting setup.

<Row>
  <RecipeFor id="pigmeecraft:pigmee_pattern_provider" />
  <RecipeFor id="pigmeecraft:pigmee_molecular_assembler" />
</Row>

For manual crafting that reads adjacent chests without an ME network, see [Pigmee Synthesis Station](synthesis-station.md).

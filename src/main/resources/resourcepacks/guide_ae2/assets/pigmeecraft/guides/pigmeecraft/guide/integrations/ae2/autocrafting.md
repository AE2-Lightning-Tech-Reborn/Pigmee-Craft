---
navigation:
  title: Autocrafting
  icon: pigmeecraft:pigmee_mentalmath_unit
  position: 10
  parent: pigmeecraft:integrations/ae2/index.md
item_ids:
  - pigmeecraft:pigmee_mentalmath_unit
  - pigmeecraft:pigmee_pattern_provider
  - pigmeecraft:pigmee_molecular_assembler
---

# Pigmee Autocrafting

## Mental arithmetic unit

Provides **256 bytes of crafting storage and one base execution thread**. Connect it to a powered ME network to run small autocrafting jobs.

<OptionalSection modId="!ae2lt">

This game uses AE2's native crafting CPU implementation.

</OptionalSection>

<OptionalSection modId="ae2lt">

This game uses AE2 Lightning Tech's time-wheel implementation, with the capacity and base parallelism described above.

</OptionalSection>

<RecipeFor id="pigmeecraft:pigmee_mentalmath_unit" />

## Pattern provider and assembler

Put encoded crafting patterns in a Pigmee Pattern Provider, place a Pigmee Assembler beside it, and connect the provider to the ME network. Request a job at a terminal: the CPU schedules it, the provider supplies ingredients and the assembler crafts the result.

The assembler has a fixed speed and no upgrade card slots. Larger or more complex jobs need a larger AE2 crafting system.

<RecipeFor id="pigmeecraft:pigmee_pattern_provider" />

<RecipeFor id="pigmeecraft:pigmee_molecular_assembler" />

For manual crafting using neighboring containers, see the [Pigmee Synthesis Station](synthesis-station.md).

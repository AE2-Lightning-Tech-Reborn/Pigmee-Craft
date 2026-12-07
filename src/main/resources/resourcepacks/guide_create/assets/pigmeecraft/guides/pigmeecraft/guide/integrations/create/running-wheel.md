---
navigation:
  title: Pigmee Running Wheel
  icon: pigmeecraft:pigmee_running_wheel
  position: 0
  parent: pigmeecraft:integrations/create/index.md
item_ids:
  - pigmeecraft:pigmee_running_wheel
---

# Pigmee Running Wheel

<BlockImage id="pigmeecraft:pigmee_running_wheel" scale="3" />

The <ItemLink id="pigmeecraft:pigmee_running_wheel" /> is a rotational kinetic generator powered by a standard Pigmee. Right-click with a <ItemLink id="pigmeecraft:pigmee_fumo" /> to insert it and connect shafts to either axle end; an empty wheel outputs no stress, and the Pigmee is never consumed.

<RecipeFor id="pigmeecraft:pigmee_running_wheel" />

## Output Tiers & Feeding

Default configuration values:

| State | Speed | Stress Capacity | Duration |
| --- | --- | --- | --- |
| Normal Running | 32 RPM | 256 SU | Continuous |
| Carrot | 64 RPM | 512 SU | 5 minutes |
| <ItemLink id="pigmeecraft:honey_glazed_carrot" /> | 96 RPM | 1,536 SU | 10 minutes |
| Golden Carrot | 128 RPM | 4,096 SU | 10 minutes |
| Carrot on a Stick Lure | 128 RPM | 4,096 SU | 30 minutes |

- Normal and Carrot tiers scale their SU/RPM with Create's Hand Crank setting; Honey-Glazed Carrot is fixed at **16 SU/RPM**; Golden Carrot and Lure tiers are fixed at **32 SU/RPM**.
- Feeding the same food refreshes its timer. Higher-tier foods override lower-tier ones; weaker foods cannot downgrade an active boost and are not consumed.

## Luring & Striking

- **Luring**: Right-click an occupied wheel with a Carrot on a Stick. Each activation costs **1 durability** (respecting Unbreaking; free in Creative). An active lure cannot be refreshed or overridden by food.
- **Strike Penalty**: Once the 30-minute lure ends, the Pigmee goes on **strike for 10 minutes**. While striking, it stops generating stress and instead consumes **32 SU/RPM** from any connected network (e.g., 4,096 SU if driven at 128 RPM).
- **Ending a Strike**: Feeding **1 regular Carrot** immediately ends the strike and restores normal 32 RPM running without granting a speed boost. Feeding **1 <ItemLink id="pigmeecraft:honey_glazed_carrot" />** immediately ends the strike and activates the 96 RPM / 10-minute Honey-Glazed Carrot boost. Golden Carrots and Carrots on a Stick cannot end a strike. Waiting out the full 10 minutes also restores normal running.

## Removal & Time Tracking

- **Removal**: Sneak + empty-hand right-click to retrieve the Pigmee (drops if your inventory is full); breaking the wheel also returns it.
- **State Persistence**: Regular food boosts clear on removal, whereas **lure and strike timers persist on the Pigmee item**—moving it to another wheel or placing it as a plushie will not reset them.
- **Timer Basis**: Tracked in server game ticks; continues while chunks are unloaded, pauses when the server stops, and cannot be skipped by sleeping or changing time of day.

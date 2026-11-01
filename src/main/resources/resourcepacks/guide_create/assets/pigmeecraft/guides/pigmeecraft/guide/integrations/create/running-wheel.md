---
navigation:
  title: Pigmee Running Wheel
  icon: pigmeecraft:pigmee_running_wheel
  position: 50
  parent: pigmeecraft:integrations/create/index.md
item_ids:
  - pigmeecraft:pigmee_running_wheel
---

# Pigmee Running Wheel

Right-click with a **regular Pigmee** to put it inside. Connect shafts to the axle on either side to supply power. The Pigmee is not consumed, and an empty wheel supplies no power.

<RecipeFor id="pigmeecraft:pigmee_running_wheel" />

## Power and food

These values use the default configuration:

| State | Speed | Total capacity | Duration |
| --- | --- | --- | --- |
| Normal running | 32 RPM | 256 SU | Continuous |
| Carrot | 64 RPM | 512 SU | 5 minutes |
| Golden carrot | 128 RPM | 4096 SU | 10 minutes |
| Carrot-on-a-stick lure | 128 RPM | 4096 SU | 30 minutes |

Normal and carrot capacity per RPM follow Create's Hand Crank configuration. Golden carrot and lure modes use a fixed 32 SU/RPM. The same food refreshes its timer. Golden carrots replace ordinary carrot boosts; the reverse is rejected without consuming food.

## Lures and strikes

Each successful lure uses **one durability**. Unbreaking is supported and creative mode uses no durability. While lured, the timer cannot be refreshed and food cannot replace the boost.

After the lure expires, Pigmee strikes for **ten minutes**. The wheel supplies no power and instead consumes **32 SU/RPM**: driving it at 128 RPM requires 4096 SU.

Feed **one ordinary carrot** during a strike to resume normal running at 32 RPM immediately. This carrot provides no speed boost. Golden carrots and the stick cannot end a strike. Waiting until the strike expires also restores normal running.

## Removal and time

Sneak-right-click with an empty hand to remove Pigmee; a full inventory drops it nearby. Breaking the wheel returns it too. Removal clears ordinary food boosts, but lure and strike deadlines stay on the Pigmee, even when moved to another wheel or placed as a doll.

Time uses server game ticks: unloaded chunks keep counting, server shutdown pauses, and sleep or day-time commands do not skip the wait.

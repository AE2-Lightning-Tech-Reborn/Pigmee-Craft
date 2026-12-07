---
navigation:
  title: Pigmee Bank
  icon: pigmeecraft:pigmee_bank
  position: 10
  parent: pigmeecraft:building/index.md
item_ids:
  - pigmeecraft:pigmee_bank
---

# Pigmee Bank

<BlockImage id="pigmeecraft:pigmee_bank" scale="3" />

The <ItemLink id="pigmeecraft:pigmee_bank" /> stores an unlimited quantity of a single item type. **An immediate 50% custody fee is charged on deposit**; the return ratio then rises over time toward 95% and never reaches 100%.

<RecipeFor id="pigmeecraft:pigmee_bank" />

## Depositing & Withdrawing

Each bank holds only one item type at a time (names, enchantments, and other item components must also match), with no storage cap:

- **Deposit**: Shift-click items in your inventory to deposit them directly.
- **Withdraw**: Use normal click, right-click (half stack), hotbar number keys, or Shift-click on the left output slot. Failed withdrawals when your inventory is full do not deduct from your balance.

## Return Ratio & Timing

| Milestone | Return Ratio (default config, no extra deposits) |
| --- | --- |
| Immediately on deposit | **50%** (50% custody fee applied) |
| After 10 in-game days (~200 real minutes) | **80%** |
| Long-term storage | Gradually approaches **95%** |

- **Time Tracking**: Uses server game ticks. Progress continues while chunks are unloaded and pauses when the server is stopped. Sleeping or changing time of day does not advance the timer.
- **Additional Deposits**: Recalculate the overall return ratio by principal weight, lowering the current percentage.
- **Partial Withdrawals**: Deduct principal at the current return ratio **without resetting the ratio or growth progress**.
  > Example: Depositing 100 items and withdrawing 25 at 50% deducts 50 principal; the remaining 50 principal keeps accruing normally.
- **Display**: The UI shows remaining principal, estimated return, currently withdrawable amount, and return ratio. Hover over abbreviated numbers to inspect exact values.

## Breaking & Changing Item Type

- **Breaking the Block**: Settles the account at the currently withdrawable amount and stores the balance inside the dropped Bank item rather than spilling items into the world. Re-placing it lets you claim the settled balance with no second fee and no further interest.
- **Discarding Dust**: Fractional remainders below 1 item are kept so you can top up with the same item, or use the **Clear Remainder** button to wipe the dust and switch to a different item.

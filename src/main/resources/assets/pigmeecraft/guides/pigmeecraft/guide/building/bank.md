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

**Deposits immediately incur a 50% holding fee.** Waiting improves the return rate but never returns the entire principal.

<RecipeFor id="pigmeecraft:pigmee_bank" />

## Deposit and withdraw

Each bank holds one item type with matching components, including names and enchantments. There is no quantity limit.

- Shift-click an inventory stack to deposit it directly.
- Shift-click the left output slot to withdraw. Normal clicks, right-click half stacks and number keys also work.
- A full inventory prevents withdrawal without debiting the account.

## Time and returns

With default settings and no further deposits, the return rate reaches **80% after ten game days**, then approaches 95% increasingly slowly. Time uses server game ticks: unloaded chunks keep accruing time, server shutdown pauses it, and sleep or day-time commands do not skip the wait.

Further deposits lower the overall return rate through a principal-weighted average. A withdrawal debits principal at the current rate and **does not reset that rate or its future growth**.

For example, deposit 100 items and withdraw 25 at 50%. This debits 50 principal, leaving the other 50 to keep growing.

The screen shows principal, expected return, whole items available and return rate. Hover over long numbers to read them in full.

## Breaking and changing item type

Breaking the bank settles it at the current available amount and keeps the proceeds in the dropped bank. Place it again to claim them, without another fee, more interest or a huge item spill.

Fractions below one item remain. Add more of the same item to accumulate them, or clear the remainder manually to change item type.

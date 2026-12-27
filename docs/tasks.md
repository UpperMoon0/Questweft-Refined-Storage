# Questweft Refined Storage task matrix

Each column represents one loader build. See [dependency pins and testing status](upstreams.md) for release details. The [task reference](../README.md#task-reference) lists units and thresholds.

| Tasks | Forge 1.12.2 | Forge 1.16.5 | Forge 1.20.1 | NeoForge 1.21.1 | NeoForge 26.1.2 |
| --- | --- | --- | --- | --- | --- |
| `online`, `controller`, `devices`, `wireless` | Yes | Yes | Yes | Yes | Yes |
| `external`, `importers`, `exporters`, `crafters` | Yes | Yes | Yes | Yes | Yes |
| `item_stock`, `fluid_stock`, `patterns` | Yes | Yes | Yes | Yes | Yes |
| `disks`, `disk_capacity`, `disk_used`, `disk_percent` | Yes | Yes | Yes | Yes | Yes |
| `power`, `power_capacity`, `demand` | Yes | Yes | Yes | Yes | Yes |
| `jobs`, `internal_craft` | Yes | Yes | Yes | Yes | Yes |
| Total | 20 | 20 | 20 | 20 | 20 |

The upstream matrix has no Refined Storage release for 26.2. NeoForge 1.21.1 uses Refined Storage 2.0.13. NeoForge 26.1.2 uses 3.5.0.

## For players

Link the controller or an active node for network tasks. Link the drive itself for disk readings and the crafter holding the pattern for internal crafts. Keep the chunk loaded. A powered network with a blocked crafting request can show jobs without adding craft progress. Check available ingredients and output space.

## For pack authors

To inspect requests for sticks, set `jobs` to minimum 1 with filter `minecraft:stick`. A single job requesting 64 sticks counts once. A tool request that uses sticks as ingredients contributes zero. The filter matches item type across metadata and component variants. Leaving it blank includes all listed jobs, including fluid requests. A blocked job can qualify. Use `internal_craft` for verified work.

Importer and exporter tasks measure active infrastructure. They do not measure transferred quantities. Disk filters distinguish units by requiring one disk item ID. On 1.12.2 use a metadata suffix for disk variants, for example `refinedstorage:storage_disk@0`. Legacy 1.12.2 and 1.16.5 pattern filters may be blank to count all patterns. Set the output item on newer builds.

## Repeatable order example

1. In the native quest editor add `internal_craft`. Use output `minecraft:stick`, leave input and recipe blank, and choose the scope containing the machine.
2. Set 32 operations per batch, 3 batches and a 1,200 tick window. The order requires 96 committed operations within one rolling minute at 20 TPS. A four-stick recipe adds one operation. A burst qualifies. Set the window to zero for cumulative work. The updated core saves partial windows in the world. Server downtime pauses the clock.
3. Enable native repeatability where available and add a claimable reward. On 1.16.5 place this task alone in its quest, enable **Renew after team payout** and make every reward a team reward. Claim all rewards before the next order.
4. For an alternative milestone, use the core compound objective in a separate non-repeatable quest. Reference distinct task IDs and choose the required number of completed tasks. See [contracts and compound objectives](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/contracts.md).

Test with a fresh team. Confirm that manual deposits leave operation progress unchanged. Craft once, reload the quest editor, then verify the output filter and window. Check the saved settings again after restarting the server.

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
| `imported_items`, `exported_items` | Yes | Yes | Yes | Yes | Yes |
| `completed_job` | Yes | Yes | Yes | Yes | Yes |
| `network_disks`, `network_disk_capacity`, `network_disk_used`, `network_disk_percent` | Yes | Yes | Yes | Yes | Yes |
| `imported_fluid`, `exported_fluid` | Yes | No | Yes | Yes | Yes |
| `consumption` | No | Yes | No | Yes | Yes |
| `imported_fluids`, `exported_fluids`, `processing_job`, `fluid_job` | No | Yes | No | No | No |
| `wireless_users` | No | Yes | No | Yes | Yes |
| `completed_external_job`, `completed_fluid_job` | No | No | No | Yes | Yes |
| `internal_units`, `processing_order`, `fluid_jobs`, `fluid_order` | No | No | Yes | No | No |
| `external_targets` | Yes | Yes | Yes | No | No |
| `consumed_energy`, `wireless_clients` | Yes | No | Yes | No | No |
| `processing_patterns` | No | No | No | Yes | Yes |
| Total | 32 | 34 | 36 | 34 | 34 |

The table counts task IDs in the source. The [Forge 1.20.1 trial](evidence/1.20.1/README.md) used a staged Core with `Processing.registerFluidJobs`. A [clean consumer build](acceptance.md) passed with Core revision `036ede8`. Preview binaries can share version 0.0.1 and differ in API support.

Link the Forge 1.20.1 crafter for order and output tasks. One internal operation yielding nine nuggets counts once for `internal_craft` and nine times for `internal_units`. An external fluid request for one bucket fulfilled in two partial returns gives one `fluid_jobs` and 1,000 mB of `fluid_order` on completion. Manual returns can satisfy external orders. Filter a terminal order by `questweft_refined_storage:pattern/<uuid>` to match its encoded layout including slot order and NBT. This identifier uses the name UUID of the tag’s UTF-8 SNBT and does not identify a machine recipe.

For the NeoForge [1.21.1](../neoforge-1.21.1/examples/orders.snbt) and [26.1.2](../neoforge-26.1.2/examples/orders.json5) examples, link the autocrafter that owns the external pattern and set the output registry ID. One completed order counts once, regardless of quantity. Manual returns can qualify. Missing evidence after a reload, incomplete returns and cancellation give no credit. Keep `completed_job` for internal roots.

On [Forge 1.16.5](evidence/1.16.5/README.md), leave the fluid traffic filter empty. Import measures source drains and export measures accepted fills. The 20 completed ticks include recirculated fluid. The trial moved 1,000 mB and circulated another 300 mB, recording 1,300 mB in each direction. For Forge 1.20.1 and NeoForge use the singular IDs `imported_fluid` and `exported_fluid`.

For fluid and FE examples see [NeoForge 1.21.1](../neoforge-1.21.1/NETWORK.md) and [NeoForge 26.1.2](../neoforge-26.1.2/NETWORK.md). The fluid tests used controlled endpoints. Test your own tanks separately.

NeoForge 1.21.1 uses Refined Storage 2.0.13. NeoForge 26.1.2 uses 3.5.0.

## Editing and diagnosing a task

Start with the [stock workshop](../examples/README.md). Reopen the saved task and compare its fields against the [Core field checklist](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/migration.md#field-checklist). See the [client and server records](acceptance.md#editor-and-chapter-evidence) for coverage by version.

| Fields | Try this | If progress stalls |
| --- | --- | --- |
| `type`, task ID | Choose a supported row above and let FTB assign a unique ID. | Restore a missing adapter before saving. Changing the ID disconnects existing progress. |
| `scope`, `aggregation` | Use `LINKED` and `SUM` for stock across two networks. | Run `/questweft links`. Two endpoints on one network count its stock once. Keep both networks powered and loaded. |
| `filter`, `comparison`, `threshold` | Select `minecraft:iron_ingot` for item stock and `MINIMUM` 64. Maximum and minimum include equality. | Use a valid disk for capacity tasks. In the [Forge 1.20.1 zero tests](evidence/1.20.1/README.md#invalid-storage-filters-and-zero-goals), an invalid disk never passed. An absent valid type gave zero count, capacity and use, with no percentage. |
| `duration`, `grace` | Set 100 and 0 for five uninterrupted seconds at 20 TPS. Set duration 0 for one reading. | Grace pauses an observed miss. A missing reading breaks a streak immediately. |
| `count`, `output`, `input`, `recipe` | On NeoForge select one completed item order with count 1 and output `minecraft:stick`. | Use `internal_craft` for observed input and output. It has no Minecraft recipe selector. The three completed order types accept output only. |

## For players

Link the controller or an active node for network tasks. Use an active endpoint for [legacy network disk totals](../forge-1.12.2/README.md#network-disks). Link the drive itself for per-drive disk readings and the crafter holding the pattern for internal crafts. Keep the chunk loaded. A powered network with a blocked crafting request can show jobs without adding craft progress. Check available ingredients and output space.

## For pack authors

To inspect requests for sticks, set `jobs` to minimum 1 with filter `minecraft:stick`. A single job requesting 64 sticks counts once. A tool request that uses sticks as ingredients contributes zero. The filter matches item type across metadata and component variants. Leaving it blank includes all listed jobs, including fluid requests. A blocked job can qualify. Use `internal_craft` for verified work.

Use `importers` and `exporters` for active device counts. Use `imported_items` and `exported_items` for actual movement. Disk filters distinguish units by requiring one disk item ID. On 1.12.2 use a metadata suffix for disk variants, for example `refinedstorage:storage_disk@0`. Legacy 1.12.2 and 1.16.5 pattern filters may be blank to count all patterns. Set the output item on newer builds.

## Choose a crafting objective

Use `internal_craft` for each committed internal pattern, including intermediate steps. Use `completed_job` for a whole order whose final pattern is internal. Bind the crafter owning the requested pattern. Leave input and recipe empty. The optional output filter selects the requested item. Set the count to 10 for ten separate completed orders.

An order for 64 sticks counts once, even if the network performs many subcrafts. Space for only part of the result delays order credit until the outstanding buffer clears. Cancelling an unfinished order excludes it even if a partial result reached storage. Earlier committed operations still count toward `internal_craft`. External processing cannot be the qualifying final step. Ingredients may come from other systems. Completion certifies the order and buffer drain, without proving a particular destination or the origin of every ingredient.

## Repeatable order example

1. In the native quest editor add `internal_craft`. Use output `minecraft:stick`, leave input and recipe blank, and choose the scope containing the machine.
2. Set 32 operations per batch, 3 batches and a 1,200 tick window. The order requires 96 committed operations within one rolling minute at 20 TPS. A four-stick recipe adds one operation. A burst qualifies. Set the window to zero for cumulative work. The updated core saves partial windows in the world. Server downtime pauses the clock.
3. Enable native repeatability where available and add a claimable reward. On 1.16.5 place this task alone in its quest, enable **Renew after team payout** and make every reward a team reward. Claim all rewards before the next order.
4. For an alternative milestone, use the core compound objective in a separate non-repeatable quest. Reference distinct task IDs and choose the required number of completed tasks. See [contracts and compound objectives](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/contracts.md).

Test with a fresh team. Confirm that manual deposits leave operation progress unchanged. Craft once, reload the quest editor, then verify the output filter and window. Check the saved settings again after restarting the server.

## Check a logistics line

Choose `imported_items` for items entering the network or `exported_items` for items accepted by adjacent destinations. Leave the filter empty. Set minimum 64 and duration 1,200 to require at least 64 items per trailing second for one minute at 20 TPS. Link one powered endpoint per network.

Each sample sums the previous 20 completed ticks from standard active devices. Simulations, rejected quantities, fluid transfers and manual deposits contribute zero. A removed or disconnected device stops contributing. History belongs to the device and network, and clears after server restart. The core's persisted operation windows apply separately to crafting orders.

For a controlled test, isolate one exporter, disable autocrafting, put 64 items in network storage and leave space for only 7 in its destination. After the transfer, the export reading should peak at 7 and fall to zero once the window passes. Filling the destination before the test should keep the reading at zero. A return loop can generate real traffic repeatedly, so reserve progression rewards for committed crafting operations if duplication of credit matters.

## Require both work and an order

The [paired task example](../examples/work-and-order.snbt) gives the task fields for a single quest on 1.21.1. In the native editor create both tasks, leave sequencing off and require both. Keep generated IDs unique when using snippets. Link the crafter. Encode one iron block into nine ingots and one ingot into nine nuggets. Request 81 nuggets from one block. Expect nine internal nugget operations and one completed nugget order. If cancelled after partial production, work remains and the order requires a successful retry.

Each task measures its own events. Work in a prior job can contribute to the operation count. These requirements cannot prove a shared transaction or an item's complete provenance.

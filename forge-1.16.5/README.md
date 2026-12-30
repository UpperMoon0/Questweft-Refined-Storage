# Questweft Refined Storage for Forge 1.16.5

Install the matching Questweft core, its FTB dependencies and refinedstorage 1.9.18. This adapter is experimental. Use a separate test world. With a staged core, run `../gradlew build -PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1` from this directory.

The native tasks support team links and the core detection scopes. The following list covers common readings. See the [full task matrix](../docs/tasks.md) for all registered tasks.

- `questweft_refined_storage:online`
- `questweft_refined_storage:devices`
- `questweft_refined_storage:power`
- `questweft_refined_storage:power_capacity`
- `questweft_refined_storage:demand`
- `questweft_refined_storage:patterns`
- `questweft_refined_storage:jobs`

## Stored resources

Use `item_stock` with `minecraft:iron_ingot` or `fluid_stock` with `minecraft:water`. Both require a filter. Match the default untagged variant, including any accessible external storage. The result measures available stock. Transfers can change this total. For a ten-minute reserve set minimum 10000 and duration 12000.

Link a running controller or an active node. Demand is the network usage reading in FE per tick.


## Network infrastructure

Link a powered endpoint. Network readings count active devices. Shared readings use a per-tick cache for the same network and metric. An importer or exporter counts as installed infrastructure even while idle.

- `controller` requires a running network. `importers`, `exporters`, `external`, `wireless` and `crafters` count active nodes of that type.
- `patterns` accepts an optional output item ID. Leave it blank to count every registered pattern.
- `disks`, `disk_capacity`, `disk_used` and `disk_percent` require a disk drive as the target and a disk item filter. The drive contributes its own disks. Item and fluid disks use separate item IDs. A negative capacity makes capacity and percentage unavailable.

- To aggregate drives on a network, use `network_disks`, `network_disk_capacity`, `network_disk_used` or `network_disk_percent` with one disk item ID. The percentage uses the sum of used units divided by the sum of capacity. A network split excludes disconnected drives.
- `consumption` counts actual controller debits over 20 completed ticks in FE. A creative controller bypasses normal debits. `wireless_users` counts online players in the active wireless item manager.

## Internal craft

Link the crafter holding the pattern. Select `internal_craft` and set the output to `minecraft:stick`. One internal iteration counts once, including intermediate steps. The optional input matches the first actual extracted item. Leave the recipe field blank. The upstream pattern does not preserve a Minecraft recipe ID. External patterns, simulated extractions and storage delivery retries cannot trigger this task.

For an external item order select `processing_job` and filter by requested item. For a fluid order select `fluid_job` and filter by fluid ID. Both count completed orders. A 1,000 mB request returned in 400 and 600 mB increments earns one credit when the return is complete. The tracked resource may come from a manual insertion, so use separate evidence for manufacturing.

[Import the order chapter](../docs/evidence/1.16.5/README.md#install-the-playable-chapter) to try the four measurements.

## Integrated factory test

From this directory run `../gradlew -PfactoryTest -PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1 runClient` with the matching staged core. On a headless host run under Xvfb with `LIBGL_ALWAYS_SOFTWARE=1`. This opt-in profile creates a fresh disposable flat world, adds test-only quests and machines and exits on success. Require `QUESTWEFT_REFINED_STORAGE_16_OK` in the log. Run a normal build without the profile to produce release jars.

The fixture links an active crafter to a test team. The crafter has two patterns converting an iron block to nine ingots and each ingot to nine nuggets. A creative controller and 1K storage block complete the network. The manager receives an 81-nugget order. After partial production, it cancels that order. The fixture submits a fresh order when cancellation has finished.

The completed order count must remain zero after cancellation, then reach one after the retry. The operation count keeps the committed work before cancellation and adds nine new operations on retry. The intermediate ingots must leave the ingot order counter at zero. Use `internal_craft` for machine work or `completed_job` for finished orders.

See [physical transfer acceptance](../docs/upstreams.md#physical-transfer-acceptance) for the barrel setup, retry counts and remaining validation scope.

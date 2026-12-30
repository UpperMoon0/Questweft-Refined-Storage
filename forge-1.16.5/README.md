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

## External storage

Use `external_targets` to count distinct loaded storage endpoints facing active external storage nodes. Two faces against one barrel count once. A missing block entity contributes zero. An endpoint can expose several inventories, and separate blocks can hide a shared remote store. This metric counts endpoints, so it cannot establish unique contents across remote inventories or across mods.

When two active external storage nodes expose the same loaded block entity for the same resource type, the corresponding stock objective reports an unavailable reading. The upstream cache has already combined the two views. This also applies to a SUM across independent networks connected to the same physical block. Questweft rejects the entire ambiguous total even when each network sees the block only once. Remove the redundant connection, select just one network, or use distinct storage blocks and wait for the network to refresh. For example, two independent networks viewing one barrel of 32 bread cannot satisfy a target of 64. Two separate barrels with 32 each can. The same rule protects fluid totals. The `external_targets` objective can count the shared endpoint exactly once.

Both halves of a loaded vanilla double chest share one identity. A missing or inconsistent partner makes the reading unavailable. Network stock cannot safely distinguish remote inventories reached through interfaces. The adapter therefore rejects active views of AE2 and Refined Storage interfaces, AE2 multipart cable hosts, Refined Storage external storage nodes and endpoints registered with Core's proxy resolver. For stock goals, connect directly to independent inventories or remove the bridge from the measured network. Third-party proxies without a registered resolver can hide shared contents. Avoid summing networks that use them.

## Restricting disk objectives

Select a disk item or type its registry ID followed by an NBT subset. For example, `refinedstorage:1k_storage_disk{tier:7}` checks an integer tag named `tier` set to seven. This is an example custom tag. An ordinary untagged disk will not match it. A nondisk, missing item, invalid SNBT or filter longer than 512 characters makes the reading unavailable.

Network disk readings and sums across drives group copies by storage UUID. A percentage sum with overlapping disks is unavailable because its denominator would depend on link order. Copying a disk stack cannot multiply the measured capacity of a shared disk. Use distinct empty disks with distinct storage IDs. If the same backing is mounted twice, back up the world, stop writes and unmount the duplicate before relying on stock totals.

## Internal craft

Link the crafter holding the pattern. Select `internal_craft` and set the output to `minecraft:stick`. One internal iteration counts once, including intermediate steps. The optional input matches the first actual extracted item. Leave the recipe field blank for any layout. To require one layout use its encoded pattern key. External patterns, simulated extractions and storage delivery retries cannot trigger this task.

For an external item order select `processing_job` and filter by requested item. For a fluid order select `fluid_job` and filter by fluid ID. Both count completed orders. A 1,000 mB request returned in 400 and 600 mB increments earns one credit when the return is complete. The tracked resource may come from a manual insertion, so use separate evidence for manufacturing.

[Import the order chapter](../docs/evidence/1.16.5/README.md#install-the-playable-chapter) to try the four measurements.

## Integrated factory test

From this directory run `../gradlew -PfactoryTest -PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1 runClient` with the matching staged core. On a headless host run under Xvfb with `LIBGL_ALWAYS_SOFTWARE=1`. This opt-in profile creates a fresh disposable flat world, adds test-only quests and machines and exits on success. Require `QUESTWEFT_REFINED_STORAGE_16_OK` in the log. Run a normal build without the profile to produce release jars.

The fixture links an active crafter to a test team. The crafter has two patterns converting an iron block to nine ingots and each ingot to nine nuggets. A creative controller and 1K storage block complete the network. The manager receives an 81-nugget order. After partial production, it cancels that order. The fixture submits a fresh order when cancellation has finished.

The completed order count must remain zero after cancellation, then reach one after the retry. The operation count keeps the committed work before cancellation and adds nine new operations on retry. The intermediate ingots must leave the ingot order counter at zero. Use `internal_craft` for machine work or `completed_job` for finished orders.

See [physical transfer acceptance](../docs/upstreams.md#physical-transfer-acceptance) for the barrel setup, retry counts and remaining validation scope.

### Optional pattern key

Hold an encoded pattern in the main hand and run `/questweft pattern`. Click the returned `questweft_refined_storage:pattern/<uuid>` to copy it. Paste the whole value into the recipe field of `internal_craft`, `completed_job`, `processing_job` or `fluid_job`. Keep the output selector set to the requested item or fluid. The key identifies the encoded pattern stack's full NBT. Compound key order is ignored, but list positions, types, custom names and other tag changes can change the key. Copy it again after edits. Upstream provides no original Minecraft recipe ID for an arbitrary encoded processing contract.

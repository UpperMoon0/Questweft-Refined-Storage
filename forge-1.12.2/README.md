# Questweft Refined Storage for Forge 1.12.2

Install the matching Questweft core, its FTB dependencies and refinedstorage 1.6.16. This adapter is experimental. Use a separate test world. Use JDK 8 and Gradle 5.6.4. With a staged core, run `./gradlew build -PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1` from this directory.

The native tasks support team links and the core detection scopes. The following list covers common readings. See the [full task matrix](../docs/tasks.md) for all registered tasks.

- `questweft_refined_storage:online`
- `questweft_refined_storage:devices`
- `questweft_refined_storage:power`
- `questweft_refined_storage:power_capacity`
- `questweft_refined_storage:demand`
- `questweft_refined_storage:patterns`
- `questweft_refined_storage:jobs`

Link active network endpoints with the Questweft Linker. For online status, leave the registry filter blank. Two endpoints on the same network contribute once. For an uptime quest use online, minimum 1 and 12000 ticks. Power measurements truncate to whole native units. Jobs measure current activity.

## Stored resources

Use `item_stock` with `minecraft:iron_ingot` or `fluid_stock` with `water`. Both require a filter. Match the default untagged variant, including any accessible external storage. The result measures available stock. Transfers can change this total. For a ten-minute reserve set minimum 10000 and duration 12000.

Link a running controller or an active node. Demand is the network usage reading in FE per tick.

For ForgeGradle development launches, the build selects the official Forge 2864 Side enum and applies FTBLib's access rules. The normal mod jar includes neither the Forge enum nor dependency access rules.


## Network infrastructure

Link a powered endpoint. Network readings count active devices. Shared readings use a per-tick cache for the same network and metric. An importer or exporter counts as installed infrastructure even while idle.

- `controller` requires a running network. `importers`, `exporters`, `external`, `wireless` and `crafters` count active nodes of that type.
- `patterns` accepts an optional output item ID. Leave it blank to count every registered pattern.
- `disks`, `disk_capacity`, `disk_used` and `disk_percent` require a disk drive as the target and a disk item filter. The drive contributes its own disks. Item and fluid disks use separate item IDs. A negative capacity makes capacity and percentage unavailable.
Use a metadata suffix for the disk variant, such as `refinedstorage:storage_disk@0`. Omitting the suffix selects metadata zero.

## Internal craft

Link the crafter holding the pattern. Select `internal_craft` and set the output to `minecraft:stick`. One internal iteration counts once, including intermediate steps. The optional input matches the first occupied ingredient in the resolved pattern. Leave the recipe field blank. The upstream pattern does not preserve a Minecraft recipe ID. External patterns, simulated extractions and storage delivery retries cannot trigger this task.

The distributed jar declares a Forge loading plugin for this version. The hook checks the expected upstream method before installing. An unknown method shape leaves crafting progress unavailable. The Gradle client and server tasks load the plugin explicitly.

## Network disks

Link a running controller or an active node. Use `network_disks`, `network_disk_capacity`, `network_disk_used` or `network_disk_percent` to aggregate active drives on that network. Choose a disk tier, for example `refinedstorage:storage_disk@1` for 4k item disks. Filters use the item ID and metadata, with zero as the default tier. A repeated UUID counts once. An invalid disk or conflicting totals for one UUID make the sample unavailable. Capacity and usage are in items or mB according to the filter. Fill is total usage divided by total capacity, expressed as a percentage rounded down. Unlimited capacity gives no capacity or fill result. An empty selection returns zero disks and no percentage.

The [chapter](examples/chapters) asks for at least two 4k item disks for 100 consecutive ticks. Install one disk per drive and link the controller. In an isolated profile, copy the chapter folder `007b2001` to `config/ftbquests/normal/chapters/` while stopped. Add its ID to the existing `index.snbt` list. Reserve IDs `007b2001` through `007b2003` and keep the existing index entries. A fresh profile can use the supplied index. See the [server trial](../docs/evidence/1.12.2/traffic.md).

For local and network disk tasks, select `refinedstorage:storage_disk` or `refinedstorage:fluid_storage_disk` with an optional metadata tier from 0 through 4. An invalid selector gives no measurement, so an exact-zero target cannot match it. A valid tier with no matching disks has a real count of zero.

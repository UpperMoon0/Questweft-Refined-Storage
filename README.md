# Questweft Refined Storage

<img src="project-icon.png" alt="Questweft Refined Storage" width="96" align="right">

Give a storage network a job in the quest book. Ask teams to keep a reserve of iron, connect external inventories, or keep a disk drive below 80% utilization.

[Task matrix and play guide](docs/tasks.md) · [Version matrix and source review](docs/upstreams.md) · [Example tasks](examples/tasks.snbt) · [Changelog](CHANGELOG.md) · [Issues](https://github.com/UpperMoon0/Questweft-Refined-Storage/issues) · [NsTut Discord](https://discord.gg/4vD9WuT2As)


**0.0.1 development preview** · [Import a workshop chapter](examples/README.md) · [Core dependencies](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/compatibility.md) · [MIT license](LICENSE)

On Forge 1.20.1, [import the foundry chapter](docs/evidence/1.20.1/README.md#play-the-chapter) to try three team goals for production, item orders and fluid orders.

[Editor captures and verified imports](docs/acceptance.md#editor-and-chapter-evidence) · [Field troubleshooting](docs/tasks.md#editing-and-diagnosing-a-task)

## Minecraft targets

The main guide describes NeoForge 1.21.1. Use the matching loader build on both sides. These experimental ports have separate dependency pins and task lists. Test on a copy of your world.

- [Forge 1.12.2](forge-1.12.2/README.md)
- [Forge 1.16.5](forge-1.16.5/README.md)
- [Forge 1.20.1](forge-1.20.1/README.md)
- [NeoForge 26.1.2](neoforge-26.1.2/README.md)

On 1.12.2 and 1.16.5 craft the linker with iron, a compass and redstone. On newer targets use copper in place of iron. A team can use a primary link, several links or an area of loaded machines. Claim discovery uses FTB Utilities on 1.12.2 and FTB Chunks on later versions. The core item stock task can also read one online member or combine team inventories.

## Choosing targets on NeoForge 1.21.1

Use a **Quest Linker** on a team machine and check `/questweft links`. Craft it with a compass, copper ingot and redstone dust. Select **Primary link** for one endpoint or **All team links** to include multiple devices. Radius, area, dimension and FTB Chunks scopes support automatic team attribution. See the [scope guide](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/scopes.md) for ownership, aggregation and loaded chunk requirements. The operator command `bind` replaces all team links. Use `add` to preserve existing links.

## Installation

See the [Forge 1.20.1 adapter](forge-1.20.1/README.md) for Java 17 builds, pins and measurement differences.

This development target uses Minecraft 1.21.1, Java 21 and NeoForge 21.1.240. Install the same mods on server and clients.

- [Questweft](https://github.com/UpperMoon0/Questweft) 0.0.1 and this integration
- Refined Storage 2.0.13
- FTB Quests 2101.1.42, FTB Library 2101.1.41, FTB Teams 2101.1.12 and Architectury API 13.0.11

## Authoring

1. As an operator, run `/questweft bind Alex 120 64 -40` in the network's dimension. Substitute a team member and the coordinates of an active disk drive or controller on a single network. Binding replaces the team's previous target. Use `/questweft unbind Alex` to clear it.
2. In the FTB Quests editor, add a **Refined Storage** task. Choose a minimum, maximum or exact threshold and duration in server ticks. Zero duration requires a single matching reading.
3. For **Stored items**, set the filter to `minecraft:iron_ingot`, minimum to 10,000 and duration to 1,200 ticks for one minute at 20 TPS. Set **Disk capacity by type** to 1,000 and the filter to `refinedstorage:1k_storage_disk` for 200 ticks to require that capacity for ten seconds.

[Example task data](examples/tasks.snbt) shows the serialized fields for both tasks. If editing quest files offline, merge the task objects into a quest's tasks list and assign unique IDs.

## Linked targets

For a network-wide task with linked targets and sum aggregation, each active Refined Storage network contributes once. Binding two blocks on a network holding 5,000 ingots still measures 5,000. A separate network holding 1,000 more brings the total to 6,000. Identity follows the live network object at each sample, so a split can produce two readings and a merge collapses them into one.

The four per-drive tasks use each bound drive separately. Two drives on the same network can both contribute matching disks. Crafting events count individual committed operations separately from these snapshots.

## Task reference

Use the namespace `questweft_refined_storage`. Item stock and patterns require a registered item ID. Fluid stock requires a fluid ID such as `minecraft:water`. These keys match default components. All other filters may stay empty except where noted.

| Task ID | Measurement |
|---|---|
| `completed_job` | Completed internal orders |
| `internal_craft` | Committed internal autocrafting operations |
| `online` | Storage network online |
| `controller` | Active controllers |
| `devices` | Active network nodes |
| `item_stock` | Stored items |
| `fluid_stock` | Stored fluid (mB) |
| `patterns` | Patterns for item |
| `jobs` | Listed crafting tasks, optionally filtered by requested item ID |
| `crafters` | Active pattern providers |
| `external` | Active external storage nodes |
| `wireless` | Active wireless transmitters |
| `importers` | Active importers |
| `exporters` | Active exporters |
| `imported_items` | Items accepted into the network in the previous 20 ticks |
| `exported_items` | Items accepted by export destinations in the previous 20 ticks |
| `power` | Stored energy (FE) |
| `power_capacity` | Energy capacity (FE) |
| `demand` | Active idle demand (FE/t) |
| `disks` | Installed disks by type |
| `disk_capacity` | Disk capacity by type |
| `disk_used` | Used disk space by type |
| `disk_percent` | Disk utilization by type (%) |

### Fluid and energy activity on NeoForge

| Task ID | Total over the previous 20 complete ticks |
|---|---|
| `imported_fluid` | Gross fluid accepted through active importers (mB) |
| `exported_fluid` | Gross fluid accepted through active exporters (mB) |
| `consumption` | Energy actually drawn from the network (FE) |

Link an active network endpoint and leave the filter empty. Use a minimum of 1000 on fluid export for one bucket in a rolling second at 20 TPS. Circulation counts again. Removing an exporter removes its contribution. Compare actual energy extraction with configured demand in FE per tick only after aligning their units. See the [1.21.1](neoforge-1.21.1/NETWORK.md) and [26.1.2](neoforge-26.1.2/NETWORK.md) fixtures.

### Processing patterns on NeoForge

| Task | What counts |
|---|---|
| `processing_patterns` | Processing patterns on the linked network. Leave the filter blank for all or enter the encoded pattern UUID. |

### External orders on NeoForge

| Task | What counts |
|---|---|
| `completed_external_job` | Completed external item orders, filtered by requested item |
| `completed_fluid_job` | Completed external fluid orders, filtered by requested fluid |

Link the autocrafter. The requested root pattern must be external, every iteration must be sent and received, and outputs and staging buffers must clear. A manual return can complete the order. To prove production, measure the machine directly. RS omits completed external stages from snapshots. If a reload loses that evidence before the order finishes, the task gives no credit. See [1.21.1](neoforge-1.21.1/NETWORK.md) and [26.1.2](neoforge-26.1.2/NETWORK.md).

### Forge 1.20.1 orders and activity

| Task | What counts |
|---|---|
| `internal_units` | Items produced by committed internal crafts |
| `processing_order` | Completed external item orders |
| `fluid_jobs` | Completed fluid orders |
| `fluid_order` | Requested volume of completed fluid orders (mB) |
| `external_targets` | Distinct loaded block entity positions facing active external storage nodes |
| `consumed_energy` | Controller energy debited over the last 20 complete ticks (FE) |
| `wireless_clients` | Online players with an open network item session |

This port also uses `imported_fluid` and `exported_fluid` for gross mB in 20 completed ticks. Use an empty filter. Two nodes facing one barrel count as one target. Separate proxies for the same storage can still have distinct positions. See the [trial and Core requirements](docs/acceptance.md).

### Network disk totals across all five ports

| Task ID | Measurement across active drives of one network |
|---|---|
| `network_disks` | Matching physical disks |
| `network_disk_capacity` | Total capacity in items or mB |
| `network_disk_used` | Total contents in items or mB |
| `network_disk_percent` | Total contents divided by total capacity, rounded down to whole percent |

Link the controller or an active node. Choose one disk tier. A repeated UUID counts once, conflicting readings invalidate the sample and zero capacity has no percentage. See the [legacy chapter and limits](forge-1.12.2/README.md#network-disks) and [server trial](docs/evidence/1.12.2/traffic.md).

On Forge 1.20.1, network selectors accept an optional NBT subset, for example `refinedstorage:1k_storage_disk{Factory:1b}`. Local disk tasks still take an item ID.

On NeoForge, bind a powered network endpoint and select the exact disk item, for example `refinedstorage:1k_storage_disk`. Active drives sharing a backing count that backing once. An unlimited disk reports usage but has no capacity or percentage reading. For a narrower match use `refinedstorage:1k_storage_disk[minecraft:enchantment_glint_override=true]`. Unspecified components are ignored. See the [1.21.1 SNBT example](neoforge-1.21.1/examples/components.snbt) or [26.1.2 JSON5 example](neoforge-26.1.2/examples/components.json5).

On both NeoForge ports, use `wireless_users` with an empty filter to count players with an open, reachable wireless grid on this network. The `wireless` task counts transmitters. [Server checks](neoforge-1.21.1/NETWORK.md) used controlled connectivity, without a player operating the menu.

### Forge 1.16.5 external orders and network activity

| Task | What counts |
|---|---|
| `processing_job` | One completed external item order, filtered by requested item |
| `fluid_job` | One completed fluid order, filtered by requested fluid |
| `wireless_users` | Players online in the active wireless item manager |
| `imported_fluids` | Gross mB drained from sources over 20 completed ticks |
| `exported_fluids` | Gross mB accepted by destinations over 20 completed ticks |

A tracked return of 400 then 600 mB for one bucket of lava completes one order. A manual supplier can satisfy the pattern. Use a machine objective to prove manufacturing. The [Forge 1.16.5 server trial](docs/evidence/1.16.5/README.md) also measured `consumption` as actual FE debited over 20 completed ticks. Creative controllers bypass the debit. For network disk totals, filter by disk item and allow the network to rebuild after changing cables. The trial explicitly invalidated the graph.

### Per-drive readings

The four per-drive tasks require binding a disk drive and supplying an exact disk item ID such as `refinedstorage:1k_storage_disk`. They measure matching disks in that drive, in items or mB according to disk type. Mixed units are never summed. A disk of unknown or unlimited size makes numeric capacity and utilization unavailable. Idle demand sums configured usage for active nodes. It does not measure actual FE extracted. The network must have stored power when energy is required.

Percentages round down. Zero capacity has no utilization. Network stock includes exposed external storage. Bus, importer, exporter and wireless counts describe active infrastructure. A running job can stall or be cancelled. For gross item movement use the two traffic tasks with an empty filter. A loop can satisfy a throughput goal. Only internal crafting events certify completed pattern iterations. See the [logistics guide](docs/tasks.md#check-a-logistics-line).

### Count internal autocrafts

Bind the autocrafter holding the pattern. In **Internal autocrafts**, enter an output such as `minecraft:stick` and an operation count. The input field matches the first consumed item in pattern order. Empty input and output fields accept any item. NeoForge omits the recipe selector because the network stores a layout without the original Minecraft recipe ID. Leave the recipe field blank where shown.

Each internal pattern iteration that commits its items qualifies once, including intermediate products in a larger job. A batch of four sticks counts once. This condition excludes imports, external processing patterns, returned buffers, and manual crafting. Delivery and whole-job success are separate concepts.

## Choose a crafting objective

Use `internal_craft` for each committed internal pattern, including intermediate steps. Use `completed_job` for a whole order whose final pattern is internal. Bind the crafter owning the requested pattern. Leave input and recipe empty. The optional output filter selects the requested item. Set the count to 10 for ten separate completed orders.

An order for 64 sticks counts once, even if the network performs many subcrafts. Space for only part of the result delays order credit until the outstanding buffer clears. Cancelling an unfinished order excludes it even if a partial result reached storage. Earlier committed operations still count toward `internal_craft`. External processing cannot be the qualifying final step. Ingredients may come from other systems. Completion certifies the order and buffer drain, without proving a particular destination or the origin of every ingredient.

## Troubleshooting

Keep a team member online and the target loaded. Check power, the bound block and the exact filter ID. Missing targets, ambiguous networks and unknown filters cannot satisfy even a zero threshold. Gaps interrupt an unfinished sustained objective. After a split, the probe follows the bound block's network. Check the team's binding after replacing a machine.

## Development

Run `python3 tools/check-task-matrix.py` to compare each version column and its task count with the bundled English task names and the reference table.

Use Java 21 and `./gradlew :neoforge-1.21.1:build --max-workers=1`. The build resolves a pinned core from NsTut Maven. For local testing, supply a published binary with `-PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1`. The artifact is `dev.nstut.questweft:questweft_refined_storage-neoforge-1.21.1:0.0.1`. Add probes during common setup, include editor translations, and return -1 for an unavailable reading. Server samples are shared by network, filter and game tick. See the source notes for lifecycle and acceptance cases.

MIT licensed. Upstream mods are separate dependencies.

### What consecutive ticks measure

A local reading follows the bound device. For a shared measurement the adapter supplies a network identity. A missing reading or changed measured source breaks continuity. A split or merge can retain that identity, so meeting a duration cannot certify unchanged topology. The default grace period is zero. A positive grace period pauses the timer during brief observed threshold misses. Those ticks earn no progress.

See the [per-version acceptance record](docs/acceptance.md) for reproducible physical transfer checks and outstanding pack scenarios.

## Build against Questweft Core

Normal builds use the matching `dev.nstut.questweft:questweft-<loader>-<minecraft>:0.0.1` binary from `https://nstut.cloud/maven`. Until publication, follow the [staging instructions](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/api.md). Replace the example file URL with the absolute path to your verified Maven stage. Install the runtime JAR for the same loader and game version on both sides.

# Questweft Refined Storage for NeoForge 26.1.2

[Task matrix and play guide](../docs/tasks.md)

Install this mod, Questweft core 0.0.1, Refined Storage 3.5.0, FTB Quests 26.1.2.10, FTB Library 26.1.2.13 and FTB Teams 26.1.2.5 on clients and the server. This build targets NeoForge 26.1.2.76 and Java 25.

## Building

Use the Gradle 9.8.0 wrapper in this directory. The build resolves the pinned core binary from Maven. For a local candidate, first run `./gradlew publishToMavenLocal` in the core repository's `neoforge-26.1.2` directory. Then run the following commands individually in this directory.

```sh
./gradlew -PquestweftMaven="file://$HOME/.m2/repository" build
./gradlew -PquestweftMaven="file://$HOME/.m2/repository" -Pacceptance runGameTestServer
```

The first command packages the mod and sources under `build/libs`. The acceptance profile disables packaging, starts the GameTest server with Refined Storage and FTB Quests, loads the internal crafting hook and checks a creative controller, import and export strategy calls, and device removal.

## Measurement semantics

Use the FTB Quests editor to add an online network task. Set the target to 1, leave the filter empty and set the duration to 12,000 ticks for ten minutes at 20 TPS. Link a loaded controller. A network shared by multiple linked endpoints counts once per objective.

The [task reference](../README.md) also applies here. Active importers and exporters indicate infrastructure availability. Stored quantities include accessible external storage. Use the internal crafting task to count completed internal pattern iterations, including nested patterns. Its item output filter matches the first pattern output. A pattern UUID does not provide a Minecraft recipe ID. Leave the recipe field empty. Cancellations, external processing and manual deposits cannot trigger that task.

## Version-specific integration

The dependency is [Refined Storage 3.5.0](https://modrinth.com/mod/refined-storage/version/l1fy4PmE). The [source revision](https://github.com/refinedmods/refinedstorage2/tree/6332d219ad9d68bfe8317058fe975f8bc85606c9) retains the internal task pattern commit point and its provider's step behavior. The configurable energy node hierarchy in this release still exposes current active state and idle demand. Disk quantities come from the server storage repository and require one exact disk item type to keep the unit consistent. The tests exercise the upstream task engine and graph, and check bytecode around the commit point. Re-run these checks before updating the dependency.

## Verification

Twenty-one JVM tests passed on Java 25. The NeoForge GameTest server passed the controller test with the locally published core binary. The test attaches upstream importer and exporter nodes to the placed creative controller network. With an in-memory source and a destination accepting only 7 of 32 items, the live hooks recorded 32 imports and 7 exports. The other 25 stayed in network storage. Removing the importer cleared the reading. Physical inventory faces, transport upgrades and third-party handlers still need separate tests. A placed autocrafter also executes two test-supplied internal patterns with a cancelled order and a successful order. One iron block becomes 81 nuggets through nine intermediate ingots. Only the linked team receives progress for nine nugget operations and one completed order. See the [acceptance fixture](../docs/upstreams.md#live-crafting-and-team-credit). Client editor and multiplayer synchronization still require acceptance testing.

See [physical transfer acceptance](../docs/upstreams.md#physical-transfer-acceptance) for the barrel setup, retry counts and remaining validation scope.

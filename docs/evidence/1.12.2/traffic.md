# Refined-Storage on Forge 1.12.2

Tested the changes based on `5fa0de7` with Questweft 0.0.1, Minecraft 1.12.2, Forge 14.23.5.2864, Zulu 8u514, Refined Storage 1.6.16 (wEzhu0F6), FTBLib 5.4.7.2 (2985811), FTB Quests 1202.9.0.15 (3156637) and Item Filters 1.0.4.2 (3003364). [JAR hashes and server events](traffic.txt) identify the exact binaries. The module build passed 17 JVM tests.

## Reproduction

Use JDK 8 on PATH and an existing local Maven copy of the matching core. Prepare a disposable Forge server with its libraries, accepted EULA and pinned dependencies in `mods/` named `KDvYkUg3.jar`, `ftb-library-237167.jar`, `ftb-quests-289412.jar` and `item-filters-309674.jar`. From this repository's root run

```bash
(cd forge-1.12.2 && bash gradlew --no-daemon --max-workers=1 -PquestweftMaven=file:///path/to/local/maven build)
bash tools/forge-1.12.2/run.sh /path/to/server /path/to/questweft-forge-1.12.2-0.0.1.jar
```

The [test mod](../../../tools/forge-1.12.2/TrafficTrial.java) runs only in a fresh, marked, offline loopback server on port 25589. It copies the [example chapter](../../../forge-1.12.2/examples/chapters) into a fresh configuration. FTB loads one quest. The fixture checks task type, duration, threshold and filter and invokes the loaded task's probe. Other readings use probes from registered task types. No player quest completion is asserted.

## Results

A creative controller connects two drives with one 4k item disk each. The network reported two qualifying disks, 8,000 capacity and no tier-zero match. Usage was nine after import. At tick 470 the stack upgrade had exported nothing into three free spaces. In the pinned `NetworkNodeExporter.update`, the simulated `ItemHandlerHelper.insertItem` must return an empty remainder before extraction (bytecode offsets 252–305). Removing the upgrade allowed three individual items through. The final check verifies one disk after removing the north drive.

Real devices face vanilla chests on opposite sides. A full output accepted zero of nine diamonds. After placing 61 diamonds in one slot the chest accepted three more. An empty second slot allowed six on retry. Returning four from output to input generated four more transfers in each direction. Simulation alone did not increase measured flow. The final chest held 70 diamonds with zero in network stock. Exporter count returned to zero after removal.

Every committed item appears in the next 20 completed-tick windows. Summing each direction across the transfer phases gave 260 item-ticks, exactly 13 movements each way. Circulation is real traffic and does not prove production.

## Scope

[DiskTotals](../../../forge-1.12.2/src/main/java/dev/nstut/questweft/refined_storage/DiskTotals.java) uses the ID from `IStorageDiskProvider.getId(stack)`. Unit tests cover duplicate and conflicting UUIDs and unlimited capacity. Only item disks were installed here. Filters match ID and metadata, without arbitrary NBT matching.

[CraftCredit](../../../forge-1.12.2/src/main/java/dev/nstut/questweft/refined_storage/CraftCredit.java) requires an internal final pattern and requested item. Neither a processing pattern nor an item appearing in storage proves which external recipe ran. The current hook excludes fluid job completion. `INetwork.getEnergyUsage()` is reported as demand. Actual FE debits and wireless client sessions are not measured. Fluid buses, external storage attribution, nested or cancelled jobs, active crafter replacement, interrupted buffers and split/merge continuity remain unverified here.

See the [separate active-job restart and shared destination evidence](https://github.com/UpperMoon0/Questweft/blob/8e92c79/docs/evidence/1.12.2/storage.md) for the previous build. This run did not replay those jobs, force chunk unloads or test rival player bindings.

## Invalid disk filters and zero thresholds

The follow-up to `7889e2c` passed 18 JVM tests on the same dependency pins and repeated the dedicated trial with extra assertions. [Control and fixed binaries](disk-filters.txt) use the same test mod and Questweft core. The control produced a local disk count of zero for `minecraft:diamond` on a drive containing a valid 4k disk. This could satisfy an exact-zero condition.

The current run requires all four local and four network disk probes to return -1 for each of five invalid selectors. They are a diamond, an item disk at tier 5, a fluid disk at tier 9, the nonnumeric tier `north` and a blank filter. All 40 checks passed. Each probe also received a valid absent tier. Count, usage and capacity returned zero. Fill returned -1 because there was no positive capacity. The occupied tier still reported one disk and 4,000 capacity locally, two disks and 8,000 capacity across the network.

The test exercises the registered probes directly. The Forge core's `Condition.progress` returns zero progress for a negative reading before evaluating the comparison. The trial did not submit an exact-zero quest as a player.
